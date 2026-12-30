import {screening} from './screening.js'
// Shared team research. Read-only portfolio snapshots are keyed by simulation/product and revision.
export function createTeam(ui,initial){
 const {root,$,$$,esc:e,btn,primary,field,table,ops,title,section,hint,empty,action,tabs,select,request,pop,render,msg,go,F,work,launch,csv,icons}=ui
 let data=initial||{pool:[],events:[],history:[],plans:[],links:[]},poolTab=0,tab=0,query='',filter='',saving=false,seq=0
 const find=id=>data.pool.find(f=>f.fund===+id)
 const active=id=>!!find(id)&&find(id).state!=='已移出'
 const related=id=>data.links.filter(p=>p.fund===+id)
 const waiting=id=>data.events.filter(t=>!t.closed&&(!id||t.fund===+id))
 const live=()=>data.pool.filter(t=>active(t.fund))
 const plus=(date,n)=>new Date(Date.parse(date)+n*86400000).toISOString().slice(0,10)
 const today=()=>data.today||new Date().toISOString().slice(0,10)
 const label=(text,value)=>`<label class="wm-field"><span>${text}</span>${value}</label>`
 const area=(id,placeholder,value='',max=800)=>`<textarea id="${id}" rows="3" maxlength="${max}" placeholder="${placeholder}">${e(value)}</textarea>`
 const value=id=>$('#'+id)?.value.trim()||''
 const button=(t,a,v='',c='')=>btn(t,'wm'+a,v,c)
 const foot=(t,a,v,extra='')=>`<div class="wm-foot">${extra}${btn('取消','close','','muted')}${primary(t,'wm'+a,v)}</div>`
 const state=s=>`<span class="wm-state ${s==='重点观察'?'attention':s==='已移出'?'off':''}">${e(s)}</span>`
 const when=s=>e(s?.slice(0,16)||'—')
 const draw=(t,html,wide=false)=>{pop(t,'<div class="wm-body">'+html+'</div>',wide);$('dialog').classList.add('wm-sheet');$('.dialogbody').scrollTop=0}
  // A different dialog replaces this node, so a cancelled form cannot affect the next edit.
  const forms=new WeakMap(),currentForm=()=>$('dialog[open] .wm-body')
 const stack=(h,b)=>`<div class="wm-stack"><div>${h}</div><small>${b}</small></div>`
 const text=(s,max=50)=>`<span class="wm-wrap" title="${e(s)}">${e(s?.length>max?s.slice(0,max)+'…':s||'—')}</span>`
 const fund=f=>stack(F(f.fund)?btn(e(f.name),'detail',f.fund,'fund'):e(f.name),e(f.code)+'　'+e(f.type))
 const phase=p=>({LISTED:'已上架',SUSPENDED:'暂停中',DRAFT:'产品草稿',SUBMITTED:'审核中',APPROVED:'待上架',OFFLINE:'已下架',TERMINATED:'已终止',REJECTED:'已退回'})[p.stage]||p.stage
 const source=p=>'组合 #'+p.pid+(p.product?'　产品 #'+p.product:'')
 const weight=p=>+Number(p.weight).toFixed(4)+'%'
 const purpose=(p,id)=>[p.reasons?.[id]?.role,p.reasons?.[id]?.why].filter(Boolean).join(' · ')
 function trend(id){
   const f=F(id)
   if(!f)return '—'
   const a=ui.stats(f,63)
   return `<span class="wm-spark" title="近 63 个共同观测日，截至 ${e(ui.asof())}">${ui.spark(a,'#6841c2')}${ui.change(a.ret)}</span>`
 }
 const reason=(p,id)=>button(text(purpose(p,id)||'填写理由',22),'Reasons',id,'wm-why')
 const entry=(f,full=false)=>active(f.id)?button(full?'研究档案':state(find(f.id).state),'File',f.id):button('加入基金池','Edit',f.id)
 const linksTable=id=>table(['关联组合','进度','配置权重','配置依据','持有该基金的账户'],related(id).map(p=>[
    stack(e(p.name),source(p)),stack(e(phase(p)),p.listed?'上架于 '+e(p.listed.slice(0,10)):''),
    weight(p),text(purpose(p,id)),p.product?p.accounts+' 户':'—']),[2,4],'','暂无关联组合')
 const archive=f=>`<dl class="wm-facts"><dt>研究状态</dt><dd>${state(f.state)}　${e(f.editor)}</dd><dt>入池时间</dt><dd>${when(f.added)}</dd><dt>入池理由</dt><dd>${e(f.thesis)}</dd><dt>关注风险</dt><dd>${e(f.risk)}</dd><dt>监测条件</dt><dd>${e(limits(f))}</dd><dt>复评周期</dt><dd>${f.cycle} 天　上次 ${e(f.reviewed||'—')}　下次 ${f.state==='已移出'?'—':e(f.due)}</dd></dl>`
 function limits(f){
   return [['dd','最大回撤 > '],['vol','年化波动率 > '],['floorRet','区间收益 < ']].filter(([k])=>f[k]!=null).map(([k,t])=>t+f[k]+'%').join('　')||'仅定期及人工复评'
 }
 function detail(f,i){
   const id=f.id,p=find(id)
   if(i===7)return section('关联组合',linksTable(id)+hint('权重为当前研究方案或产品的配置目标。持有账户仅统计该产品下已确认份额大于零的账户。'))
   if(i===8){
     const records=data.history.filter(h=>h.fund===id).map(h=>[h.stamp,h.verb,h.author,button('查看档案','History',h.id)])
     for(const t of data.events.filter(t=>t.fund===id))records.push([t.stamp,t.kind,t.author,button(t.closed?'查看结论':'开始复评','Review',t.id)])
     return section('研究历史',table(['时间','变更事项','记录人','操作'],records.sort((a,b)=>b[0].localeCompare(a[0])).map(r=>r.map((s,j)=>j===3?s:e(s))),[],'','暂无变更记录'))
   }
   if(!p)return empty('尚未建立团队研究档案',entry(f))
   return section('研究档案',archive(p),action(button(active(id)?'编辑档案':'重新入池','Edit',id),active(id)?button('登记异动','Event',id):''))+
     section('最新研究事项',events(data.events.filter(t=>t.fund===id).slice(0,5),true))
 }
 function summary(){
   const count=new Set(waiting().map(t=>t.fund)).size
   const rows=[['团队基金池',live().length,'只','Pool',0],['研究组合',new Set(data.links.map(l=>l.ref)).size,'个','Links',0],['待复评基金',count,'只','Monitor',1],['近 7 日新增事项',data.events.filter(t=>t.stamp.slice(0,10)>=plus(today(),-6)).length,'条','Monitor',0]]
   return '<div class="wm-stats">'+rows.map(([k,n,unit,a,v])=>button(`<span>${k}</span><strong>${n}</strong><small>${unit}</small>`,a,v,'plain')).join('')+'</div>'
 }
 function home(){
   return `<div class="rb-grid wm-tasks"><section class="rb-section"><div class="rb-head"><h2>待处理事项</h2>${button('全部待复评　›','Monitor',1)}</div>${
   waiting().slice(0,4).map(t=>button(`<time>${t.day.slice(5)}</time><span class="cut">${e(find(t.fund).name)}</span><span>${e(t.kind)}</span><b>复评</b>`,'Review',t.id,'plain wm-line')).join('')||empty('暂无待复评事项',button('查看监测条件','Monitor',0))}</section>
   <section class="rb-section"><div class="rb-head"><h2>团队研究动态</h2>${button('团队基金池　›','Pool',0)}</div>${
   data.history.slice(0,4).map(t=>button(`<time>${t.stamp.slice(5,10)}</time><span class="cut">${e(t.payload.name)}</span><span>${e(t.verb)}</span><small>${e(t.author)}</small>`,'History',t.id,'plain wm-line')).join('')||empty('入池和复评记录会保存在这里',btn('筛选基金','fundNav',0))}</section></div>`
 }
 const sc=screening({...ui,get:()=>data,find,active,e,button,draw,area,label,foot,value,write,edit})
 const states=['全部在池','正式入池','重点观察','已移出']
 function poolRows(){
   const rows=data.pool.filter(f=>(poolTab?f.state===states[poolTab]:active(f.fund))&&(!query||(f.code+f.name).toLowerCase().includes(query.toLowerCase())))
   return table(['基金名称 / 代码','研究状态','入池理由','63 日走势 / 收益','关联组合','团队评分','下次复评','操作'],rows.map(f=>{
     const id=f.fund,n=waiting(id).length
     const name=active(id)?`<div class="wm-fund-choice">${ui.poolPick(id)}${fund(f)}</div>`:fund(f)
     return [name,state(f.state),text(f.thesis,36),trend(id),button(related(id).length+' 个','Related',id),sc.scoreLink(id),
       active(id)?n?button(n+' 项待复评','Pending',id,'wm-warn'):f.due:'—',
       ops(button('档案','File',id),active(id)?button('登记异动','Event',id):'',button(active(id)?'编辑':'重新入池','Edit',id))]
   }),[],'wm-table wm-pool','暂无匹配基金')+(!rows.length&&!query&&!poolTab?hint('可从智能选基开始研究。体验完整案例请运行「一键体验.cmd」进入独立演示库。'):'')
 }
 function pool(){
   return title('团队基金池',live().length+' 只在池　·　'+live().filter(f=>f.state==='重点观察').length+' 只重点观察　·　'+new Set(waiting().map(t=>t.fund)).size+' 只待复评',
    action(button('入池标准','Rule'),button('智能选基','Picks'),button('构建组合','Build'),primary(icons.add+'新增基金','wmAdd')))+
   `<div class="wm-tools">${tabs(states,poolTab,'wmPool')}${field('wmSearch','基金名称或代码',query,'search')}</div><div id="wmRows">${poolRows()}</div>
   <div id="poolSelected">${ui.poolBar()}</div>`
 }
 function choose(){
   draw('新增基金',field('wmFind','搜索基金名称或代码','','search')+'<div id="wmOptions"></div>')
   choices();$('#wmFind').focus()
 }
 function choices(){
   const q=value('wmFind').toLowerCase()
   $('#wmOptions').innerHTML=ui.book().filter(f=>!active(f.id)&&(f.name+f.code).toLowerCase().includes(q)).map(f=>button(`<small>${f.code}</small><span>${e(f.name)}</span><b>入池</b>`,'Edit',f.id,'plain wm-option')).join('')||empty('没有可添加的基金')
 }
 function openEntry(id,onDone){
   id=Number(id)
   if(!F(id)&&!find(id))return msg('未找到这只基金，请刷新后重试')
   edit(id)
   const form=currentForm()
   if(onDone&&form?.querySelector('[data-a="wmSave"]'))forms.set(form,{onDone})
 }
 function edit(id){
   const p=find(id),f=F(id)||p,x=sc.score(id),newItem=!active(id)
   if(newItem&&(!x||x.errors.length))return sc.open(id)
   const advice=x?.advice==='正式入池'?'正式入池':'重点观察'
   const defaultDays=data.rule?.days||90
   const [thesis,risk]=newItem?sc.explain(x):[p.thesis,p.risk]
   const numeric=(k,t,h)=>label(t,field('wm'+k,h,p?.[k]??'','number','step="0.001"'))
   draw(active(id)?'编辑研究档案':'加入团队基金池',`<h3>${e(f.name)}　<small>${f.code}</small></h3>
   ${newItem?sc.evidence(id):action(button('评估与变化','Assess',id))}
   ${label('入池理由',area('wmThesis','选择这只基金的依据是什么？',thesis))}
   ${label('主要风险',area('wmRisk','哪些变化会影响原有判断？',risk,600))}
   <div class="wm-cols">${label('研究状态',select('wmState',states.slice(1,3),newItem?advice:p.state,'研究状态'))}
   ${label('复评周期（天）',field('wmCycle','1–730',newItem?defaultDays:p.cycle,'number','min="1" max="730"'))}
   ${label('下次复评',field('wmDue','下次复评',active(id)?p.due:plus(today(),newItem?defaultDays:p.cycle),'date'))}</div>
   ${newItem?`<div id="scJudge" ${advice===x.advice?'hidden':''}>${label('人工判断 · 与模型建议不同',area('scReason','请补充保留研究或调整状态的原因'))}</div>`:''}
   <div><h3>异动阈值</h3>${hint('按最近 63 个净值日计算，留空的指标不触发提醒。')}</div>
   <div class="wm-cols">${numeric('dd','最大回撤上限 %','如 10')}${numeric('vol','年化波动上限 %','如 25')}${numeric('floorRet','收益下限 %','如 -5')}</div>
   ${foot(active(id)?'保存档案':'确认入池','Save',id,active(id)?button('移出基金池','Remove',id,'wm-remove'):'')}`)
 }
 const eventDetail=t=>t.kind==='准入复核'?t.detail.replace(/(?:^|(?<=· ))V\d+ · /,''):t.detail
 function events(list,compact=false){
   return table(['基金','事项 / 日期','触发依据','涉及组合','状态','操作'],list.map(t=>[
    fund(find(t.fund)),stack(e(t.kind),t.day),text(eventDetail(t),compact?36:62),
    (t.closed?t.result.decisions.length:related(t.fund).length)+' 个',
    t.closed?stack('已归档',when(t.closed)):state('待复评'),
    ops(button(t.closed?'查看结论':'开始复评','Review',t.id),t.closed&&!compact?button('导出','Export',t.id):'')
   ]),[],'wm-table wm-events',tab===2?'暂无归档记录':'暂无研究事项')
 }
 function monitor(){
   const list=data.events.filter(t=>(!filter||t.fund===+filter)&&(tab===0||(tab===1?!t.closed:t.closed)))
   const sorted=tab===2?list.sort((a,b)=>b.closed.localeCompare(a.closed)):list
   return title('投后跟踪',live().length+' 只基金持续监测',action(button('立即检测','Scan'),primary(icons.add+'登记异动','wmEvent','',!live().length)))+
   `<div class="wm-tools">${tabs(['异动监测','待复评 '+waiting().length,'复评记录'],tab,'wmTab')}${select('wmFilter',[['','全部基金'],...data.pool.map(f=>[f.fund,f.code+'　'+f.name])],filter,'按基金筛选')}</div>`+
   (tab===0?hint('每 5 分钟检查准入标准、观察线、净值指标和复评日期。公告、经理及费率变化可手动登记。'):'')+
   events(sorted)+(tab===0?section('监测清单',table(['基金','触发条件 · 近 63 个净值日','下次复评','待处理','操作'],live().filter(f=>!filter||f.fund===+filter).map(f=>[
    fund(f),text(limits(f),100),f.due,waiting(f.fund).length+' 项',button('调整条件','Edit',f.fund)
   ]),[],'wm-table','暂无在池基金'),button('管理基金池','Pool',0)):'')
 }
 function event(id,only){
   draw('登记异动',label('涉及基金',select('wmFund',live().filter(f=>!only||only.includes(f.fund)).map(f=>[f.fund,f.code+'　'+f.name]),id,'涉及基金'))+
    `<div class="wm-cols two">${label('事项类型',select('wmKind',['基金经理变更','重大公告','费率变更','风格变化','主动复评'],'','事项类型'))}${label('发生日期',field('wmDay','发生日期',today(),'date','max="'+today()+'"'))}</div>`+
    label('事件说明与来源',area('wmInfo','记录公告出处、变化内容和需要核实的问题','',1000))+foot('登记并加入待复评','Log'))
 }
 function line(p,id){
   return `<div class="wm-plan">${stack(e(p.name),source(p)+'　·　'+e(phase(p)))}<strong>${weight(p)}</strong></div>${hint(e(purpose(p,id)||'尚未填写配置理由')+(p.product?'　·　实际持有 '+p.accounts+' 户':''))}`
 }
 function review(id){
   const t=data.events.find(o=>o.id===id),f=find(t.fund),r=t.result
   const plans=r?r.decisions.map(d=>d.link):related(t.fund)
   const choices=['维持配置','持续观察','调整权重','替换基金']
   const rows=plans.map((p,i)=>{
    const d=r?.decisions[i]
    const matches=data.plans.filter(a=>a.eventId===id&&a.sourceKey===p.ref)
    return `<section class="wm-decision">${line(p,t.fund)}${r?`<p><b>${e(d.choice)}</b>　${e(d.reason)}</p>`+
      (matches.map(a=>hint(e(a.name||'组合 #'+a.pid)+'　'+(a.digest?'已交接':'已保存'))).join(''))+
      (choices.slice(2).includes(d.choice)?action(button(matches.length?'另建调整方案':'生成调整方案','Adjust',id+':'+i),matches.some(a=>a.digest)?btn('查看交接','progress'):''):''):
      `<div class="wm-decision-row">${select('wmChoice'+i,[['','选择决策'],...choices],'','组合决策 '+(i+1))}${field('wmWhy'+i,'说明这个组合的决策依据','','text','maxlength="400"')}</div>`}</section>`
   }).join('')
   draw((r?'复评记录':'基金复评')+'　<small>#'+id+'</small>',`<div>${fund(f)}</div>
   <div class="wm-evidence"><b>${e(t.kind)}</b>　<small>${t.day}　·　${e(t.author)}</small><p>${e(eventDetail(t))}</p></div>
   ${t.evidence.assessment?hint('触发时评分 '+(t.evidence.assessment.score??'—')+'　·　行情 '+(t.evidence.assessment.date||'不足')):''}
   ${!r?sc.changes(t.fund):''}
   <div><h3>事件发生时的研究依据</h3><p>${e(t.evidence.thesis)}</p>${hint('关注风险　'+e(t.evidence.risk))}</div>
   ${(r?.before||f).thesis!==t.evidence.thesis?hint('复评前最新依据　'+e((r?.before||f).thesis)):''}
   ${!r&&F(t.fund)?`<div class="wm-eval"><div><small>63 个共同观测日 · 截至 ${e(ui.asof())}</small>${trend(t.fund)}</div><div><small>最大回撤</small><strong>${ui.pct(ui.stats(F(t.fund),63).dd)}</strong></div><div><small>年化波动率</small><strong>${ui.pct(ui.stats(F(t.fund),63).vol)}</strong></div></div>`:''}
   ${r?`<div><h3>复评结论</h3><p>${e(r.conclusion)}</p>${hint(e(t.reviewer)+'　'+when(t.closed)+'　·　'+e(r.state)+'　·　下次 '+r.next)}</div>`:
   label('复评结论',area('wmVerdict','原有判断是否成立？说明新的证据和结论。'))}
   <div><h3>关联组合　${plans.length}</h3>${rows||hint('当前没有关联组合，仅归档基金研究结论。')}</div>
   ${r?`<div class="wm-foot">${button('导出记录','Export',id)}${primary('完成','close')}</div>`:
   `<div class="wm-cols two">${label('复评后状态',select('wmState',states.slice(1,3),f.state,'复评后状态'))}${label('下次复评',field('wmDue','下次复评',plus(today(),f.cycle),'date'))}</div>`+
   hint('归档后可生成调整方案。保存和提交新组合前，原有方案保持不变。')+foot('确认并归档','Archive',id)}`,true)
 }
 function exportReview(id){
   const t=data.events.find(o=>o.id===id),r=t.result
   const out=[['复评编号','基金代码','基金','事件日期','事项','说明','原入池理由','风险','复评结论','状态','下次复评','组合标识','组合名称','阶段','权重%','持有账户','配置依据','决策','理由','复评人','归档时间']]
   for(const d of r.decisions.length?r.decisions:[{}]){
    const p=d.link
    out.push([id,t.evidence.code,t.evidence.name,t.day,t.kind,t.detail,t.evidence.thesis,t.evidence.risk,r.conclusion,r.state,r.next,p?.ref,p?.name,p?phase(p):'',p?.weight,p?.accounts,p?purpose(p,t.fund):'',d.choice,d.reason,t.reviewer,t.closed].map(x=>typeof x==='string'&&/^\s*[=+@-]/.test(x)?"'"+x:x))
   }
   csv('复评记录_'+t.evidence.code+'_'+id,out)
 }


 function openReasons(p,onApply,id){
   draw('组合配置理由',hint('随组合一同保存，每个版本独立保留。')+p.ids.map((fid,i)=>{
     const r=p.reasons?.[fid]
     return `<section><h3>${e(F(fid)?.name||find(fid)?.name||'基金 #'+fid)}　<small>${+ui.share(p,i).toFixed(4)}%</small></h3>
     <div class="wm-decision-row">${field('role'+fid,'组合中的作用',r?.role,'text','maxlength="40" list="wmRoles"')}${field('why'+fid,'配置依据',r?.why,'text','maxlength="300"')}</div></section>`
   }).join('')+'<datalist id="wmRoles"><option>核心配置</option><option>风险缓冲</option><option>收益增强</option><option>分散风险</option></datalist>'+foot('应用至组合','Apply'),true)
   forms.set(currentForm(),{p,onApply})
   if(id)$('#role'+id)?.focus()
 }
 function origin(t){
   const match=data.plans.find(a=>a.digest===t.source)
   return match?button('投后调整 · 复评 #'+match.eventId,'Review',match.eventId):'常规构建'
 }
 function context(p){
   const t=p.origin&&data.events.find(a=>a.id===p.origin.event)
   const d=t?.result.decisions.find(a=>a.link.ref===p.origin.ref)
   const saved=ui.db.saved.some(a=>a.key===p.key&&a.name===p.name&&JSON.stringify([a.ids,a.weights,a.reasons])===JSON.stringify([p.ids,p.weights,p.reasons]))
   return `<div class="wm-context"><span>${d?button('复评 #'+t.id,'Review',t.id)+'　'+e(t.evidence.name)+' · '+e(d.choice)+'　'+e(d.reason):(saved?(p.archived?'已归档':'已保存'):'未保存更改')}</span>${saved?button('组合与交接　›','Saved',p.key):''}</div>`
 }
 async function sync(auto=false){
   const version=++seq
   try{
    const next=await request('/api/team')
    if(version!==seq||(auto&&(saving||ui.editing())))return
    const changed=JSON.stringify(next)!==JSON.stringify(data)
    data=next
    if(auto&&changed)render()
    return true
   }catch(err){msg('团队研究同步失败，请刷新。'+err.message);return false}
 }
 function watch(){
   setInterval(()=>{if(!ui.editing()&&!saving)sync(true)},20000)
 }
 async function write(path,payload,after,form){
   if(saving)return
   saving=true;seq++
   try{
     const id=await request('/api/team/'+path,'POST',payload)
     if(!await sync())return
     if(form&&form!==currentForm())return
     render();await after?.(id)
   }catch(err){msg(err.message)}
   finally{saving=false}
 }
 function adjust(v){
   const [eid,k]=v.split(':').map(Number),t=data.events.find(x=>x.id===eid),d=t.result.decisions[k]
   const ids=d.basket.map(x=>x.id)
   if(ids.some(id=>!F(id)))return msg('该组合存在缺失净值的基金，请先补齐净值')
   const p={name:(d.link.name.slice(0,28)+' · 复评'+eid).slice(0,40),key:null,ids,weights:d.basket.map(x=>x.weight),reasons:d.link.reasons||{},origin:{event:eid,ref:d.link.ref}}
   if(ids.length>5)return ui.large(p,d.choice)
   launch(p)
   ui.editPlan(d.choice)
 }
 function handle(a,v){
   const id=+v,f=find(id)
   switch(a){
    case 'wmRule':case 'wmSaveRule':case 'wmAssess':case 'wmPreset':case 'wmPicks':case 'wmFill':return sc.handle(a,v)
    case 'wmPool': poolTab=id;query='';return go(13)
    case 'wmLinks':return draw('研究组合',table(['组合名称','来源','阶段','成分数'],[...new Set(data.links.map(p=>p.ref))].map(ref=>{
       const plan=data.links.filter(p=>p.ref===ref),p=plan[0];return [e(p.name),source(p),e(phase(p)),plan.length]
    })),true)
    case 'wmMonitor':tab=id;filter='';return go(4)
    case 'wmTab':tab=id;return render()
    case 'wmPending':filter=v;tab=1;return go(4)
    case 'wmBuild':return ui.build()
    case 'wmFile':return draw(e(f.name),archive(f)+sc.changes(id)+action(button('入池评估','Assess',id),button('历史记录','Timeline',id),button('查看关联组合','Related',id),button(active(id)?'编辑档案':'重新入池','Edit',id)))
    case 'wmHistory':{
      const h=data.history.find(t=>t.id===id)
      return draw(e(h.verb),hint(e(h.payload.name)+'　'+when(h.stamp)+'　'+e(h.author))+archive(h.payload))
    }
    case 'wmTimeline':return draw('研究历史',detail({id},8),true)
    case 'wmRelated':return draw(e(f.name),detail({id},7),true)
    case 'wmAdd':return choose()
    case 'wmEdit':{
      const fromAssessment=$('dialog[open] #modal-title')?.textContent==='入池评估'
      edit(id)
      if(fromAssessment&&$('#wmThesis')){
        $('#wmThesis').focus({preventScroll:true})
        $('#wmThesis').scrollIntoView({block:'center'})
      }
      return
    }
    case 'wmRemove':return draw('移出基金池',hint('移出「'+e(f.name)+'」后停止自动监测。原研究记录和组合配置将保留。')+foot('确认移出','Retire',id))
    case 'wmRetire':return write('pool',{...f,state:'已移出'},()=>msg('已移出，历史记录保留'))
    case 'wmSave':{
      const form=currentForm(),onDone=forms.get(form)?.onDone
      const number=k=>value('wm'+k)===''?null:Number(value('wm'+k))
      if(!value('wmThesis')||!value('wmRisk'))return msg('请填写入池理由和主要风险')
      if(!Number.isInteger(number('Cycle')))return msg('复评周期应填写整天数')
      if($('#scJudge')&&!$('#scJudge').hidden&&!value('scReason'))return msg('请补充人工判断依据')
      return write('pool',{fund:id,ruleVersion:data.rule.version,evaluated:sc.score(id),judgment:value('scReason'),rev:f?.rev||0,state:value('wmState'),cycle:number('Cycle'),thesis:value('wmThesis'),risk:value('wmRisk'),due:value('wmDue'),dd:number('dd'),vol:number('vol'),floorRet:number('floorRet')},()=>{
        if(poolTab&&states[poolTab]!==find(id).state){poolTab=0;render()}
        msg('已保存至团队基金池')
        return onDone?.(id)
      },form)
    }
    case 'wmScan':return write('scan',{},()=>msg('检测完成，当前待复评 '+waiting().length+' 项'))
    case 'wmEvent':return event(id)
    case 'wmLog':{
      const target=value('wmFund')
      if(!value('wmInfo'))return msg('请填写事件说明')
      return write('event',{fund:+target,kind:value('wmKind'),day:value('wmDay'),detail:value('wmInfo')},()=>{tab=1;filter=target;go(4);msg('已同步待复评事项，相同事件只登记一次')})
    }
    case 'wmReview':return review(id)
    case 'wmArchive':{
      const t=data.events.find(t=>t.id===id),p=find(t.fund)
      const decisions=related(t.fund).map(({ref,stage,accounts},i)=>({ref,stage,accounts,choice:value('wmChoice'+i),reason:value('wmWhy'+i)}))
      if(!value('wmVerdict'))return msg('请填写复评结论')
      if(decisions.some(d=>!d.choice||!d.reason))return msg('请为每个组合选择决策并填写依据')
      return write('review',{event:id,rev:p.rev,fund:t.fund,conclusion:value('wmVerdict'),state:value('wmState'),next:value('wmDue'),decisions},()=>{
        tab=2;filter='';go(4);review(id)
      })
    }
    case 'wmExport':return exportReview(id)
    case 'wmAdjust':return adjust(v)
    case 'wmSaved':return ui.saved(v)
    case 'wmReasons':return openReasons(work(),null,id)
    case 'wmApply':{
      const {p,onApply}=forms.get(currentForm())||{}
      if(!p)return
      const reasons=Object.fromEntries(p.ids.map(i=>[i,{role:value('role'+i),why:value('why'+i)}]))
      if(onApply)return onApply({...p,reasons})
      p.reasons=reasons
      ui.saveWork();render();msg('配置依据已应用，点击「保存组合」归档');return
    }
   }
 }
 root.addEventListener('input',({target:t})=>{
   if(t.id==='wmSearch'){query=t.value.trim();$('#wmRows').innerHTML=poolRows()}
   if(t.id==='wmFind')choices()
   if(t.id==='wmCycle'&&t.validity.valid&&t.value)$('#wmDue').value=plus(today(),+t.value)
 })
 root.addEventListener('change',({target:t})=>{if(t.id==='wmState'&&$('#scJudge'))$('#scJudge').hidden=sc.score(+$('.wm-foot [data-a=wmSave]').dataset.v)?.advice===t.value
 if(t.id==='wmFilter'){filter=t.value;render()}})
 return {waiting,event,picks:sc.picks,entry,active,pool,monitor,detail,handle,home,summary,reason,context,origin,sync,watch,openEntry,openReasons,getData:()=>data}
}
