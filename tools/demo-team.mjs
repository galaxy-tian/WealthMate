// Called once by --demo. Plain Start.cmd never writes these classroom cases.
import {api,assert} from '../tests/v4-api.mjs'
const research=(...args)=>api('research',...args)
const team=()=>research('/api/team')
const s=await team()
const {funds}=await research('/fund-api/market')
const date=n=>new Date(Date.parse(s.today)+n*86400000).toISOString().slice(0,10)
const cases=[
 ['000001','主动权益对照','对照主动管理与指数配置的表现，观察管理团队变化对持仓风格的影响。','经理变更、持仓集中及回撤扩大',30],
 ['000008','中盘敞口','以中证 500 指数为观察基准，分析中盘股票对组合波动的贡献。','跟踪误差与中盘风格波动',60],
 ['000015','固定收益','保留纯债样本，检验与权益资产的波动差异。','利率变化与信用风险',90],
 ['000032','信用债对照','与纯债样本比较信用风险对组合回撤的影响。','信用利差扩大、集中度上升',90],
 ['110020','宽基对照','以沪深 300 为大盘对照，复核组合的权益配置。','指数波动与跟踪偏差',60]
]
const items=cases.map(([code,role,thesis,risk,cycle])=>({fund:funds.find(f=>f.code===code).id,role,thesis,risk,cycle}))
for(const {fund,thesis,risk,cycle} of items){
 if(!s.pool.some(f=>f.fund===fund))await research('/api/team/pool',{fund,thesis,risk,cycle,rev:0,
   state:fund===items[1].fund?'重点观察':'正式入池',due:date(fund===items[2].fund?0:cycle),
   dd:fund===items[1].fund?10:null})
}
const p=(await research('/api/me/simulations')).find(x=>x.key==='balanced')
if(p&&p.revision===1)await research('/api/me/simulations/balanced',{...p,reasons:Object.fromEntries(items.map(f=>[f.fund,{role:f.role,why:f.thesis}]))},'PUT')
await research('/api/team/event',{fund:items[0].fund,kind:'基金经理变更',day:s.today,
 detail:'课堂模拟情景 · 假设原基金经理离任、共同管理人继续在任。请分别评估等权研究对照和已上架组合，记录是否需要调整配置。'})
const current=await team()
assert.ok(current.events.some(t=>t.kind==='基金经理变更'))
assert.ok(current.links.some(p=>p.stage==='LISTED'&&p.fund===items[0].fund&&p.accounts>0))
console.log('团队基金池与模拟复评案例已就绪')
