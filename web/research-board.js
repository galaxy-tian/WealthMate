// Research homepage. Chart dates use the factor return series, independently of the fund comparison window.
export function createResearchBoard(ui) {
 const {esc,btn,tabs,table,select,moreLink,empty,change,pct,stats,request}=ui
 let rows=null,selectedId='',sortKey='icMean',loadError=false,pending
 const orders={icMean:'IC 绝对值',ir:'IR 绝对值',monthlyWinRate:'月度胜率',excessReturn:'多头超额'}
 const format=(value,digits=4)=>Number.isFinite(value)?value.toFixed(digits):'—'
 const weight=(f,key)=>!Number.isFinite(f[key])?-Infinity:['ir','icMean'].includes(key)?Math.abs(f[key]):f[key]
 const ranked=()=>rows?.filter(f=>Number.isFinite(f.icMean)).sort((a,b)=>weight(b,sortKey)-weight(a,sortKey))||[]
 const active=()=>ranked().find(f=>f.id===selectedId)||ranked()[0]
 const openFactor=f=>btn(esc(f.name),'factorDetails',f.id,'fund cut',`title="${esc(f.name)}"`)
 const periods=[63,126,252]
 function fundOverview(funds,period,date) {
  if(!funds.length)return empty('暂无满足共同观测区间的基金。')
  const groups=new Map()
  let up=0,down=0
  for(const f of funds){
   const daily=f.r.at(-1)
   if(daily>0)up++
   if(daily<0)down++
   const name=f.type.split('-')[0]
   if(!groups.has(name))groups.set(name,{name,count:0,sum:0})
   const g=groups.get(name)
   g.count++
   g.sum+=stats(f,period).ret
  }
  const list=Array.from(groups.values(),g=>({...g,avg:g.sum/g.count})).sort((a,b)=>b.avg-a.avg)
  const low=Math.min(0,...list.map(g=>g.avg)),high=Math.max(0,...list.map(g=>g.avg))
  const span=high-low||1,zero=-100*low/span,flat=funds.length-up-down
  return `<div class="rb-overview">
   <div class="rb-meta"><span title="共同观测日 ${esc(date)}">当日涨跌</span><span class="pos">上涨 ${up}</span><span>持平 ${flat}</span><span class="neg">下跌 ${down}</span><time title="基金共同观测日">${esc(date)}</time></div>
   <div class="rb-strip" aria-hidden="true"><i style="flex:${up}"></i><i style="flex:${flat}"></i><i style="flex:${down}"></i></div>
   <div class="rb-row"><h3>各类型平均收益</h3>${tabs(periods.map(n=>n+' 日'),periods.indexOf(period),'homeRange','switch')}</div>
   <div class="rb-bars" style="--baseline:${zero}%">${list.map(g=>{
    const start=g.avg<0?zero+100*g.avg/span:zero
    const content=`<span>${esc(g.name)}</span><small>${g.count} 只</small><span class="rb-rail"><i style="left:${start}%;width:${100*Math.abs(g.avg)/span}%" class="${g.avg<0?'loss':''}"></i></span>${change(g.avg)}`
    return btn(content,'fundUniverse',g.name,'rb-bar plain',`title="查看${esc(g.name)}基金 · ${period} 日"`)
   }).join('')}</div>
  </div>`
 }
 function fundRanking(funds,period,showRank,asc){
  const list=funds.map(f=>stats(f,period))
  if(showRank)list.sort((a,b)=>(b.ret-a.ret)*(asc?-1:1))
  const head=`<div class="rb-head">${tabs(['基金排行','自选基金'],showRank?0:1,'watchView','rb-tabs')}
   ${showRank?tabs(['领涨','领跌'],asc,'rankDir','switch'):moreLink('全部自选','poolTab',0)}</div>`
  if(!list.length)return head+empty(showRank?'暂无基金数据':'还没有自选基金',btn('去筛选','fundUniverse'))
  return head+table(['基金名称','单位净值','日涨跌',period+' 日收益','最大回撤'],
    list.slice(0,5).map(f=>[btn(esc(f.name),'detail',f.id,'fund',`title="${esc(f.name)} · ${esc(f.code)}"`),f.nav==null?'—':format(Number(f.nav)),change(f.r.at(-1)),change(f.ret),pct(f.dd)]),[1,2,3,4],'rb-table')
 }
 function factorOverview(catalog,date){
  const counts=['BASE','DERIVED','STYLE'].map(k=>catalog.factors.filter(f=>f.kind===k).length)
  const types=['基础','衍生','风格']
  const meta=catalog.unavailable?'<span>因子库暂不可用</span>':types.map((t,i)=>`<span>${t}因子 ${counts[i]}</span>`).join('')
  return `<div class="rb-head"><h2>因子研究概况</h2>${moreLink('因子查询','go',11)}</div>
   <div class="rb-meta rb-factors" title="已启用且有观测值的因子">${meta}<time title="因子观测日">${esc(date||'未计算')}</time></div>
   <div class="rb-strip rb-types" aria-hidden="true">${counts.map(n=>`<i style="flex:${n}"></i>`).join('')}</div>
   <div id="factor-trend">${trend()}</div>`
 }
 function notice(message){
  if(loadError)return empty('因子分析暂时无法读取',btn('重新加载','refreshFactors'))
  if(!rows)return `<div class="empty" role="status">正在计算因子表现…</div>`
  return empty(message)
 }
 function trend(){
  const f=active()
  if(!f)return notice('暂无可计算 IC 的因子')
  return `<div class="rb-row"><h3>因子有效性走势</h3>${select('trend-factor',ranked().map(t=>[t.id,t.name]),f.id,'走势因子')}</div>
   <figure id="ic-chart" tabindex="0" role="img" aria-label="${esc(f.name)}每日 IC，左右方向键查看观测值"></figure>
   <div class="rb-caption"><span title="因子值与下一净值日收益的横截面相关系数">日 IC ${f.icDays??(f.series||[]).filter(s=>Number.isFinite(s.ic)).length} 期</span><span>均值 ${format(f.icMean)}</span><span id="ic-reading"></span></div>`
 }
 function factorRanking(){
  const list=ranked()
  const head=`<div class="rb-head"><h2>因子表现排行${list.length?'<small class="rb-ic-count">可计算 IC 的因子 '+list.length+' 项</small>':''}</h2><div class="row">
  ${select('factor-order',Object.entries(orders).map(([k,v])=>[k,'按'+v]),sortKey,'因子排行依据')}
  ${moreLink('全部分析','factorDetails')}</div></div>`
  if(!list.length)return head+notice('暂无有效的因子分析结果')
  const line=list.slice(0,5).map(f=>[
   openFactor(f),format(f.icMean),format(f.ir),
   Number.isFinite(f.monthlyWinRate)?format(f.monthlyWinRate,1)+'%':'—',
   Number.isFinite(f.excessReturn)?change(f.excessReturn):'—'
  ])
  const headers=['因子名称','IC 均值','IR 比率','月度胜率','多头超额']
  return head+table(headers,line,[1,2,3,4],sortKey==='ir'?'rb-table by-ir':'rb-table')
 }
 function redraw(){
  const chart=document.querySelector('#ic-chart'),f=active()
  if(!chart||!f)return
  const series=(f.series||[]).filter(s=>Number.isFinite(s.ic)&&s.date)
  if(!series.length){chart.innerHTML=empty('暂无有效观测值');return}
  drawIC(chart,series,f.icMean,esc)
 }
 function updateFactors(){
  const panel=document.querySelector('#factor-trend'),list=document.querySelector('#factor-ranking')
  if(!panel||!list)return
  panel.innerHTML=trend()
  list.innerHTML=factorRanking()
  redraw()
 }
 let generation=0
 async function fetchRows(){
  const data=await request('/quant-api/factors/analysis/performance')
  if(!Array.isArray(data))throw Error('因子分析返回数据异常')
  return data
 }
 function commitRows(data){
  generation++
  rows=data
  loadError=false
  selectedId=active()?.id||''
  updateFactors()
 }
 async function refresh(){
  if(pending)return pending
  const id=++generation
  pending=fetchRows().then(data=>{if(id===generation)commitRows(data)})
   .catch(()=>{if(id===generation){loadError=true;rows=null;updateFactors()}}).finally(()=>{pending=null})
  return pending
 }
 function changeFactor(id){
  selectedId=id
  const panel=document.querySelector('#factor-trend')
  panel.innerHTML=trend()
  redraw()
  panel.querySelector('select')?.focus({preventScroll:true})
 }
 function changeOrder(key){
  sortKey=key
  document.querySelector('#factor-ranking').innerHTML=factorRanking()
  document.querySelector('#factor-order').focus({preventScroll:true})
 }
 return {fetchRows,commitRows,fundOverview,fundRanking,factorOverview,factorRanking,refresh,redraw,changeFactor,changeOrder}
}

function drawIC(el,series,mean,esc){
 const w=el.clientWidth,h=el.clientHeight,n=series.length
 if(w<100||h<64)return
 const l=42,r=w-12,t=10,b=h-25
 const x=i=>n>1?l+(r-l)*i/(n-1):(l+r)/2
 const range=Math.max(.2,Math.ceil(Math.max(...series.map(d=>Math.abs(d.ic)),Math.abs(mean))*5)/5)
 const y=v=>t+(b-t)*(1-v/range)/2
 let xml=`<svg viewBox="0 0 ${w} ${h}" width="${w}" height="${h}" aria-hidden="true">`
 for(let k=-2;k<=2;k++){
  const value=k*range/2,py=y(value)
  xml+=`<path d="M${l} ${py}H${r}" stroke="${k===0?'#bbc5d6':'#e6ebf3'}"/><text x="${l-9}" y="${py+4}" text-anchor="end">${value.toFixed(1)}</text>`
 }
 const marks=Math.min(n,w<430?3:5)
 for(let j=0;j<marks;j++){
  const i=Math.round((n-1)*j/Math.max(1,marks-1))
  xml+=`<text x="${x(i)}" y="${h-4}" text-anchor="${n===1?'middle':!j?'start':j===marks-1?'end':'middle'}">${esc(series[i].date.slice(5))}</text>`
 }
 const line=series.map((d,i)=>`${x(i).toFixed(2)},${y(d.ic).toFixed(2)}`).join(' ')
 xml+=`<path d="M${l} ${y(mean)}H${r}" stroke="#25988e" stroke-dasharray="5 4" stroke-width="1.35"/>
  <polyline points="${line}" fill="none" stroke="#6553ba" stroke-linejoin="round" stroke-width="1.8"/>
  <g class="ic-cursor"><path stroke="#aeb7cd" stroke-dasharray="3 3"/><circle r="4" fill="#6553ba" stroke="white" stroke-width="1.5"/></g></svg>`
 el.innerHTML=xml
 const cursor=el.querySelector('.ic-cursor'),out=document.querySelector('#ic-reading')
 let current=n-1
 function show(i,read){
  current=Math.min(n-1,Math.max(i,0))
  const d=series[current]
  cursor.firstElementChild.setAttribute('d',read?`M${x(current)} ${t}V${b}`:'M0 0')
  cursor.lastElementChild.setAttribute('cx',x(current))
  cursor.lastElementChild.setAttribute('cy',y(d.ic))
  out.textContent=read?`${d.date}　IC ${d.ic.toFixed(4)}`:`${series[0].date} 至 ${series.at(-1).date}`
 }
 el.onpointermove=e=>show(Math.round((e.clientX-el.getBoundingClientRect().left-l)*(n-1)/(r-l)),true)
 el.onpointerleave=el.onblur=()=>show(n-1,false)
 el.onkeydown=e=>{
  if(e.key==='ArrowLeft'||e.key==='ArrowRight'){e.preventDefault();show(current+(e.key==='ArrowLeft'?-1:1),true)}
 }
 show(n-1,false)
}
