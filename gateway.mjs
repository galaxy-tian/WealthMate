// Single-origin gateway for the local practicum. All browser requests use a single account session.
import http from 'node:http'
import {createPortfolioDiagnosis} from './tools/portfolio-diagnosis.mjs'
import {createAdmissionAI} from './tools/admission-ai.mjs'
import {readFile,stat} from 'node:fs/promises'
import {resolve,extname,sep} from 'node:path'
import {fileURLToPath} from 'node:url'
const root=fileURLToPath(new URL('./web/',import.meta.url))
const port=Number(process.env.PORT||5197)
const factorPort=Number(process.env.FACTOR_PORT||8105)
const tradePort=Number(process.env.TRADE_PORT||18103)
const fundPort=Number(process.env.FUND_PORT||8106)
const admissionAI=createAdmissionAI(tradePort)
const internalKey=process.env.WM_INTERNAL_KEY
if(!internalKey)throw Error('请从 Start.cmd 启动联合服务')
const portfolioDiagnosis=createPortfolioDiagnosis(fundPort,internalKey)
function done(res,status,body){res.writeHead(status,{'Content-Type':'application/json; charset=utf-8','Cache-Control':'no-store'});res.end(JSON.stringify(body))}
async function data(req){let b='';req.setEncoding('utf8');for await(const part of req){b+=part;if(b.length>100000)throw Error('提交内容过大')}return JSON.parse(b)}
async function identity(token,res,requireResearch=true) {
 if(!token){done(res,401,{success:false,code:401,message:'请登录'});return}
 const r=await fetch('http://127.0.0.1:'+tradePort+'/api/me',{
  headers:{Authorization:'Bearer '+token},signal:AbortSignal.timeout(20000)
 })
 const j=await r.json()
 if(!r.ok||!j.success){const status=j.code===403?403:401;done(res,status,{...j,code:status});return}
 if(requireResearch&&!j.data.roles.includes('RESEARCHER')){done(res,403,{success:false,code:403,message:'当前账号无权访问该页面。'});return}
 return j.data
}
const mime={'.js':'text/javascript','.mjs':'text/javascript','.html':'text/html','.svg':'image/svg+xml','.css':'text/css','.woff2':'font/woff2','.png':'image/png','.ico':'image/x-icon','.json':'application/json'}
function proxy(req,res,port,path,actor,packet){
 const headers={...req.headers,host:'127.0.0.1:'+port}
 delete headers.cookie
 delete headers['x-user-id']
 delete headers['x-wealthmate-internal']
 delete headers['x-wealthmate-actor']
 if(actor){
  delete headers.authorization
  headers['x-wealthmate-internal']=internalKey
  headers['x-wealthmate-actor']=String(actor.userId)
 }
 if(packet){headers['content-type']='application/json';headers['content-length']=Buffer.byteLength(packet);delete headers['transfer-encoding']}
 const r=http.request({host:'127.0.0.1',port,path,headers,method:req.method},up=>{
   delete up.headers['set-cookie'];res.writeHead(up.statusCode,up.headers);up.pipe(res)
 })
 r.on('error',()=>{if(!res.headersSent)done(res,503,{success:false,message:'业务服务尚未就绪，请稍后重试'})})
 if(packet)r.end(packet);else req.pipe(r)
}
const app=http.createServer(async(req,res)=>{
 try{
  const url=new URL(req.url,'http://localhost'),p=decodeURIComponent(url.pathname)
  const token=(req.headers.authorization||'').replace(/^Bearer /,'')
  res.setHeader('X-Content-Type-Options','nosniff')
  if(req.headers.origin&&new URL(req.headers.origin).host!==req.headers.host)return done(res,403,{message:'仅接受本站请求'})
  if(p==='/api/auth/login'&&req.method==='POST'){
   const r=await fetch('http://127.0.0.1:'+tradePort+'/api/auth/login',{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify(await data(req))})
   const result=await r.json()
   if(result.success&&result.data.roles.includes('RESEARCHER')){
    const {userId,username,displayName}=result.data
    result.data.factorSession={account:{id:String(userId),username,displayName:displayName||username,userType:'RESEARCHER',enabled:true,tenantId:'local'}}
   }
   return done(res,r.status,result)
  }
  if(p==='/api/team/portfolio-diagnosis'){
   if(req.method!=='POST')return done(res,405,{success:false,message:'仅支持提交诊断请求'})
   const account=await identity(token,res)
   if(!account)return
   let body
   try{body=await data(req)}catch{return done(res,400,{success:false,message:'请核对组合与观察期。'})}
   try{
    const result=await portfolioDiagnosis(account,body)
    return done(res,200,{success:true,data:result})
   }catch(err){
    const status=err.status||503
    return done(res,status,{success:false,code:status,message:err.status?err.message:'暂时无法生成诊断，请稍后重试。'})
   }
  }
  if(p==='/api/team/admission-ai'){
   if(req.method!=='POST')return done(res,405,{success:false,message:'仅支持提交评估请求'})
   if(!await identity(token,res))return
   let body
   try{body=await data(req)}catch{return done(res,400,{success:false,message:'请重新选择基金。'})}
   try{
    const result=await admissionAI(token,body)
    return done(res,200,{success:true,data:result})
   }catch(err){
    const status=err.status||503
    return done(res,status,{success:false,code:status,message:err.status?err.message:'当前无法读取评估数据，请稍后重试。'})
   }
  }
  if(p==='/fund-api/market'&&req.method==='GET'){
   const account=await identity(token,res)
   if(account)return proxy(req,res,fundPort,'/api/wealthmate/market',account)
   return
  }
  if(p.startsWith('/quant-api/')){
   const account=await identity(token,res)
   if(!account)return
   if(p.startsWith('/quant-api/auth/'))return done(res,403,{success:false,code:403,message:'请使用统一登录入口'})
   if(p==='/quant-api/publish'&&req.method==='POST'){
    const basket=await data(req)
    // Official submissions always refer to a saved revision. File import has its own endpoint.
    if(!basket?.key)return done(res,400,{success:false,code:400,message:'请先保存组合，再按版本提交因子分析'})
    return proxy(req,res,tradePort,'/api/me/simulations/publish',null,JSON.stringify(basket))
   }
   return proxy(req,res,factorPort,'/api/'+req.url.slice(11),account)
  }
  if(p.startsWith('/api/')){
   // The session service checks its own endpoints. Validate other routes before proxying,
   // including the data APIs inherited from the stand-alone projects.
   const direct = (req.method==='POST'&&['/api/auth/register','/api/auth/logout'].includes(p)) ||
     (req.method==='GET'&&['/api/me','/api/auth/user-info'].includes(p))
   if(!direct&&!await identity(token,res,false))return
   return proxy(req,res,tradePort,req.url)
  }
  if(p.startsWith('/fund-api/'))return done(res,404,{success:false,code:404,message:'未知基金接口'})
  let file=resolve(root,'.'+p)
  if(!file.startsWith(root)&&file+sep!==root) return done(res,403,{})
  if(!(await stat(file).catch(()=>null))?.isFile()){
   if(extname(p))return done(res,404,{})
   file=resolve(root,p.startsWith('/quant/')?'quant/index.html':'index.html')
  }
  res.writeHead(200,{'Content-Type':(mime[extname(file)]||'application/octet-stream')+'; charset=utf-8','Cache-Control':'no-cache'})
  res.end(await readFile(file))
 }catch(err){if(!res.headersSent)done(res,500,{success:false,message:'服务尚未启动或请求格式有误，请检查运行日志'})}
})
app.listen(port,'127.0.0.1',()=>console.log('富伴WealthMate   http://127.0.0.1:'+port))
