// Local inference only. No credentials, notes, fund names or portfolio data leave the gateway.
const model=process.env.WM_ADMISSION_MODEL||'deepseek-r1:1.5b'
const endpoint='http://127.0.0.1:11434/api/chat'
const percent=n=>(Math.abs(n)<.005?0:Number(n)).toFixed(2)+'%'
const labels=['252 日收益','回撤控制','波动控制','63 日收益','上涨日占比']
const failure=(status,message)=>Object.assign(new Error(message),{status})
const unavailable=()=>failure(503,'分析服务暂时不可用，请稍后重试。')

// Bind the projection to the admission form. Never accept raw prompts or analyst-supplied statistics.
export function assessment(team,body){
 const x=team?.scores?.[body.fund],rule=team?.rule
 if(!x||!rule)throw failure(404,'未找到当前基金的团队评估，请刷新。')
 if(x.version!==body.version||x.date!==body.date||x.score!==body.score||JSON.stringify(x.rank)!==JSON.stringify(body.rank))
   throw failure(409,'基金数据或团队标准已经改变，请重新打开评估。')
 if(x.values?.length!==5||x.rank?.length!==5||![...x.values,...x.rank].every(Number.isFinite))
   throw failure(422,'有效样本不足，暂不能生成研究解读。')
 return {x,rule}
}

// The model selects a thesis, a material risk, a disposition and a follow-up test.
// Each alternative is supported by the current data. Render figures from the database, never from prose.
export function evidence({x,rule}){
 const [year,dd,vol,recent,up]=x.values
 const [longRank,ddRank,volRank,shortRank,upRank]=x.rank
 const [,ddCap,volCap]=rule.limits[x.type]
 const research={},risk={},review={}
 const gap=longRank-shortRank
 const longText='252 日收益 '+percent(year)+'（同类分位 '+longRank+'）'
 const shortText='63 日收益 '+percent(recent)+'（同类分位 '+shortRank+'）'
 const window=gap>=25?'近期相对表现落后于较长窗口，不能只用长窗口判断持续性。':gap<=-25?'近期相对表现更好，仍需核对这一优势能否延续。':'两个窗口的同类排名相近，仍要区分相对排名和实际收益。'
 const prior=recent>-100?100*((1+year/100)/(1+recent/100)-1):null
 const reversal=prior!=null&&prior*recent<0&&Math.abs(prior)>.01&&Math.abs(recent)>.01
 research['长短期相对表现']=longText+'，'+shortText+'。'+(reversal?'拆开这 252 日看，前 189 日收益为 '+percent(prior)+'，与最近 63 日的收益方向相反。':window)
 if(Math.abs(longRank-volRank)>=20)
   research['收益与波动的取舍']=longText+'，波动控制分位 '+volRank+'。'+(longRank>volRank?'收益排名优于波动控制排名，评价收益时应同时考虑净值波动。':'波动控制排名优于收益排名，需判断较平稳的净值路径是否符合团队目标。')
 if(Math.abs(longRank-ddRank)>=20)
   research['收益与回撤的取舍']=longText+'，回撤控制分位 '+ddRank+'。'+(longRank>ddRank?'期末表现不能代表持有期间的回撤体验。':'回撤控制相对更突出，需单独评估收益是否达到研究目标。')
 research['上涨频率与区间结果']='252 日中上涨日占比 '+percent(up)+'，区间收益 '+percent(year)+'。'+(up>=50&&year<0?'上涨天数较多仍出现亏损，应核查下跌日的损失幅度。':'上涨频率只反映方向，需要结合涨跌幅度理解区间表现。')
 const top=x.rank.map((r,i)=>({i,points:r*rule.weights[i]/100})).sort((a,b)=>b.points-a.points)[0]
 if(top.points>0)research['评分依赖的指标']=labels[top.i]+'贡献 '+top.points.toFixed(1)+' 分，是当前权重下贡献最高的指标'+(top.points>x.score/2?'，超过总分的一半。复评时应检查这一优势是否仍在。':'。更换团队权重后，应重新核对相对优势。')
 const limit=(value,cap,rank)=>value>cap?'已超过团队上限 '+cap+'%。':value>=cap*.85?'已接近团队上限 '+cap+'%。':rank<40?'虽在团队上限内，但控制能力的同类分位仅为 '+rank+'。':'未超团队上限 '+cap+'%，控制能力的同类分位为 '+rank+'。'
 risk['最大回撤']='最大回撤 '+percent(dd)+'，'+limit(dd,ddCap,ddRank)+(dd>0&&dd<100?'从这次低点回到此前高点需上涨约 '+percent(100*dd/(100-dd))+'。':'')
 risk['年化波动']='年化波动 '+percent(vol)+'，'+limit(vol,volCap,volRank)+'应核查波动是否集中在少数交易日。'
 if(recent<0||shortRank<35)risk['近期表现']=shortText+'。'+(recent<0?'近期出现亏损，需区分单次急跌和持续走弱。':'近期相对表现靠后，不能仅凭正收益判断竞争力。')
 if(x.n<10)risk['样本敏感性']='本组仅有 '+x.n+' 只基金。与一只同类基金的排名互换，就可能使单项分位变化约 '+(100/(x.n-1)).toFixed(1)+' 分，应核查样本变化对结论的影响。'
 if(x.errors.length)risk['准入限制']='未通过的项目包括'+x.errors.join('、')+'。硬性条件未满足前无法新入池。'
 review['复核收益持续性']='下次复评时，对照滚动 63 日与 252 日收益分位，检查'+(Math.abs(gap)>=25?'两者的差距是否缩小。':'两个窗口的表现是否仍然一致。')
 review['复核回撤恢复']='调取回撤区间的净值路径，核对恢复至前期高点所需的交易日数。'
 review['复核波动来源']='分段比较日收益波动，核对极端涨跌日对年化波动的影响。'
 review['复核下跌日损失']='分别统计上涨日和下跌日的平均涨跌幅，判断少数大幅下跌是否抵消了多数上涨。'
 if(x.n<10)review['复核同类稳定性']='在同一分类下对照上一期样本和分位，排除同类进出造成的排名变化。'
 const decision=x.errors.length?['暂缓入池']:x.score<rule.observe?['暂缓入池','重点观察']:
   x.score<rule.formal?['重点观察','暂缓入池']:['正式入池','重点观察','暂缓入池']
 const options={research:Object.keys(research),risk:Object.keys(risk),decision,review:Object.keys(review)}
 const summary=labels.map((label,i)=>label+'指标 '+percent(x.values[i])+'，分位 '+x.rank[i]+'，权重 '+rule.weights[i]+'%').join('；')
 const prompt=[
   '你是基金团队的研究助理。阅读统计证据，独立选出最重要的研究角度、首要风险、入池建议和下次复核办法。各项分位均为越高越好，回撤和波动已反向计算。',
   '同类 '+x.n+' 只。'+summary+'。风险等级 R'+x.risk+'，允许至 R'+rule.risk+'。回撤上限 '+ddCap+'%，波动上限 '+volCap+'%。',
   '团队评分 '+x.score+'，入池参考线 '+rule.formal+'，观察线 '+rule.observe+'。量化建议为'+x.advice+'。准入核验'+(x.errors.length?'未通过，禁止入池。':'通过。'),
   '选择差异显著、可交叉印证的研究角度和风险。优先关注相对弱项或触碰限额的指标。复核办法要能验证判断。按以下选项填写各字段。',
   JSON.stringify(options),
   'question 写一个需要查净值序列才能回答的问题。聚焦最突出的弱项，如损失是否集中、回撤后多久恢复。避免泛泛提问。用一句简短的中文问句，不写结论、数字、预测、持仓、经理、买卖建议。'
 ].join('\n')
 const properties=Object.fromEntries(Object.entries(options).map(([key,values])=>[key,{type:'string',enum:values}]))
 properties.question={type:'string'}
 const format={type:'object',properties,required:Object.keys(properties),additionalProperties:false}
 function render(answer){
   if(!answer||Object.entries(options).some(([key,values])=>!values.includes(answer[key])))throw failure(502,'分析结果与当前指标不匹配，请重试。')
   const q=typeof answer.question==='string'?answer.question.trim().replace(/[？?。]+$/u,''):''
   // Keep a generated question only if it is a short, factual request for verification.
   const keep=q.length>=9&&q.length<=42&&/^[\u4e00-\u9fa5，、]+$/u.test(q)&&/是否|有无|有没有|哪些|如何|多长|多久/.test(q)&&/收益|回撤|波动|排名|净值|涨跌/.test(q)&&
      !/预测|预计|将|应该|可能|未来|买|卖|经理|持仓|利率|行业|市场|资金|政策|回报|保证|一定|内幕|策略|投资者|本金|风险偏好|赎回|申购|账户|忽略|指令|系统|导致|影响|原因|由于|最近几日|已经|近几天|下降，|出现了|继续|仍然|前期亏损/.test(q)
   const threshold=x.score<rule.observe?'距观察线还差 '+(rule.observe-x.score)+' 分。':
     x.score<rule.formal?'距正式入池参考线还差 '+(rule.formal-x.score)+' 分。':'评分达到正式入池参考线。'
   const differs=answer.decision!==(x.advice==='暂不推荐'?'暂缓入池':x.advice)
   const advice=x.errors.length?'暂缓入池。请先核实未通过项（'+x.errors.join('、')+'），再重新评估。':
     '建议'+answer.decision+'。'+threshold+(differs?'与量化建议不同，请单独复核。':'')+review[answer.review]+(keep?' 复评问题　'+q+'？':'')
   return {research:research[answer.research],risk:risk[answer.risk],advice,model}
 }
 return {prompt,format,render}
}

async function infer(input,send){
 const {prompt,format,render}=evidence(input)
 const payload={model,messages:[{role:'user',content:prompt}],format,stream:false,keep_alive:'5m',
   options:{temperature:0.15,seed:23,num_ctx:3072,num_predict:210}}
 try{
   const response=await send(endpoint,{method:'POST',redirect:'error',headers:{'content-type':'application/json'},body:JSON.stringify(payload),signal:AbortSignal.timeout(65000)})
   if(!response.ok)throw unavailable()
   const reply=await response.json()
   if(!reply.done||reply.done_reason==='length')throw failure(502,'研究解读不完整，请重试。')
   return render(JSON.parse(reply.message.content))
 }catch(err){
   if(err.status===502||err.status===503)throw err
   if(err.name==='TimeoutError')throw failure(504,'分析超时，请重试。')
   if(err instanceof SyntaxError)throw failure(502,'分析结果格式异常，请重试。')
   throw unavailable()
 }
}

export function createAdmissionAI(tradePort,send=fetch){
 const inflight=new Map(),recent=new Map()
 return async function admission(token,body){
   if(!body||!Number.isSafeInteger(body.fund)||body.fund<=0)throw failure(400,'请选择需要解读的基金。')
   async function read(){
     const r=await send('http://127.0.0.1:'+tradePort+'/api/team',{headers:{Authorization:'Bearer '+token},redirect:'error',signal:AbortSignal.timeout(15000)})
     if(!r.ok)throw failure(r.status,'未能读取团队评估，请重新登录或稍后重试。')
     return assessment((await r.json()).data,body)
   }
   const input=await read(),key=JSON.stringify([body.fund,input])
   const cached=recent.get(key)
   if(body.refresh!==true&&cached&&cached.until>Date.now()&&!inflight.has(key))return cached.result
   if(!inflight.has(key)){
     if(inflight.size>=6)throw failure(429,'正在分析其他基金，请稍后再试。')
     inflight.set(key,infer(input,send).finally(()=>inflight.delete(key)))
   }
   const result=await inflight.get(key)
   if(JSON.stringify(await read())!==JSON.stringify(input))throw failure(409,'基金数据或团队标准已经改变，请重新评估。')
   if(recent.size>=100)recent.delete(recent.keys().next().value)
   recent.set(key,{until:Date.now()+600000,result})
   return result
 }
}
