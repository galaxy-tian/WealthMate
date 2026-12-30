// Data-only spreadsheets. No Excel runtime, macros, external relationships or formula evaluation.
const MB = 1024 * 1024
const maxFile = 10 * MB, maxRows = 2001, maxColumns = 64
const utf8 = new TextEncoder()
const decode = (bytes: Uint8Array) => new TextDecoder('utf-8', { fatal: true }).decode(bytes)

function check(value: unknown, message: string): asserts value {
  if (!value) throw new Error(message)
}

function isFormula(value: string) {
  return /^[=+@-]/.test(value) && !/^[+-](?:\d+\.?\d*|\.\d+)(?:[Ee][+-]?\d+)?%?$/.test(value)
}

function field(raw: string, row: number, col: number) {
  const value = raw.trim()
  check(value.length <= 32767, '第 ' + row + ' 行有过长的字段。')
  check(!isFormula(value), '第 ' + row + ' 行第 ' + col + ' 列疑似公式，请粘贴为纯数值或纯文本。')
  return value
}

function add(rows: string[][], row: string[]) {
  if (row.some(Boolean)) rows.push(row)
  check(rows.length <= maxRows, '请将文件拆为每批不超过 2,000 行数据，另可包含一行表头。')
}

// Excel clipboard values are tab-separated, including Chinese text containing commas.
export function parseDelimited(text: string): string[][] {
  check(text.length <= maxFile, '文本过大，请按批次导入。')
  text = text.replace(/^\uFEFF/, '').replace(/\r\n?/g, '\n').replace(/^\n+/, '')
  let quoted = false, delimiter = ','
  for (const c of text) {
    if (c === '"') quoted = !quoted
    if (!quoted && c === '\n') break
    if (!quoted && c === '\t') { delimiter = '\t'; break }
  }
  const rows: string[][] = []
  let row: string[] = [], value = '', closed = false
  quoted = false
  for (let i = 0; i <= text.length; i++) {
    const c = text[i] ?? '\n'
    if (quoted) {
      if (c !== '"') value += c
      else if (text[i+1] === '"') { value += '"'; i++ }
      else { quoted = false; closed = true }
    } else if (c === delimiter || c === '\n') {
      check(row.length < maxColumns, '每行最多支持 64 列，请检查分隔符。')
      row.push(field(value, rows.length + 1, row.length + 1))
      if (c === '\n') { add(rows, row); row = [] }
      closed = false
      value = ''
    } else if (c === '"' && !closed && !value.trim()) {
      value = ''
      quoted = true
    } else if (closed) {
      check(!c.trim(), '第 ' + (rows.length + 1) + ' 行的引号后应为分隔符。')
    } else value += c
    check(value.length <= 32767, '单元格内容过长，请检查分隔符和引号。')
  }
  check(!quoted, '表格中的双引号未闭合。')
  return rows
}

export async function readSheet(file: File): Promise<string[][]> {
  check(file.size > 0 && file.size <= maxFile, '请选择非空文件，大小不能超过 10 MB。')
  const bytes = new Uint8Array(await file.arrayBuffer())
  if (/\.xlsx$/i.test(file.name)) {
    try { return await readWorkbook(bytes) }
    catch (error) {
      if (error instanceof Error && /[\u3400-\u9fff]/.test(error.message)) throw error
      throw new Error(invalid)
    }
  }
  check(/\.(csv|tsv|txt)$/i.test(file.name), '请上传 .xlsx、.csv 或 .tsv 文件，旧版 .xls 请先另存为 .xlsx。')
  let text: string
  if (bytes[0] === 255 && bytes[1] === 254) text = new TextDecoder('utf-16le').decode(bytes)
  else {
    try { text = decode(bytes) }
    catch { text = new TextDecoder('gb18030').decode(bytes) }
  }
  check(!text.includes('\0') && !text.includes('\uFFFD'), '文件编码有误，请另存为 UTF-8 CSV 后重试。')
  return parseDelimited(text)
}

function download(name: string, blob: Blob) {
  const a = document.createElement('a')
  a.download = name
  a.href = URL.createObjectURL(blob)
  document.body.append(a)
  a.click()
  a.remove()
  setTimeout(() => URL.revokeObjectURL(a.href), 30000)
}

export function downloadCsv(name: string, rows: string[][]): void {
  const csv = rows.map(row => row.map(v => {
    const text = String(v ?? '')
    const safe = isFormula(text.trim()) ? "'" + text : text
    return '"' + safe.replace(/"/g, '""') + '"'
  }).join(',')).join('\r\n')
  download(/\.csv$/i.test(name) ? name : name + '.csv', new Blob(['\uFEFF', csv, '\r\n'], {type:'text/csv;charset=utf-8'}))
}

const invalid = '无法读取 XLSX，请确认文件未加密且格式正确，或另存为 CSV。'
const crcTable = Uint32Array.from({length:256}, (_, n) => {
  for (let j = 0; j < 8; j++) n = (n >>> 1) ^ ((n & 1) ? 0xedb88320 : 0)
  return n
})
function crc32(bytes: Uint8Array) {
  let crc = 0xffffffff
  for (const n of bytes) crc = (crc >>> 8) ^ crcTable[(crc ^ n) & 255]
  return (crc ^ 0xffffffff) >>> 0
}

// Read only required OOXML parts. Bound both declared and actual decompressed bytes.
function openZip(bytes: Uint8Array) {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength)
  const u16 = (i: number) => view.getUint16(i, true)
  const u32 = (i: number) => view.getUint32(i, true)
  let end = bytes.length - 22
  while (end >= Math.max(0,bytes.length - 65557) && u32(end) !== 0x06054b50) end--
  check(end >= 0 && u32(end) === 0x06054b50 && u16(end+10) <= 1500, invalid)
  const entries = new Map<string, number>()
  let at = u32(end+16)
  for (let j = 0; j < u16(end+10); j++) {
    check(at+46 <= end && u32(at) === 0x02014b50, invalid)
    const name = decode(bytes.subarray(at+46, at+46+u16(at+28)))
    entries.set(name, at)
    at += 46 + u16(at+28) + u16(at+30) + u16(at+32)
  }
  let budget = 24 * MB
  return async (name: string, optional = false) => {
    const i = entries.get(name)
    if (i == null && optional) return null
    check(i != null && !(u16(i+8) & 1), invalid)
    const local = u32(i+42), method = u16(i+10), size = u32(i+24)
    check(local+30 <= end && u32(local) === 0x04034b50, invalid)
    const start = local+30+u16(local+26)+u16(local+28)
    const stop = start+u32(i+20)
    check(stop <= end && (method === 0 || method === 8), invalid)
    check(size <= 16 * MB && (budget -= size) >= 0, '表格解压后过大，请删除空白格式并拆分数据。')
    let data = bytes.slice(start,stop)
    if (method === 8) {
      check('DecompressionStream' in window, '当前浏览器不支持 XLSX 解压，请改用 CSV 文件。')
      const reader = new Blob([data]).stream().pipeThrough(new DecompressionStream('deflate-raw')).getReader()
      data = new Uint8Array(size)
      let offset = 0
      while (true) {
        const {done,value} = await reader.read()
        if (done) break
        if (offset + value.length > size) { await reader.cancel(); throw new Error(invalid) }
        data.set(value,offset)
        offset += value.length
      }
      check(offset === size, invalid)
    }
    check(data.length === size && crc32(data) === u32(i+16), invalid)
    const xml = decode(data)
    check(!/<!DOCTYPE|<!ENTITY/i.test(xml), invalid)
    const doc = new DOMParser().parseFromString(xml, 'application/xml')
    check(!doc.querySelector('parsererror'), invalid)
    return doc
  }
}

function excelDate(value: number, epoch1904: boolean) {
  const day = Math.floor(value)
  check(day >= 0 && day < 2958466 && (epoch1904 || day !== 60), 'Excel 日期超出有效范围。')
  const start = epoch1904 ? Date.UTC(1904,0,1) : Date.UTC(1899,11,day < 60 ? 31 : 30)
  return new Date(start + day * 86400000).toISOString().slice(0,10)
}
function all(node: Document | Element | null | undefined, name: string): Element[] {
  return node ? Array.from(node.getElementsByTagNameNS('*',name)) : []
}
const cellText = (node: Element) => all(node,'t').map(t => t.textContent).join('')
function colNumber(reference: string) {
  let n = 0
  for (const c of reference.match(/^[A-Z]+/)?.[0] || '') n = n * 26 + c.charCodeAt(0) - 64
  return n - 1
}
async function readWorkbook(bytes: Uint8Array): Promise<string[][]> {
  const xml = openZip(bytes)
  const book = await xml('xl/workbook.xml')
  const epoch1904 = /^(1|true)$/.test(all(book,'workbookPr')[0]?.getAttribute('date1904') || '')
  const first = all(book,'sheet')[0]
  check(first, '未找到工作表。')
  const relId = Array.from(first.attributes).find(a => a.localName === 'id')?.value
  const rels = await xml('xl/_rels/workbook.xml.rels')
  const rel = all(rels,'Relationship').find(r => r.getAttribute('Id') === relId)
  const path = rel?.getAttribute('Target')?.replace(/^\/?xl\//,'').replace(/^\.\//,'')
  check(path && /^worksheets\/[^/]+\.xml$/.test(path), '首个工作表必须是普通数据表。')
  const styles = await xml('xl/styles.xml',true)
  const formats = new Map(all(styles,'numFmt').map(f => [Number(f.getAttribute('numFmtId')),f.getAttribute('formatCode') || '']))
  const xfs = all(all(styles,'cellXfs')[0],'xf').map(f => Number(f.getAttribute('numFmtId')))
  const strings = all(await xml('xl/sharedStrings.xml',true),'si').map(cellText)
  const rows: string[][] = []
  const sheet = await xml('xl/' + path)
  const data = all(sheet,'sheetData')[0]
  check(data, '首个工作表中没有可读取的数据。')
  const source = all(data,'row')
  check(source.length <= 15000, '工作表行数过多，请先清除表尾空行。')
  for (const r of source) {
    const line = Number(r.getAttribute('r')) || rows.length + 1
    const row: string[] = []
    for (const c of all(r,'c')) {
      check(!all(c,'f').length, '第 ' + line + ' 行含公式，请复制并粘贴为值后重新导入。')
      const type = c.getAttribute('t') || 'n'
      let text = type === 'inlineStr' ? cellText(c) : all(c,'v')[0]?.textContent ?? ''
      const index = c.hasAttribute('r') ? colNumber(c.getAttribute('r')!) : row.length
      if (!text && index >= maxColumns) continue
      check(index >= 0 && index < maxColumns, '工作表最多支持 64 列。')
      check(type !== 'e', '第 ' + line + ' 行存在 Excel 错误值。')
      if (text && type === 's') {
        text = strings[Number(text)]
        check(text != null, invalid)
      } else if (text && type === 'd') text = text.slice(0,10)
      else if (text && type === 'n') {
        const id = xfs[Number(c.getAttribute('s'))] ?? 0
        const format = (formats.get(id) || '').replace(/"[^"]*"|\\.|\[[^\]]*\]/g,'')
        const value = Number(text)
        const header = rows[0]?.[index] || ''
        check(Number.isFinite(value), invalid)
        if ((id>=14 && id<=17) || id===22 || (id>=27 && id<=36) || (id>=50 && id<=58) ||
            /[yd]/i.test(format) || (/日期|报告日|净值日|观测日|发布日期|成立日/.test(header) && value>10000 && value<100000)) {
          text = excelDate(value,epoch1904)
        } else if (id === 9 || id === 10 || format.includes('%')) {
          text = String(Number((value * 100).toPrecision(14)))
        } else if (/^0{2,16}$/.test(format)) text = text.padStart(format.length,'0')
        else if (/基金代码/.test(header) && /^\d{1,6}$/.test(text)) text = text.padStart(6,'0')
        // OOXML writers sometimes serialize binary noise (e.g. 9.875999999999999).
        // Excel displays at most 15 significant decimal digits for numeric cells.
        else if (text.includes('.') && text.replace(/\D/g,'').length > 15) text = String(Number(value.toPrecision(15)))
      }
      while (row.length <= index) row.push('')
      row[index] = field(text,line,index+1)
    }
    add(rows,row)
  }
  return rows
}

// Standard, uncompressed XLSX ZIP container for the small blank templates.
function pack(files: Record<string,string>): Blob {
  const local: BlobPart[] = [], central: BlobPart[] = []
  let offset = 0, total = 0
  for (const [path, xml] of Object.entries(files)) {
    const name = utf8.encode(path), contents = utf8.encode(xml)
    const file = new DataView(new ArrayBuffer(30)), entry = new DataView(new ArrayBuffer(46))
    file.setUint32(0,0x04034b50,true)
    file.setUint16(4,20,true)
    file.setUint16(12,33,true)
    file.setUint32(14,crc32(contents),true)
    file.setUint32(18,contents.length,true)
    file.setUint32(22,contents.length,true)
    file.setUint16(26,name.length,true)
    entry.setUint32(0,0x02014b50,true)
    entry.setUint16(4,20,true)
    new Uint8Array(entry.buffer).set(new Uint8Array(file.buffer,4,26),6)
    entry.setUint32(42,offset,true)
    local.push(file.buffer,name,contents)
    central.push(entry.buffer,name)
    offset += file.byteLength + name.length + contents.length
    total += entry.byteLength + name.length
  }
  const end = new DataView(new ArrayBuffer(22))
  end.setUint32(0,0x06054b50,true)
  end.setUint16(8,central.length/2,true)
  end.setUint16(10,central.length/2,true)
  end.setUint32(12,total,true)
  end.setUint32(16,offset,true)
  return new Blob([...local,...central,end.buffer],{type:'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'})
}
function columnName(n: number): string {
  return (n < 26 ? '' : columnName(Math.floor(n/26)-1)) + String.fromCharCode(65 + n%26)
}
export async function downloadTemplate(kind: string, columns: string[], format: 'xlsx' | 'csv'): Promise<void> {
  const title = kind + '导入模板'
  if (format === 'csv') return downloadCsv(title,[columns])
  const ns = 'http://schemas.openxmlformats.org/'
  const main = ns + 'spreadsheetml/2006/main'
  const rels = ns + 'officeDocument/2006/relationships'
  const pkg = ns + 'package/2006/relationships'
  const mime = 'application/vnd.openxmlformats-officedocument.spreadsheetml.'
  const cols = columns.map((col,i) => {
    const idx = i+1
    const width = /名称|正文|备注|标题|基准/.test(col) ? 32 : Math.max(18,col.length*2+4)
    return `<col min="${idx}" max="${idx}" width="${width}" customWidth="1" style="1"/>`
  }).join('')
  const cells = columns.map((col,i) => {
    const label = col.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;')
    return `<c r="${columnName(i)}1" s="2" t="inlineStr"><is><t>${label}</t></is></c>`
  }).join('')
  const file = pack({
    '[Content_Types].xml': `<Types xmlns="${ns}package/2006/content-types">
      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
      <Default Extension="xml" ContentType="application/xml"/>
      <Override PartName="/xl/workbook.xml" ContentType="${mime}sheet.main+xml"/>
      <Override PartName="/xl/styles.xml" ContentType="${mime}styles+xml"/>
      <Override PartName="/xl/worksheets/sheet1.xml" ContentType="${mime}worksheet+xml"/></Types>`,
    '_rels/.rels': `<Relationships xmlns="${pkg}"><Relationship Id="rId1" Type="${rels}/officeDocument" Target="xl/workbook.xml"/></Relationships>`,
    'xl/workbook.xml': `<workbook xmlns="${main}" xmlns:r="${rels}"><sheets><sheet name="待导入数据" sheetId="1" r:id="rId1"/></sheets></workbook>`,
    'xl/_rels/workbook.xml.rels': `<Relationships xmlns="${pkg}">
      <Relationship Id="rId1" Type="${rels}/worksheet" Target="worksheets/sheet1.xml"/>
      <Relationship Id="rId2" Type="${rels}/styles" Target="styles.xml"/></Relationships>`,
    'xl/styles.xml': `<styleSheet xmlns="${main}">
      <fonts count="2"><font><sz val="11"/><name val="Microsoft YaHei"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Microsoft YaHei"/></font></fonts>
      <fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF5534B0"/><bgColor indexed="64"/></patternFill></fill></fills>
      <borders count="1"><border/></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
      <cellXfs count="3"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
        <xf numFmtId="49" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
        <xf numFmtId="49" fontId="1" fillId="2" borderId="0" xfId="0" applyFill="1" applyFont="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
      </cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>`,
    'xl/worksheets/sheet1.xml': `<worksheet xmlns="${main}"><sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>
      <cols>${cols}</cols><sheetData><row r="1" ht="26" customHeight="1">${cells}</row></sheetData></worksheet>`,
  })
  download(title + '.xlsx',file)
}

