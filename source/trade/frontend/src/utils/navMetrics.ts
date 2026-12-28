export interface Quote { date: string; value: number }

export function monthlyChanges(rows: Quote[]) {
  const byMonth = new Map<string,number>()
  for(const q of rows) byMonth.set(q.date.slice(0,7),q.value)
  let prev: number | undefined
  let period = -1
  const changes: { name:string; value:number }[]=[]
  for(const [name,value] of byMonth) {
    const [year,month] = name.split('-').map(Number)
    const index = year*12+month
    if (prev && period+1===index) changes.push({name,value:100*(value/prev-1)})
    period=index
    prev=value
  }
  return changes
}
export function drawdowns(rows: Quote[]) {
  let peak=0
  return rows.map(q=>{
    peak=Math.max(peak,q.value)
    return {date:q.date,value:q.value/peak-1}
  })
}
export function periodMetrics(rows: Quote[],months?:number){
  if (rows.length<2) return null
  const end=rows[rows.length-1]
  let first=0
  if(months){
    const [year,month,day]=end.date.split('-').map(Number)
    const endOfMonth=new Date(Date.UTC(year,month-months,0)).getUTCDate()
    const target=new Date(Date.UTC(year,month-months-1,Math.min(day,endOfMonth))).toISOString().slice(0,10)
    if(rows[0].date>target) return null
    while(first<rows.length-1 && rows[first+1].date<=target) first++
  }
  const window=rows.slice(first)
  const returns=window.slice(1).map((row,i)=>row.value/window[i].value-1)
  const mean=returns.reduce((a,x)=>a+x,0)/returns.length
  const vol=returns.length<2 ? null : Math.sqrt(252*returns.reduce((a,x)=>a+(x-mean)**2,0)/(returns.length-1))
  const peakLoss=Math.min(...drawdowns(window).map(q=>q.value))
  const ret=end.value/window[0].value-1
  const days=(Date.parse(end.date)-Date.parse(window[0].date))/86400000
  return {ret,vol,peakLoss,annual:days>=365?(1+ret)**(365/days)-1:null}
}
