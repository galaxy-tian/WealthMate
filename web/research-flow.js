// The comparison, team shortlist and saved portfolio have different lifetimes.
export function createResearchFlow(ui){
 const {esc,btn,primary,action,team,F,$,$$,msg,render,pop,share,table}=ui
 let poolIds=[],reviewing=null
 const entry=id=>team.getData().pool.find(p=>p.fund===id)
 const status=id=>entry(id)?.state||'未入池'
 const chosen=()=>poolIds=poolIds.filter(id=>F(id)&&team.active(id))
 const formal=id=>status(id)==='正式入池'
 const warn=()=>team.getData().publishPolicy==='warn'
 const name=id=>F(id)?.name||entry(id)?.name||'基金 #'+id
 const poolPick=id=>`<input type="checkbox" data-pool-pick="${id}" aria-label="选择${esc(name(id))}" ${poolIds.includes(id)?'checked':''} ${F(id)?'':'disabled title="缺少共同净值样本"'}>`
 function poolBar(){
   const ids=chosen()
   if(!ids.length)return ''
   return `<div class="basket between"><div class="rf-text"><b>已选 ${ids.length} 只 · 正式入池 ${ids.filter(formal).length} 只</b><small>可继续跨页勾选，建组合时可调整成分。提交因子分析至少需要 4 只。</small></div>${action(btn('清空选择','flowClear'),primary('用所选基金构建组合','flowBuild'))}</div>`
 }
 function changePool(id,on){
   if(on&&poolIds.length>=68){msg('单个组合最多 68 只基金');on=false}
   poolIds=poolIds.filter(x=>x!==id)
   if(on)poolIds.push(id)
   $('#poolSelected').innerHTML=poolBar()
   for(const box of $$('[data-pool-pick]'))box.checked=poolIds.includes(+box.dataset.poolPick)
 }
 function comparePanel(ids){
   const active=ids.filter(id=>team.active(id))
   return `<section class="rf-compare"><div class="between"><div class="rf-text"><b>团队入池决策</b><small>${active.length} / ${ids.length} 只在池 · 进入团队基金池时将自动勾选本次在池基金</small></div>
     ${primary('进入团队基金池'+(active.length?'（'+active.length+'）':''),'flowTeam','',!active.length)}</div>
     <div class="rf-candidates">${ids.map(id=>`<div><div class="rf-text"><b title="${esc(name(id))}">${esc(name(id))}</b><small>${esc(F(id).code)} · ${esc(status(id))}${team.waiting(id).length?' · 待复评':''}</small></div>
     ${formal(id)?btn('查看档案','wmFile',id):btn(team.active(id)?'调整状态':'评估入池','flowAdmit',id)}</div>`).join('')}</div></section>`
 }
 function check(p){
   const rows=p.ids.map((id,i)=>{
     const r=p.reasons?.[id]
     return {id,weight:share(p,i),state:status(id),pending:team.waiting(id).length,
       missing:[!r?.role?.trim()&&'作用',!r?.why?.trim()&&'依据'].filter(Boolean)}
   })
   const total=rows.reduce((n,r)=>n+Math.round(r.weight*10000),0)
   const problems=rows.some(r=>!formal(r.id)||r.missing.length||r.pending)
   const blocks=[]
   if(p.archived)blocks.push('请先恢复已归档的组合')
   if(rows.length<4)blocks.push('还需添加 '+(4-rows.length)+' 只基金')
   if(rows.length>68||rows.some(r=>!F(r.id)))blocks.push('请核对成分数量与净值样本')
   if(total!==1000000)blocks.push('请将权重调整至 100%')
   const summary='正式入池 '+rows.filter(r=>formal(r.id)).length+'/'+rows.length+'　配置理由完整 '+rows.filter(r=>!r.missing.length).length+'/'+rows.length+'　待复评 '+rows.reduce((n,r)=>n+r.pending,0)+' 项'
   return {rows,problems,blocks,summary,weight:total/10000}
 }
 function panel(p,saved,dirty){
   if(saved?.archived)return ''
   const {summary,blocks}=check(p)
   const digest=!dirty&&ui.digest(saved)
   const caption=dirty?'保存后可提交因子分析':digest?'本版已提交因子分析':'提交前检查 · '+(warn()?'提醒确认':'严格模式')
   const next=dirty?'':digest?primary('进入研究组合分析','analyze',digest):primary('提交因子分析','flowPublish')
   return `<div class="rf-panel between"><div class="rf-text"><b>${caption}${blocks.length?' · '+blocks.join('，'):''}</b><small>${summary}</small></div>${action(digest?btn('查看进度','progress'):btn('配置作用与依据','flowEdit'),next)}</div>`
 }
 function grid(rows){
   return table(['基金名称','权重','入池状态','配置理由','复评'],rows.map(r=>[
     esc(name(r.id)),Number(r.weight.toFixed(4))+'%',
     formal(r.id)?'正式入池':btn(esc(r.state)+' · 处理','flowFix',r.id),
     r.missing.length?btn('补充'+r.missing.join('和'),'flowReasons',r.id):'已填写',
     r.pending?btn('待复评 '+r.pending+' 项','wmPending',r.id):'无待办'
   ]),[1],'rf-grid')
 }
 async function review(p){
   if(!p||p.archived)return msg('请选择可用的已保存组合')
   if(ui.guard(p))return
   const packet=ui.digest(p)
   if(packet)return pop('本版已提交因子分析',action(btn('查看进度','progress'),primary('进入研究组合分析','analyze',packet)))
   if(!await team.sync())return
   const {rows,blocks,summary,weight,problems}=check(p)
   const caution=warn()&&problems
   const blocked=!!blocks.length||(!warn()&&problems)
   reviewing={p,caution,blocked}
   const notice=blocks.concat(!problems?[]:caution?['提醒模式下，勾选确认后可带以上问题提交']:['严格模式下，所有成分均需正式入池、填写配置作用与依据并完成复评'])
   pop('提交前核对',`<div class="rf-review"><b>${esc(p.name)} · 第 ${p.revision} 版</b>
     <p>${rows.length} 只基金　权重合计 ${weight}%　${summary}</p>
     ${grid(rows)}<p>${notice.length?notice.join('。')+'。':'检查通过。将按本版基金和权重提交，后续编辑不会改变此次交接。'}</p>
     ${caution&&!blocked?'<label><input type="checkbox" id="rfAck"> 我已核对以上问题，确认继续提交本版组合</label>':''}
     ${action(btn('调整成分','flowAdjust'),btn('取消','close'),primary('确认提交因子分析','flowConfirm','',blocked||caution))}</div>`,true)
   $('#rfAck')?.addEventListener('change',e=>{$('[data-a=flowConfirm]').disabled=!e.target.checked})
 }
 function handle(a,v){
   const id=+v
   switch(a){
     case 'flowClear':poolIds=[];return changePool(0,false)
     case 'flowBuild':return ui.build(chosen())
     case 'flowAdmit':return team.openEntry(id)
     case 'flowTeam':poolIds=ui.basket().filter(id=>team.active(id));return team.handle('wmPool','0')
     case 'flowEdit':return team.handle('wmReasons','')
     case 'flowPublish':return review(ui.current())
     case 'flowFix':return team.openEntry(id,()=>review(reviewing.p))
     case 'flowReasons':return team.openReasons(reviewing.p,async next=>{
       const saved=await ui.updateSaved(next)
       if(saved){render();return review(saved)}
     },id)
     case 'flowAdjust':return ui.adjust(reviewing.p)
     case 'flowConfirm':
       if(!reviewing||reviewing.blocked||(reviewing.caution&&!$('#rfAck')?.checked))return
       return ui.publish(reviewing.p,reviewing.caution)
   }
 }
 return {poolPick,poolBar,changePool,comparePanel,panel,review,handle,
   build:()=>ui.build(chosen()),buildFromComparison:()=>ui.build(ui.basket().filter(id=>team.active(id)))} 
}
