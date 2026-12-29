// 因子查询导出：浏览器端生成文件，支持列筛选、日期区间与多种格式。
// 项目未引入 xlsx 库，Excel 用 SpreadsheetML 2003 XML（Excel/WPS 可直接打开），
// CSV 沿用项目既有约定：带 \uFEFF BOM，避免中文在 Excel 中乱码。

export const EXPORT_COLUMNS = [
  { key: 'tradeDate', label: '日期', width: 14 },
  { key: 'fundCode', label: '基金代码', width: 14 },
  { key: 'fundName', label: '基金名称', width: 22 },
  { key: 'factorName', label: '因子名称', width: 22 },
  { key: 'value', label: '因子数值', width: 16 },
  { key: 'updatedAt', label: '更新时间', width: 20 }
]

export const EXPORT_FORMATS = [
  { key: 'csv', label: 'CSV', ext: 'csv', mime: 'text/csv;charset=utf-8' },
  { key: 'excel', label: 'Excel', ext: 'xls', mime: 'application/vnd.ms-excel;charset=utf-8' },
  { key: 'json', label: 'JSON', ext: 'json', mime: 'application/json;charset=utf-8' }
]

function csvCell(value) {
  const text = value == null ? '' : String(value)
  // 含逗号、引号、换行时用双引号包裹，并转义内部引号；前置 = + - @ 补单引号防公式注入。
  const risky = /[",\r\n]/.test(text) || /^[=+\-@]/.test(text)
  const escaped = text.replace(/"/g, '""')
  return risky ? `"${text.startsWith('=') || text.startsWith('+') || text.startsWith('-') || text.startsWith('@') ? "'" + escaped : escaped}"` : escaped
}

function xmlEscape(value) {
  return String(value ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&apos;' }[c]))
}

export function download(blob, filename) {
  const link = document.createElement('a')
  const url = URL.createObjectURL(blob)
  link.href = url
  link.download = filename
  link.click()
  setTimeout(() => URL.revokeObjectURL(url), 5000)
}

function timestamp() {
  const d = new Date()
  const pad = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}${pad(d.getMonth() + 1)}${pad(d.getDate())}-${pad(d.getHours())}${pad(d.getMinutes())}${pad(d.getSeconds())}`
}

// columns: [{key,label}] 顺序即导出顺序；rows: 数据行；format: csv|excel|json
// options.range: [start, end] 按 tradeDate 过滤（含端点，空值不过滤）
export function buildExport(rows, columns, format, options = {}) {
  const range = options.range || []
  let source = rows
  if (range[0] || range[1]) {
    source = rows.filter(row => {
      const date = String(row.tradeDate ?? '')
      if (!date) return false
      if (range[0] && date < range[0]) return false
      if (range[1] && date > range[1]) return false
      return true
    })
  }
  const filename = `${options.filename || '因子查询导出'}-${timestamp()}.${(EXPORT_FORMATS.find(f => f.key === format) || EXPORT_FORMATS[0]).ext}`
  if (!source.length) return { filename, blob: null, count: 0 }

  if (format === 'json') {
    const payload = source.map(row => Object.fromEntries(columns.map(col => [col.key, row[col.key] ?? ''])))
    return { filename, blob: new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json;charset=utf-8' }), count: source.length }
  }

  if (format === 'excel') {
    const header = columns.map(c => `<Cell ss:StyleID="s21"><Data ss:Type="String">${xmlEscape(c.label)}</Data></Cell>`).join('')
    const body = source.map(row => {
      const cells = columns.map(col => {
        const raw = row[col.key]
        const numeric = raw !== '' && raw != null && !Number.isNaN(Number(raw)) && typeof raw !== 'boolean'
        const type = numeric ? 'Number' : 'String'
        const text = numeric ? String(Number(raw)) : String(raw ?? '')
        return `<Cell><Data ss:Type="${type}">${xmlEscape(text)}</Data></Cell>`
      }).join('')
      return `<Row>${cells}</Row>`
    }).join('')
    const columnWidths = columns.map(c => `<Column ss:Width="${(c.width || 14) * 8}"/>`).join('')
    const xml = `<?xml version="1.0" encoding="UTF-8"?>\r\n<?mso-application progid="Excel.Sheet"?>\r\n`
      + `<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">`
      + `<Styles><Style ss:ID="s21"><Font ss:Bold="1"/><Interior ss:Color="#EEF1F6" ss:Pattern="Solid"/></Style></Styles>`
      + `<Worksheet ss:Name="因子数据"><Table>${columnWidths}<Row>${header}</Row>${body}</Table></Worksheet></Workbook>`
    return { filename, blob: new Blob(['\uFEFF' + xml], { type: EXPORT_FORMATS[1].mime }), count: source.length }
  }

  const lines = [columns.map(c => csvCell(c.label)).join(',')]
  for (const row of source) lines.push(columns.map(col => csvCell(row[col.key])).join(','))
  return { filename, blob: new Blob(['\uFEFF' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8' }), count: source.length }
}