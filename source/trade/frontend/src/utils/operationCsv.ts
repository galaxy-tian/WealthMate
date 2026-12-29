/** UTF-8 BOM for Excel, RFC 4180 quoting, never interpret free-form text as a formula. */
function field(value:unknown) {
  let text=String(value??'')
  if (typeof value==='string' && /^\s*[+\-=@＝＋－＠]/.test(text)) text="'"+text
  return '"'+text.replace(/"/g,'""')+'"'
}
export function operationCsv(name:string, headers:string[], rows:unknown[][]) {
  const csv=[headers,...rows].map(row=>row.map(field).join(',')).join('\r\n')+'\r\n'
  const a=document.createElement('a')
  a.href=URL.createObjectURL(new Blob(['\uFEFF', csv], {type:'text/csv;charset=utf-8'}))
  a.download=name+'.csv'
  a.click()
  setTimeout(()=>URL.revokeObjectURL(a.href),5000)
}
