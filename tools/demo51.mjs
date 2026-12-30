// Called only on the isolated demo gateway. Replay skips existing research and archived work.
import {api,assert} from '../tests/v4-api.mjs'
const r=(...args)=>api('research',...args), team=()=>r('/api/team')
const s=await team(), market=await r('/fund-api/market'), activity='/api/research-activity'
const find=code=>market.funds.find(f=>f.code===code)
const due=days=>new Date(Date.parse(s.today)+days*86400000).toISOString().slice(0,10)
const sample=[
 ['000147','利率与信用','高等级债券作为稳健组合的核心对照。','利率上行和信用利差扩大'],
 ['000191','信用债','与纯债配置比较，考察信用债的波动与回撤。','信用风险和久期变化'],
 ['000083','消费主题','研究消费板块弹性对主动权益配置的贡献。','行业集中度及需求变化'],
 ['000127','主动成长','作为成长组合的主动管理样本，与宽基指数对照。','基金经理风格漂移'],
 ['001051','大盘蓝筹','以大盘蓝筹组合作为权益对照。','大盘风格集中及指数跟踪偏差'],
 ['000311','指数增强','对比被动沪深300与指数增强的收益稳定性。','增强收益回落及跟踪误差'],
 ['000248','消费指数','与主动消费基金对照，观察行业集中影响。','行业回撤及权重股集中'],
 ['000051','宽基备选','作为沪深300被动配置的替代样本。','相同敞口重复配置'],
 ['000961','宽基备选','横向比较不同管理人的指数跟踪表现。','同质化及费用变化']
]
if(s.rule.version!==1){console.log('已有自定义规则，保留用户环境');process.exit(0)}
for(const [i,[code,role,thesis,risk]] of sample.entries()){
 const fund=find(code)?.id
 if(!fund||s.pool.some(p=>p.fund===fund)||s.scores[fund]?.errors.length)continue
 await r('/api/team/pool',{fund,rev:0,cycle:90,state:i<5?'正式入池':'重点观察',thesis,risk,due:due(30+i*6)})
}
const byCode=code=>find(code).id
async function publish(key,name,codes,weights,revision=0,origin){
 const ids=codes.map(byCode)
 let p=(await r('/api/me/simulations')).find(x=>x.key===key)
 if(!p||p.revision===revision){
   const reasons=Object.fromEntries(codes.map((code,i)=>{
     const row=sample.find(x=>x[0]===code)
     return [ids[i],{role:row?.[1]||'配置对照',why:row?.[2]||s.pool.find(x=>x.code===code)?.thesis||'作为配置对照，复核波动与回撤。'}]
   }))
   p=await r('/api/me/simulations/'+key,{revision,name,ids,weights,reasons,origin},'PUT')
 }
 if(p.revision!==revision+1)return
 return (await r('/quant-api/publish',{ackWarnings:true,key,revision:p.revision,requestId:key+'v'+p.revision})).digest
}
async function send(source,reject=false){
 if(!source)return
 const tracking=async()=> (await r(activity+'/tracking?source='+source))[0]
 let item=await tracking()
 if(item.status==='WAIT_ALLOCATION'){
   const form={source,factor:'BALANCED',direction:'HIGH',date:''}
   const preview=(await r('/quant-api/handoff/preview',form)).digest
   await r('/quant-api/handoff/submit',{...form,preview})
   item=await tracking()
 }
 if(!reject||item.status==='REJECTED')return
 for(const [stage,step] of [['WAIT_ACCEPT','draft'],['STRATEGY_CREATED','backtest'],['BACKTESTED','product']]){
   if(item.status===stage){
     await api('trader','/api/operation/handoff/'+item.signal+'/'+step,{name:'富伴 · 成长精选'})
     item=await tracking()
   }
 }
 const rows=await api('admin','/api/product-approvals?productId='+item.product.id)
 const pending=rows.find(x=>x.status==='PENDING')
 if(pending)await api('admin','/api/product-approvals/decision',{approvalId:pending.approvalId,decision:'REJECTED',opinion:'消费主题与主动权益配置重叠，请降低消费合计权重并增加宽基对照。'})
 assert.equal((await tracking()).status,'REJECTED')
}
const stable=['000147','000191','000015','000032','001051']
const growth=['000083','000127','000248','001051','000015']
await send(await publish('v51stable','富伴 · 稳健配置',stable,[25,25,20,20,10]))
await send(await publish('v51growfund','富伴 · 成长精选',growth,[25,20,20,15,20]),true)
await publish('v51growfund','富伴 · 成长精选',growth,[15,20,10,25,30],1)
for(const [code,note,verdict] of [
 ['000051','宽基备选份额复核','与现有沪深300敞口重复，结束观察并移出。'],
 ['000961','重复配置核查','保留既有宽基标的，归档备选研究。'],
 ['000147','固定收益核心复核','对照纯债样本后，维持稳健配置的权重。'],
 ['110020','大盘权益配置复核','适当降低已上架方案的大盘权益权重，将差额转入纯债。']
]){
 const fund=byCode(code),detail='模拟复评 · '+note
 let snap=await team(),p=snap.pool.find(x=>x.fund===fund)
 if(!p||p.state==='已移出')continue
 if(['000051','000961'].includes(code)&&s.pool.some(row=>row.fund===fund)&&!snap.events.some(x=>x.detail===detail))continue
 if(['000051','000961'].includes(code)&&snap.links.some(x=>x.fund===fund))continue
 let event=snap.events.find(x=>x.fund===fund&&x.detail===detail)
 if(!event){
   await r('/api/team/event',{fund,kind:'主动复评',day:snap.today,detail})
   snap=await team();event=snap.events.find(x=>x.fund===fund&&x.detail===detail)
 }
 if(!event.closed){
   const decisions=snap.links.filter(x=>x.fund===fund).map(({ref,stage,accounts})=>{
     const adjust=stage==='LISTED'&&code==='110020'&&accounts>0
     return {ref,stage,accounts,choice:adjust?'调整权重':'维持配置',reason:adjust?verdict:'保留该组合的原始配置目标。'}
   })
   await r('/api/team/review',{fund,rev:p.rev,event:event.id,state:p.state,next:due(90),decisions,conclusion:verdict})
   snap=await team();event=snap.events.find(x=>x.id===event.id)
 }
 if(['000051','000961'].includes(code))await r('/api/team/pool',{...snap.pool.find(x=>x.fund===fund),state:'已移出'})
 const d=event.result.decisions.find(x=>x.choice==='调整权重')
 if(d){
   const codes=d.basket.map(t=>market.funds.find(f=>f.id===t.id).code)
   const weights=d.basket.map((t,i)=>+(t.weight+(codes[i]==='110020'?-2:codes[i]==='000015'?2:0)).toFixed(4))
   await publish('v51adjust','富伴 · 均衡优选 01 · 投后调整',codes,weights,0,{event:event.id,ref:d.link.ref})
 }
}
const history=await r(activity)
for(const code of ['000147','000083','000127','001051'])await r('/api/me/watchlist/FUND/'+byCode(code),null,'PUT')
for(const [i,codes] of [stable,growth].entries()){
 const ids=codes.slice(0,3).map(byCode),name=i?'成长主题对照':'稳健债基对照'
 if(!history.comparisons.some(x=>x.name===name))await r(activity+'/history/comparison',{ids,period:252,name,snapshot:ids.map(id=>{
   const x=s.scores[id], [ret,dd,vol]=x.values
   return {id,ret,dd,vol,score:x.score}
 })})
 const q=i?'混合':'债券'
 if(!history.filters.some(x=>x.name===name))await r(activity+'/history/filter',{filter:{q},period:252,name,count:market.funds.filter(f=>(f.code+f.name+f.full+f.co+f.managers.join('、')).includes(q)).length})
 if(!history.draft&&!history.reports.some(x=>x.title===name)){
  const draft={ids,title:name,memo:i?'控制消费重叠持仓，提升宽基对照权重。':'保留高等级信用债与纯债对照，跟踪利率变化。',period:252}
  const revision=await r(activity+'/briefs/draft',draft)
  const snapshot=[name,'截至 '+market.asOf+' · 252 个共同观测日',...codes.slice(0,3).map(c=>find(c).name+'　收益 / 回撤 / 年化波动　'+s.scores[byCode(c)].values.slice(0,3).map(x=>x.toFixed(2)+'%').join(' / ')),draft.memo].join('\n')
  await r(activity+'/briefs/submit',{...draft,revision,asof:market.asOf,snapshot})
 }
}
console.log('V5.1 研究案例生成完成')
