// Read one cross-section of an active factor. The team rule and portfolio weights are independent.
const lowFirst=new Set(['VOL_252','MDD_252','RISK_PRESS','RISK_TAIL','STYLE_LOSS'])
const kinds={BASE:'基础',DERIVED:'衍生',STYLE:'风格'}
const defaultOrder=code=>lowFirst.has(code)?'LOW':'HIGH'

export function factorSnapshot(rows,cutoff){
 const date=rows.reduce((d,r)=>r.dataDate<=cutoff&&r.dataDate>d?r.dataDate:d,'')
 const values=new Map()
 for(const r of rows){
   if(!date||r.dataDate!==date||r.value==null||String(r.value).trim()==='')continue
   const value=Number(r.value)
   if(Number.isFinite(value))values.set(r.fundCode,value)
 }
 return {date,values}
}
export function createFactorPick(ui){
 const {$,btn,select,esc,empty,funds,request,stats,change,pct,team,fundPick,fundlink,selectionBar}=ui
 let code='VOL_252',order=defaultOrder(code),type='',limit=10
 let snapshot=null,loading='',error='',generation=0
 const factors=()=>ui.factors().filter(f=>Object.hasOwn(kinds,f.kind))
 const chosen=()=>factors().find(f=>f.code===code)
 const key=f=>[f.kind,f.code,f.version,ui.asOf()].join('|')

 function screen(){
   const list=factors()
   if(list.length&&!chosen()){code=list[0].code;order=defaultOrder(code)}
   const types=[...new Set(funds().map(f=>f.type.split('-')[0]))]
   if(!types.includes(type))type=''
   const options=Object.entries(kinds).map(([k,name])=>{
     const group=list.filter(f=>f.kind===k)
     return group.length?`<optgroup label="${name}因子">${group.map(f=>`<option value="${esc(f.code)}" ${f.code===code?'selected':''}>${esc(f.name)}</option>`).join('')}</optgroup>`:''
   }).join('')
   return `<div class="fp-page">
     <div class="sc-banner">${ui.screenTabs(3)}${list.length?btn('查看因子详情','fpDetail') : ''}</div>
     ${list.length?`<div class="fp-controls">
       <label>研究因子<select id="fpFactor">${options}</select></label>
       <label>基金类型${select('fpType',[['','全部类型'],...types],type,'基金类型')}</label>
       <label>排序方向${select('fpDirection',[['HIGH','高值优先'],['LOW','低值优先']],order,'排序方向')}</label>
       <label>显示范围${select('fpLimit',[[10,'前 10 只'],[20,'前 20 只'],[0,'全部']],limit,'显示范围')}</label>
       ${btn('刷新','fpRefresh')}
     </div>`:''}
     <div id="result"><div id="fpRows">${body()}</div><div id="selected">${selectionBar()}</div></div>
   </div>`
 }
 function body(){
   const factor=chosen()
   if(!factor)return empty('暂无可用因子，请在因子管理中检查因子状态。',btn('返回全部基金','listMode',0))
   if(error&&error.key===key(factor))return empty(esc(error.text),btn('重试','fpRefresh'))
   if(snapshot?.key!==key(factor))return '<p class="empty" role="status">正在读取因子值…</p>'
   const {date,values}=snapshot
   const pool=funds().filter(f=>!type||f.type.split('-')[0]===type)
   const ranked=pool.filter(f=>values.has(f.code)).sort((a,b)=>
     (order==='LOW'?1:-1)*(values.get(a.code)-values.get(b.code))||a.code.localeCompare(b.code))
   if(!ranked.length)return empty('截至 '+esc(ui.asOf())+'，当前范围内没有可用的同日因子值。请更换因子或基金类型。')
   const rows=ranked.slice(0,limit||ranked.length)
   const note=type?'在所选类型内排名':'跨类型排名，建议选择同类基金比较'
   const missing=pool.length-ranked.length
   const label=esc(factor.name)+' '+(order==='LOW'?'↑':'↓')
   const retDays=code==='RET_252'?63:252,vol=code==='MDD_252'
   const riskName=vol?'年化波动':'最大回撤'
   return `<div class="fp-meta"><span>观测日 ${esc(date)}　·　覆盖 ${ranked.length}/${pool.length} 只${missing?'，缺值未参与排名':''}　·　显示 ${rows.length} 只</span><span>${note}</span></div>
    <div class="scroll"><table class="fp-table"><thead><tr><th>排名</th><th>基金名称 / 代码</th><th>基金类型</th><th class="num">${label}</th><th class="num">${retDays} 日收益</th><th class="num">${riskName}</th><th>团队基金池</th></tr></thead>
    <tbody>${rows.map((f,i)=>{
      const s=stats(f,252),v=values.get(f.code)
      return `<tr><td>${i+1}</td><td><div class="wm-fund-choice">${fundPick(f)}<div class="wm-stack">${fundlink(f)}<small>${esc(f.code)}<span class="fp-mobile">　${esc(f.type)}</span></small></div></div></td>
       <td>${esc(f.type)}</td><td class="num" data-factor-value="${v}" title="${v}">${Number(v.toFixed(4))}${esc(factor.unit||'')}</td>
       <td class="num"><small class="fp-mobile">${retDays} 日收益</small>${change(retDays===252?s.ret:stats(f,retDays).ret)}</td><td class="num"><small class="fp-mobile">${riskName}</small>${pct(vol?s.vol:s.dd)}</td><td>${team.entry(f)}</td></tr>`
    }).join('')}</tbody></table></div>
    <p class="hint">收益和回撤截至 ${esc(ui.asOf())}。因子仅用于排列候选基金，团队入池标准保持不变。</p>`
 }
 function redraw(){if($('#fpRows'))$('#fpRows').innerHTML=body()}
 async function load(force=false){
   const f=chosen()
   if(!$('#fpRows')||!f)return
   const current=key(f),cutoff=ui.asOf()
   if(loading===current||(!force&&snapshot?.key===current))return
   const ticket=++generation
   loading=current;snapshot=null;error=null;redraw()
   try{
     const workspace=await request('/quant-api/factors/workspace')
     if(ticket!==generation)return
     const meta=workspace.factors.find(t=>t.code===f.code&&t.kind===f.kind&&t.status==='ACTIVE')
     if(!meta||meta.version!==f.version)throw Error('因子已更新或停用，请刷新页面。')
     const path='/quant-api/factors/'+f.kind.toLowerCase()+'/value?'
     // The API sorts newest dates first. Bound the query by the joint fund calendar.
     const q=new URLSearchParams({factorId:meta.id,endDate:cutoff,page:1,size:500})
     const data=await request(path+q)
     if(ticket!==generation)return
     snapshot={key:current,...factorSnapshot(data,cutoff)}
   }catch(err){
     if(ticket===generation)error={key:current,text:err.message||'无法读取因子值。'}
   }finally{
     if(ticket===generation){loading='';redraw()}
   }
 }
 function update(target){
   const value=target.value
   switch(target.id){
     case 'fpFactor':code=value;order=defaultOrder(code);$('#fpDirection').value=order;return load()
     case 'fpType':type=value;break
     case 'fpDirection':order=value;break
     case 'fpLimit':limit=Number(value);break
     default:return
   }
   redraw()
 }
 return {screen,load,update,detail:()=>ui.openFactor(ui.factors().findIndex(f=>f.code===code)),
   invalidate:()=>{generation++;snapshot=null;loading='';error=null}}
}
