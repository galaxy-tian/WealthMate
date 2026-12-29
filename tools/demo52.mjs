// Only run against the demo gateway. Never publish or modify an existing portfolio.
import {api} from '../tests/v4-api.mjs'
const call=(...args)=>api('research',...args)
const saved=await call('/api/me/simulations')
const {funds}=await call('/fund-api/market')
for(const [key,name,codes,weights] of [
 ['deskIncome','富伴 · 债券增强',['000147','000191','000051','000311'],[40,35,15,10]],
 ['deskIndex','富伴 · 核心宽基',['000051','000961','000311','001051'],null],
 ['deskConsumer','富伴 · 消费主题研究',['000083','000248','000127','000051'],[25,20,20,35]]
]){
 if(saved.some(p=>p.key===key||p.name===name))continue
 const ids=codes.map(c=>funds.find(f=>f.code===c)?.id)
 if(ids.every(Boolean))await call('/api/me/simulations/'+key,{revision:0,name,ids,weights},'PUT')
}
