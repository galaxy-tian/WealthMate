export function createTracking(ui) {
 const {esc,btn,table,tabs,empty,moreLink,action,pop,pct,change,request}=ui
 const filters=['全部','待我处理','运营处理中','已上架','已驳回']
 const terminal=['LISTED','REJECTED','SUSPENDED','OFFLINE','TERMINATED']
 const group=s=>s==='WAIT_ALLOCATION'?1:s==='LISTED'?3:s==='REJECTED'?4:terminal.includes(s)?-1:2
 const tone=s=>s==='REJECTED'?'returned':s==='LISTED'?'listed':s==='WAIT_ALLOCATION'?'todo':''
 const status=t=>`<span class="rt-status ${tone(t.status)}">${esc(t.statusLabel)}</span>`
 const key=t=>t.source+'/'+(t.signal||'')
 const version=t=>date(t.submittedAt)
 const direction=f=>f.direction==='HIGH'?'高值优先':'低值优先'
 const date=s=>s?esc(s.slice(0,16)):'—'
 const percent=v=>Number.isFinite(v)?pct(100*Math.abs(v)):'—'
 const gain=v=>Number.isFinite(v)?change(100*v):'—'
 const value=v=>v!=null&&v!==''?esc(v):'—'
 let filter=0,records=[],timer,root,compact,selected,refreshing
 const emptyList=()=>empty('暂无正式提交的研究组合',btn('前往我的模拟组合','poolTab',1))
 function page(){
  return `<div class="heading"><h1>研究成果跟踪</h1>${action(btn('本地快照','handoffs'),btn('我的组合','poolTab',1))}</div>
   <div class="rt-toolbar">${tabs(filters,filter,'trackFilter','rb-tabs')}<small id="rt-refresh" role="status"></small></div>
   <div id="handoff-progress" class="rt-page" aria-label="研究成果列表">正在查询提交记录…</div>`
 }
 function recent(){
  return `<section class="rb-section"><div class="rb-head"><h2>近期交接</h2>${moreLink('查看全部','progress')}</div>
   <div id="recent-tracking" class="rt-latest">正在查询提交记录…</div></section>`
 }
 function list(){
  if(compact&&!records.length)return emptyList()
  if(compact)return records.map(t=>btn(`<span class="cut">${esc(t.name)}</span><small>${version(t)}</small><span class="cut">${esc(t.factor?.name||'—')}</span>${status(t)}<time>${date(t.updatedAt)}</time>`,'resultDetail',key(t),'plain rt-link',`title="查看${esc(t.name)}详情"`)).join('')
  const rows=records.filter(t=>!filter||group(t.status)===filter).map(t=>{
   const f=t.factor
   const name=btn(esc(t.name),'resultDetail',key(t),'fund')+'<small>'+ui.origin(t)+'</small>'
   const analysis=f?`${esc(f.name)}<small>${esc(f.asOf)} · ${direction(f)}</small>`:'—'
   return [name+`<small>${t.funds.length} 只基金</small><small class="rt-narrow">${esc(f?.name||'')}<time>${date(t.submittedAt)}</time></small>`,analysis,date(t.submittedAt),status(t),
    gain(t.backtest?.totalReturn),percent(t.backtest?.maxDrawdown),value(t.product?.name),
    action(btn('查看详情','resultDetail',key(t)),!f?btn('去分析','analyze',t.source):'')]
  })
  return table(['研究组合','分析因子','提交时间','当前进度','回测收益','最大回撤','关联产品','操作'],rows,[4,5],'rt-list',records.length?'没有符合该状态的研究组合':
   '暂无正式提交的研究组合。请在「我的研究」选择包含 4 至 5 只基金的模拟组合，点击「提交因子分析」。<br>'+btn('前往我的模拟组合','poolTab',1))
 }
 function nextStep(t){
  const messages={
   WAIT_ALLOCATION:'研究员选择因子，预览权重后提交运营。',
   WAIT_ACCEPT:'等待交易员在「投研交接」中接收方案。',
   STRATEGY_CREATED:'等待交易员运行区间回测。',
   BACKTESTED:'回测已完成，交易员核对结果后可提交产品审核。',
   DRAFT:'产品草稿已生成，等待运营提交审核。',
   SUBMITTED:'产品已送审，等待管理员复核。',
   PENDING_APPROVAL:'等待管理员复核。',UNDER_REVIEW:'等待管理员复核。',
   APPROVED:'审核已通过，等待上架。',LISTED:'产品已上架，客户可在「投顾组合」查看。',
   REJECTED:'产品已退回运营，审核意见见下方。'
  }
  return esc(messages[t.status]||'')
 }
 function timeline(t){
  const first=t.steps.findIndex(s=>s.status==='PENDING')
  const steps=t.steps.map((s,i)=>{
   const awaiting=i===first&&!terminal.includes(t.status)
   const state=s.status==='DONE'?'done':s.status==='REJECTED'?'rejected':awaiting?'current':''
   const note=state==='current'?'待处理':s.status==='PENDING'?'未开始':s.status==='REJECTED'?'已驳回':'已完成'
   return `<li class="${state}"><b>${esc(s.label)}</b><span>${esc(s.actor||note)}</span>${s.at?`<time title="${esc(s.at)}">${date(s.at)}</time>`:''}</li>`
  }).join('')
  const opinions=t.steps.filter(s=>s.opinion).map(s=>`<p><b>${s.key==='REVIEW'?'审核':'送审'}意见</b>${esc(s.opinion)}</p>`).join('')
  return `<div class="rt-next">${status(t)}<span>${nextStep(t)}</span>${!t.factor?btn('去分析','analyze',t.source):''}</div>
   <ol class="rt-steps" aria-label="处理记录">${steps}</ol>${opinions?`<div class="rt-opinion">${opinions}</div>`:''}`
 }
 function details(t){
  const f=t.factor,bt=t.backtest
  const weight=ppm=>ppm==null?'—':+(ppm/10000).toFixed(4)+'%'
  const prior=t.portfolioId&&records.filter(x=>x.portfolioId===t.portfolioId&&x.revision<t.revision)
     .sort((a,b)=>b.revision-a.revision||String(b.updatedAt).localeCompare(String(a.updatedAt)))[0]
  let delta=''
  if(prior){
    const codes=new Set([...t.funds,...prior.funds].map(x=>x.code))
    const changed=[...codes].flatMap(code=>{
      const old=prior.funds.find(x=>x.code===code),now=t.funds.find(x=>x.code===code)
      return old?.originalPpm===now?.originalPpm?[]:[esc((now||old).name)+'　'+weight(old?.originalPpm)+' → '+weight(now?.originalPpm)]
    })
    const note=prior.steps.filter(s=>s.opinion).at(-1)?.opinion
    delta=`<section class="wm-evidence"><div class="between"><b>研究权重变化　${version(prior)} → ${version(t)}</b>${btn('查看上一版','resultDetail',key(prior))}</div>
      ${note?`<p>上版意见　${esc(note)}</p>`:''}<p>${changed.join('<br>')||'成分与研究权重未变化'}</p></section>`
  }
  const weightRows=t.funds.map(x=>{
   const d=x.adjustedPpm==null?null:x.adjustedPpm-x.originalPpm
   return [value(x.name)+'<small class="rt-narrow">'+esc(x.code)+'</small>',esc(x.code),weight(x.originalPpm),weight(x.adjustedPpm),
    d==null?'—':(d>0?'+':'')+Number((d/10000).toFixed(4))+'<span class="rt-suffix"> 个百分点</span>']
  })
  const state={PENDING:'待审核',CANCELLED:'已撤回',APPROVED:'已通过',REJECTED:'已驳回'}
  const rounds=(t.reviews||[]).map((r,i)=>[
   '第 '+(i+1)+' 轮',
   value(r.submitter)+'<small>'+date(r.submittedAt)+'</small>',esc(state[r.status]||r.status),
   value(r.operator)+'<small>'+date(r.decidedAt)+'</small>',
   (r.opinion&&['PENDING','CANCELLED'].includes(r.status)?'送审意见　':'')+value(r.opinion)
  ])
  const history=rounds.length?'<h3>审核记录</h3>'+table(['轮次','送审人','状态','处理人','意见'],rounds,[],'rt-reviews'):''
  const sub=f?`${esc(f.name)} · ${direction(f)} · 观测日 ${esc(f.asOf)}`:'尚未提交因子方案'
  const kv=(label,v)=>`<div><dt>${label}</dt><dd>${v}</dd></div>`
  const stats=bt?`<h3>回测结果 <small>${value(bt.startDate)} 至 ${value(bt.endDate)}</small></h3>
   <dl class="rt-stats">${kv('区间收益',gain(bt.totalReturn))}${kv('最大回撤',percent(bt.maxDrawdown))}${kv('年化收益',gain(bt.annualReturn))}${kv('年化波动率',percent(bt.volatility))}</dl>`:''
  const link=r=>r?`${value(r.name)} <small>${value(r.code)}</small>`:'—'
  return `<div class="rt-detail">方案来源　${ui.origin(t)}${timeline(t)}${delta}
   <h3>组合配置明细 <small>${sub}</small></h3>
   ${table(['基金名称','代码','初始权重','因子配权','权重变化<small class="rt-narrow">百分点</small>'],weightRows,[2,3,4],'rt-holdings')}
   ${stats}${history}
   <dl class="rt-info">${kv('关联策略',link(t.strategy))}${kv('关联产品',link(t.product))}
   ${t.auditNo?kv('审核编号',esc(t.auditNo)):''}${kv('提交记录',version(t)+' · '+esc(t.source.slice(0,12)))}${t.signal?kv('方案编号',esc(t.signal.slice(0,12))):''}</dl></div>`
 }
 function open(id){
  const t=records.find(row=>key(row)===id)
  if(!t)return
  selected=t
  pop(`${esc(t.name)}　<small>${version(t)}</small>`,details(t),true)
  document.querySelector('dialog').classList.add('rt-dialog')
 }
 function paint(){
  const scroller=root.querySelector('.scroll')
  const left=scroller?.scrollLeft||0
  root.innerHTML=list()
  if(left&&root.querySelector('.scroll'))root.querySelector('.scroll').scrollLeft=left
 }
 function choose(i){
  filter=i
  root.parentElement.querySelectorAll('[data-a="trackFilter"]').forEach((node,k)=>{
   node.setAttribute('aria-pressed',String(i===k))
   node.classList.toggle('on',i===k)
  })
  paint()
 }
 async function refresh(){
  const current=root
  if(!current?.isConnected||document.hidden||refreshing===current)return
  refreshing=current
  try{
   const payload=await request('/api/research-activity/tracking'+(compact?'?limit=3':''))
   if(!current.isConnected||current!==root)return
   const changed=JSON.stringify(records)!==JSON.stringify(payload)
   records=payload
   if(changed||!root.dataset.loaded)paint()
   root.dataset.loaded='1'
   const updated=document.getElementById('rt-refresh')
   if(updated)updated.textContent='更新于 '+new Date().toLocaleTimeString('zh-CN',{hour12:false})
   const modal=document.querySelector('dialog[open] .rt-detail')
   if(modal&&selected&&changed){
    // Only replace the same scheme. A previously unallocated version can acquire its first scheme.
    const row=records.find(t=>key(t)===key(selected))||(!selected.signal&&records.find(t=>t.source===selected.source))
    if(row&&JSON.stringify(row)!==JSON.stringify(selected)){
     selected=row
     modal.outerHTML=details(row)
    }
   }
  }catch(e){
   if(!current.isConnected||current!==root)return
   delete root.dataset.loaded
   root.innerHTML=empty('暂时无法读取研究成果',btn('重新加载','refreshTracking'))
   const stamp=document.getElementById('rt-refresh')
   if(stamp)stamp.textContent='更新失败'
  }finally{if(refreshing===current)refreshing=null}
 }
 function mount(){
  clearInterval(timer)
  root=document.querySelector('#handoff-progress, #recent-tracking')
  if(!root)return
  const small=root.id==='recent-tracking'
  if(small!==compact)records=[]
  compact=small
  if(records.length)paint()
  refresh()
  timer=setInterval(refresh,compact?15000:5000)
 }
 document.addEventListener('visibilitychange',()=>{if(!document.hidden)refresh()})
 return {page,recent,open,choose,refresh,mount,reset:()=>{filter=0}}
}
