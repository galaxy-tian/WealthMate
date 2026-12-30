import {admissionAi} from './admission-ai.js'
// The server owns eligibility and all rankings. These views only format the returned evidence.
export function screening(ui){
 const {get,find,active,e,$,button,draw,area,label,field,select,foot,value,action,table,btn,hint,primary,msg,write,edit}=ui
 const ai=admissionAi(ui)
 const groups=['债券型','混合型','股票型','指数型','其他']
 const metrics=['252 日收益','回撤控制','波动控制','63 日收益','上涨占比']
 const presets={'稳健配置':[15,35,30,10,10],'均衡配置':[25,25,20,20,10],'成长优选':[35,15,10,30,10]}
 const score=id=>get().scores?.[id],cfg=()=>get().rule,pct=n=>n==null?'—':n.toFixed(2)+'%'
 const badge=x=>x?.advice==='正式入池'?'建议入池':x?.errors.length?x.errors[0]:x?.advice||'暂无评估'
 const scoreLink=id=>button((score(id)?.score??'—')+' 分','Assess',id,'sc-score')
 const block=(a,b)=>`<div class="sc-between"><b>${a}</b><small>${b}</small></div>`
 let query='',type='',status='',onlyNew=false
 function picks(){
   if(!cfg())return hint('团队标准未读取，请刷新。')
   const c=cfg()
   return `<div class="sc-banner"><div>${ui.screenTabs(2)}</div>${action(button(c.name+'　入池标准','Rule'),button('团队基金池　›','Pool',0))}</div>
   <div class="sc-filters">${field('scQ','名称或代码',query,'search')}${select('scType',[['','全部类别'],...groups.map((g,i)=>[i,g])],type,'基金类型')}${select('scState',[['','全部评估结果'],'正式入池','重点观察','暂不推荐','未通过'],status,'评估建议')}
   <label><input id="scOnly" type="checkbox" ${onlyNew?'checked':''}>仅看未入池</label><small id="scCount"></small></div><div id="scRows">${rows()}</div>
   <div id="selected">${ui.selectionBar()}</div>`
 }
 function rows(){
   const order=['正式入池','重点观察','暂不推荐','未通过']
   const list=ui.book().filter(f=>{
     const x=score(f.id)
     return x&&(!onlyNew||!active(f.id))&&(type===''||x.type===+type)&&(!status||x.advice===status)&&(f.name+f.code).toLowerCase().includes(query.toLowerCase())
   }).sort((a,b)=>order.indexOf(score(a.id).advice)-order.indexOf(score(b.id).advice)||score(b.id).score-score(a.id).score||a.code.localeCompare(b.code))
   return `<div class="sc-line"><b>${list.length} 只基金</b>　·　建议入池 ${list.filter(f=>score(f.id).advice==='正式入池').length} 只　·　重点观察 ${list.filter(f=>score(f.id).advice==='重点观察').length} 只　　截至 ${e(ui.asof())}</div>`+
    table(['基金名称 / 代码','比较范围','252 日收益','最大回撤','年化波动','团队评分','评估建议','操作'],list.map(f=>{
     const x=score(f.id),m=x.values||[]
     return [`<div class="wm-fund-choice">${ui.pick(f)}<div class="wm-stack">${btn(e(f.name),'detail',f.id,'fund')}<small>${f.code}</small></div></div>`,e(x.scope||'—')+' · '+(x.n||0)+' 只',m.length?ui.change(m[0]):'—',pct(m[1]),pct(m[2]),scoreLink(f.id),`<span class="sc-mark sc-${order.indexOf(x.advice)}">${e(badge(x))}</span>`,
       action(button('查看依据','Assess',f.id),active(f.id)?button('已在池','File',f.id):x.errors.length?'':button('加入基金池','Edit',f.id))]
    }),[2,3,4,5],'sc-grid','没有符合条件的基金，请调整筛选条件。')
 }
 function rules(){
   const c=cfg()
   if(!c)return msg('请刷新后重试')
   const policy=(get().publishPolicy??c.publishPolicy)==='warn'?'warn':'strict'
   const num=(id,t,val,min=0,max=100)=>field('sc'+id,t,val,'number',`min="${min}" max="${max}" step="1"`)
   draw('团队入池标准',`<div>${block('选基策略','团队共享')}
   <div class="sc-presets">${Object.keys(presets).map(t=>button(t,'Preset',t,c.name===t?'sc-on':'')).join('')}</div></div>
   <div>${block('同类分位权重','<span id="scTotal">合计 100%</span>')}<div class="sc-weights">${metrics.map((m,i)=>label(m,num('W'+i,m,c.weights[i]))).join('')}</div></div>
   <div class="wm-cols two">${label('正式入池参考分',num('Formal','正式入池参考分',c.formal,1))}${label('重点观察参考分',num('Observe','重点观察参考分',c.observe,0,99))}${label('最高风险等级',select('scRisk',[1,2,3,4,5].map(n=>[n,'R'+n]),c.risk,'风险上限'))}${label('默认复评周期（天）',num('Days','复评周期',c.days,1,730))}</div>
   <div>${label('交接策略',select('scPublishPolicy',[['strict','严格校验，全部符合后提交'],['warn','提醒确认，核对例外后提交']],policy,'交接策略'))}
   ${hint('提交因子分析时，逐只检查基金是否正式入池、是否填全组合作用和配置依据、是否还有待复评事项。严格模式须通过全部检查，提醒模式下有例外时须再次确认。')}</div>
   <div>${block('类别准入','252 个共同观测日')}<div class="sc-limit"><small>允许研究</small><small>最大回撤上限 %</small><small>年化波动上限 %</small>
   ${groups.map((t,i)=>`<label><input type="checkbox" id="scAllow${i}" ${c.limits[i][0]?'checked':''}>${t}</label>${num('D'+i,t+'回撤',c.limits[i][1],1)}${num('V'+i,t+'波动',c.limits[i][2],1,500)}`).join('')}</div></div>
   ${hint('同一细分类不足 5 只时扩大至同一大类。少于 3 只不评分。回撤和波动越低越优，其余指标越高越优。固收指数按债券型核验。')}
   <details><summary>历史版本（${get().versions.length}）</summary>${get().versions.map(v=>`<p>${e(v.config.name)}　${e(v.created)}</p><small>权重 ${v.config.weights.join(' / ')}　入池 ${v.config.formal}　观察 ${v.config.observe}　R${v.config.risk}　${v.config.days} 天</small><p>${v.config.limits.map(([on,d,u],i)=>on?groups[i]+' '+d+'% / '+u+'%':'').filter(Boolean).join('，')}</p>`).join('')}</details>
   ${hint('保存后对全团队生效并重新检测在池基金，原有档案和配置保持不变。')}${foot('保存并重新评估','SaveRule',c.version)}`)
 }
 function weights(){return metrics.map((_,i)=>+value('scW'+i))}
 function update(){
   const w=weights(),sum=w.reduce((a,b)=>a+b,0)
   $('#scTotal').textContent='合计 '+sum+'%'
   $('#scTotal').className=sum===100?'':'wm-warn'
   for(const b of ui.$$('.sc-presets button'))b.classList.toggle('sc-on',String(presets[b.dataset.v])===String(w))
 }
 function save(v){
   const inputs=ui.$$('dialog input[type=number]')
   if(inputs.some(n=>!n.value||!n.validity.valid))return msg('请按输入范围填写整数')
   const w=weights(),name=Object.keys(presets).find(t=>String(presets[t])===String(w))||'自定义'
   const limits=groups.map((_,i)=>[+$('#scAllow'+i).checked,+value('scD'+i),+value('scV'+i)])
   if(w.reduce((a,b)=>a+b,0)!==100)return msg('五项权重须合计 100%')
   if(+value('scFormal')<=+value('scObserve'))return msg('正式入池参考分须高于观察线')
   return write('rule',{version:+v,name,weights:w,limits,risk:+value('scRisk'),days:+value('scDays'),formal:+value('scFormal'),observe:+value('scObserve'),publishPolicy:value('scPublishPolicy')},n=>msg('已启用团队标准，在池基金已重新评估'))
 }
 function explain(x){
   if(!x?.rank)return ['有效样本不足，无法计算同类分位。','补齐数据后再评估。']
   const c=cfg(),best=x.rank.map((r,i)=>[i,r*c.weights[i]]).sort((a,b)=>b[1]-a[1])[0][0]
   const weak=x.rank.indexOf(Math.min(...x.rank)),m=x.values
   return [`${x.scope}共 ${x.n} 只样本。${metrics[best]}贡献最高，分位得分 ${x.rank[best]}，按 ${c.weights[best]}% 权重贡献 ${(x.rank[best]*c.weights[best]/100).toFixed(1)} 分。近 252 日收益 ${pct(m[0])}，最大回撤 ${pct(m[1])}。`,
      `${metrics[weak]}在五项中相对靠后（分位得分 ${x.rank[weak]}），复评时重点核对该项变化。${x.errors.length?'未通过项为'+x.errors.join('、')+'。':''}`]
 }
 function changes(id){
   const old=find(id)?.entryScore,x=score(id)
   if(!old||!x)return hint('历史档案没有入池评分快照，保留原始研究依据。')
   const other=old.version!==x.version
   const rerate=old.rank?Math.round(old.rank.reduce((n,r,i)=>n+r*cfg().weights[i],0)/100):null
   return `<div class="sc-changes">${block('入池与当前',other?'标准已更新':'同一标准')}
   <div class="sc-delta"><small>指标</small><small>入池时</small><small>当前</small>
   <span>团队评分</span><b>${old.score}</b><b>${x.score??'—'}</b>
   ${metrics.map((m,i)=>`<span>${['252 日收益','最大回撤','年化波动','63 日收益','上涨占比'][i]}</span><span>${pct(old.values[i])}</span><span>${pct(x.values?.[i])}</span>`).join('')}</div>
   ${hint('入池行情 '+old.date+'　·　'+old.config.name+'　·　'+old.advice)}
   ${other?hint('规则有变化。按当前权重重算入池时的分位为 '+rerate+' 分。'):''}
   ${old.judgment?hint('人工判断　'+e(old.judgment)):''}</div>`
 }
 function evidence(id){
   const x=score(id),c=cfg()
   if(!x)return hint('当前无可用基金数据')
   const l=c.limits[x.type],m=x.values||[]
   const checks=[['研究类别',groups[x.type],l[0]?'允许':'未开放',l[0]],['风险等级','R'+x.risk,'≤ R'+c.risk,x.risk<=c.risk],['共同观测日',m.length?'252 日':'不足','252 日',m.length],['同类样本',x.n??0,'≥ 3',x.n>=3],['最大回撤',pct(m[1]),'≤ '+l[1]+'%',m[1]<=l[1]],['年化波动',pct(m[2]),'≤ '+l[2]+'%',m[2]<=l[2]]]
   return `<div class="sc-grade"><strong>${x.score??'—'}</strong><small>/ 100</small><b>量化建议 · ${e(badge(x))}</b><small>${e(c.name)}</small></div>
   ${ai.panel(id,x)}
   <div>${block('同类分位',e(x.scope||'缺少样本')+' · '+(x.n||0)+' 只　'+(x.date||''))}
   ${x.rank?x.rank.map((r,i)=>`<div class="sc-meter"><span>${metrics[i]}</span><small>${pct(m[i])}</small><i><em style="width:${r}%"></em></i><b>${r}</b><small>× ${c.weights[i]}%</small></div>`).join(''):''}
   ${hint('分位得分按权重加总后取整。正式入池参考 '+c.formal+' 分，重点观察参考 '+c.observe+' 分。')}</div>
   <details><summary>量化摘要 · 规则生成</summary><p>${e(explain(x).join(''))}</p></details>
   <div><h3>准入核验</h3><div class="sc-checks">${checks.map(([name,a,b,pass])=>`<span>${name}</span><b>${a}</b><small>${b}</small><span class="${pass?'':'wm-warn'}">${pass?'通过':'未通过'}</span>`).join('')}</div></div>`
 }
 function open(id){
   const f=ui.F(id)||find(id),x=score(id)
   draw('入池评估',`<h3>${e(f.name)}　<small>${f.code}</small></h3>`+evidence(id)+(active(id)?changes(id):'')+
    `<div class="wm-foot">${button('入池标准','Rule')}${active(id)?primary('研究档案','wmFile',id):primary('填写入池理由','wmEdit',id,!x||x.errors.length>0)}</div>`)
   ai.mount(id,x)
 }
 function handle(a,v){
   if(a==='wmRule')return rules()
   if(a==='wmSaveRule')return save(v)
   if(a==='wmAssess')return open(+v)
   if(a==='wmPreset'){presets[v].forEach((w,i)=>$('#scW'+i).value=w);update()}
   if(a==='wmPicks'){query='';type='';status='';onlyNew=false;ui.picks()}
   if(a==='wmFill'){const [a,b]=explain(score(+v));if(!value('wmThesis'))$('#wmThesis').value=a;if(!value('wmRisk'))$('#wmRisk').value=b}
 }
 ui.root.addEventListener('input',({target:t})=>{
   if(t.id.startsWith('scW'))update()
   if(['scQ','scType','scState','scOnly'].includes(t.id)){
     query=value('scQ');type=value('scType');status=value('scState');onlyNew=$('#scOnly').checked
     $('#scRows').innerHTML=rows()
   }
 })
 return {picks,handle,score,changes,evidence,open,scoreLink,explain,ai}
}
