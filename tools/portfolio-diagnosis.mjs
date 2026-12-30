// The model chooses the focus and the review method. All text and numbers shown to the
// researcher come from the server's own market snapshot, never from generated prose.
import {portfolioRisk} from '../web/portfolio-risk.mjs'

const model=process.env.WM_ADMISSION_MODEL||'deepseek-r1:1.5b'
const endpoint='http://127.0.0.1:11434/api/chat'
const failure=(status,message)=>Object.assign(new Error(message),{status})
const changed=()=>failure(409,'基金行情已变化，请刷新组合后重新诊断。')
const invalid=()=>failure(502,'诊断结果与当前组合不符，请重试。')
const num=n=>(Math.abs(n)<.005?0:n).toFixed(2)
const pct=n=>num(n)+'%'
const day=s=>typeof s==='string'&&/^\d{4}-\d{2}-\d{2}$/.test(s)&&Number.isFinite(Date.parse(s))&&new Date(s).toISOString().slice(0,10)===s

function validate(account,body){
 if(!Array.isArray(account?.roles)||!account.roles.includes('RESEARCHER'))throw failure(403,'仅研究员可诊断研究组合。')
 const {ids,weights,period,date}=body||{}
 if(!Array.isArray(ids)||ids.length<2||ids.length>68||!ids.every(x=>Number.isSafeInteger(x)&&x>0)||new Set(ids).size!==ids.length)
   throw failure(400,'请选择 2 至 68 只不同的基金。')
 if(!Array.isArray(weights)||weights.length!==ids.length||!weights.every(x=>Number.isFinite(x)&&x>0&&x<=100)
   ||Math.abs(weights.reduce((a,b)=>a+b,0)-100)>1e-8)throw failure(400,'每只基金权重必须为正，合计须为 100%。')
 if(![63,126,252].includes(period)||!day(date))throw failure(400,'请核对观测日，区间仅支持 63、126 或 252 个净值日。')
 return {ids:[...ids],weights:[...weights],period,date}
}

function snapshot(market,{ids,weights,period,date}){
 const dates=market?.dates
 if(!Array.isArray(market?.funds)||!Array.isArray(dates)||dates.length<period)
   throw failure(422,'共同净值日不足，暂时无法诊断该区间。')
 if(date!==dates.at(-1)||date!==market.asOf)throw changed()
 if(dates.some((d,i)=>!day(d)||(i>0&&d<=dates[i-1])))throw failure(502,'净值日期异常，请核对行情。')
 const records=new Map(market.funds.map(f=>[f.id,f]))
 const funds=ids.map((id,i)=>{
   const f=records.get(id)
   if(!f)throw changed()
   const {name,code,type,co,r}=f
   if(!Array.isArray(r)||r.length!==dates.length||!r.slice(-period).every(x=>Number.isFinite(x)&&x>=-100))
     throw failure(422,'成分基金的日收益数据不完整，请先核对基金行情。')
   return {id,name,code,type,co,r,weight:weights[i]}
 })
 return {funds,dates:dates.slice(-period)}
}

function evidence({funds},period,date){
 const {vol,dd,ret,rows,highest}=portfolioRisk(funds,period)
 if(![vol,dd,ret].every(Number.isFinite))throw failure(422,'区间指标无法计算，请核对样本。')
 const options=new Map()
 // Keep model-visible facts anonymous, including fund codes and company names.
 const add=(key,data,risk,split,compare)=>options.set(key,{data,risk,split,compare})
 const label=f=>/^\d{6}$/.test(f.code)?'基金 '+f.code:'第 '+(rows.indexOf(f)+1)+' 只基金'
 const principal=rows.filter(f=>Number.isFinite(f.contribution)).sort((a,b)=>b.contribution-a.contribution)[0]
 const offset=rows.filter(f=>Number.isFinite(f.contribution)&&f.contribution<=-1).sort((a,b)=>a.contribution-b.contribution)[0]
 // Prioritisation for this report only, not an admission or trading limit.
 const material=principal&&(principal.contribution>=80||principal.contribution-principal.weight>=30)
 if(principal&&(material||principal.contribution-principal.weight>=1)){
   const gap=principal.contribution-principal.weight
   const gapText=Math.abs(gap)<.005?'。':(gap>0?'，高于':'，低于')+'配置权重 '+num(Math.abs(gap))+' 个百分点。'
   add('风险贡献偏高',[pct(principal.weight),pct(principal.contribution)],
    (principal.contribution>=80?'组合波动风险高度集中。':'')+label(principal)+' 的权重为 '+pct(principal.weight)+'，波动风险贡献占比为 '+pct(principal.contribution)+gapText+(principal.contribution>100.005?'其他成分合计抵消了部分波动。':''),
    '分前后两段重算该基金的风险贡献，检查差距是否集中在某一段。',
    '对照该基金自身的年化波动率及其与其他成分的相关性，核实风险贡献偏高的来源。')
 }
 if(offset)add('负风险贡献',[pct(offset.weight),pct(offset.contribution)],
   label(offset)+' 的权重为 '+pct(offset.weight)+'，风险贡献占比为 '+pct(offset.contribution)+'，在这段样本中抵消了部分组合波动。负贡献不代表亏损。',
   '分前后两段复算该基金的风险贡献，检查抵消作用是否持续。',
   '单独查看组合下跌日，比较这只基金与其余成分的收益方向。')
 if(highest&&Number.isFinite(highest.value)){
   const {i,j,value}=highest,a=rows[i],b=rows[j]
   const together=a.weight+b.weight
   if(value>=.6||options.size===0)add('成分联动',[value.toFixed(3),pct(together)],
     label(a)+' 与'+label(b)+' 的日收益相关系数为 '+value.toFixed(3)+'，在有效基金对中最高，合计权重 '+pct(together)+'。'+
       (value>=.8?'两者走势较为同步，仅看基金数量可能高估分散效果。':value<0?'两者在样本内呈负相关，仍需检查下跌时的表现。':'全期相关系数不能说明两者在下跌时是否同步。'),
     '将区间分成前后两段，分别计算这两只基金的日收益相关系数，检查联动是否稳定。',
     '筛出组合下跌日，统计两只基金同时下跌的天数和跌幅，核实下行风险是否集中。')
 }
 const largest=rows.reduce((a,b)=>a.weight>=b.weight?a:b)
 if(largest.weight>30&&largest.weight>100/rows.length+.01)
   add('单只权重',[pct(largest.weight),pct(100/rows.length)],
    label(largest)+' 的配置权重为 '+pct(largest.weight)+'，高于等权配置的 '+pct(100/rows.length)+'。其日收益对组合的影响随权重放大。',
    '对照前后两段的成分收益贡献，检查组合表现对这只基金的依赖程度。',
    '在相同的观测区间试算等权组合，对比两种配置的最大回撤和年化波动率。')
 const groups=new Map()
 for(const f of rows)if(f.co?.trim()){
   const group=groups.get(f.co)||{count:0,weight:0}
   group.count++;group.weight+=f.weight;groups.set(f.co,group)
 }
 const same=[...groups.values()].filter(g=>g.count>1).sort((a,b)=>b.weight-a.weight)[0]
 if(same&&same.weight>45)add('公司集中',[same.count,pct(same.weight)],
   '同一家基金公司管理的 '+same.count+' 只成分合计占 '+pct(same.weight)+'。管理机构相同，仍需另行核实底层持仓是否重叠。',
   '分两段对比这组基金在组合下跌日的表现，检查它们是否同时回落。',
   '核对这组基金最近一期披露的重仓证券与行业分布，检查是否重复配置。')
 if(dd>=.01&&dd<99.99)add('回撤恢复',[pct(dd),pct(100*dd/(100-dd))],
   '按最大回撤 '+pct(dd)+' 计算，从该次低点恢复至此前高点需要上涨约 '+pct(100*dd/(100-dd))+'。这是恢复幅度，不是收益预测。',
   '定位这次回撤的高点和低点，检查区间结束前是否恢复，并记录已经历的净值日数。',
   '对比这次回撤期间各成分的收益贡献，核实损失主要集中在哪些基金。')
 if(!options.size)add('波动样本',[pct(vol)],
   '该窗口内组合年化波动率为 '+pct(vol)+'。短期低波动不能证明各成分相互独立。',
   '分前后两段检查成分基金净值是否连续更新，核实零涨跌日的占比。',
   '将各成分的日收益与原始净值序列对照，核对缺失值及连续不变的记录。')
 const facts=Object.fromEntries([...options].map(([k,v])=>[k,v.data]))
 const method=['分段检查','对照检查']
 const format={type:'object',additionalProperties:false,required:['focus','method'],properties:{
   focus:{type:'string',enum:[...options.keys()]},method:{type:'string',enum:method}
 }}
 const prompt=[
   '你是基金组合研究员。只依据下列统计事实，选择最值得优先分析的一项风险和对应复核方法，按约定输出 JSON。',
   rows.length+'只基金，'+period+'个观测日，区间收益、年化波动率、最大回撤分别为'+[ret,vol,dd].map(pct).join('、')+'。',
   '风险贡献两项依次为权重、波动贡献占比。成分联动为最高日收益相关系数、两者合计权重。单只权重为实际、等权。公司集中为同公司只数与合计权重。回撤恢复为回撤、恢复所需涨幅。',
   JSON.stringify(facts),
   '优先识别显著超过配置权重的风险贡献，或权重高且联动强的成分。分段检查用于核对持续性，对照检查用于辨别来源。'
 ].join('\n')
 function render(answer){
   if(!answer||Object.keys(answer).length!==2||!options.has(answer.focus)||!method.includes(answer.method))throw invalid()
   const chosen=options.get(answer.focus)
   const main=material?options.get('风险贡献偏高'):chosen
   const risk=main.risk+(main!==chosen?' '+chosen.risk:'')
   return {summary:'截至 '+date+'，按设定权重每日再平衡，'+rows.length+' 只基金近 '+period+' 个净值日的组合收益为 '+pct(ret)+'，年化波动率 '+pct(vol)+'，最大回撤 '+pct(dd)+'。',
     risk,review:answer.method===method[0]?main.split:main.compare,model}
 }
 return {prompt,format,render}
}

async function infer({prompt,format},send){
 const payload={model,messages:[{role:'user',content:prompt}],format,stream:false,keep_alive:'5m',
   options:{temperature:.1,seed:23,num_ctx:3072,num_predict:160}}
 try{
   const res=await send(endpoint,{method:'POST',redirect:'error',headers:{'content-type':'application/json'},
     body:JSON.stringify(payload),signal:AbortSignal.timeout(65000)})
   if(!res.ok)throw failure(503,'本机诊断服务暂时不可用，请稍后重试。')
   const reply=await res.json()
   if(!reply?.done||reply.done_reason==='length'||typeof reply.message?.content!=='string')throw invalid()
   return JSON.parse(reply.message.content)
 }catch(e){
   if(e.status===502||e.status===503)throw e
   if(e.name==='TimeoutError')throw failure(504,'本机诊断超时，请重试。')
   if(e instanceof SyntaxError)throw invalid()
   throw failure(503,'本机诊断服务暂时不可用，请稍后重试。')
 }
}

export function createPortfolioDiagnosis(fundPort,internalKey,send=fetch){
 const pending=new Map()
 async function read(input){
   let market
   try{
     const res=await send('http://127.0.0.1:'+fundPort+'/api/wealthmate/market',{
       method:'GET',redirect:'error',headers:{'X-WealthMate-Internal':internalKey},signal:AbortSignal.timeout(15000)})
     if(!res.ok)throw Error()
     const j=await res.json()
     if(!j?.success)throw Error()
     market=j.data
   }catch(e){
     if(e.name==='TimeoutError')throw failure(504,'读取基金行情超时，请重试。')
     throw failure(503,'无法读取本机基金行情，请稍后重试。')
   }
   return snapshot(market,input)
 }
 return async function diagnose(account,body){
   const input=validate(account,body)
   const data=await read(input)
   const job=evidence(data,input.period,input.date)
   // Deduplicate only the anonymous inference. Render each response against its own snapshot.
   const key=job.prompt
   if(!pending.has(key)){
     if(pending.size>=4)throw failure(429,'正在诊断其他组合，请稍后重试。')
     pending.set(key,infer(job,send).finally(()=>pending.delete(key)))
   }
   const result=job.render(await pending.get(key))
   if(JSON.stringify(data)!==JSON.stringify(await read(input)))throw changed()
   return result
 }
}
