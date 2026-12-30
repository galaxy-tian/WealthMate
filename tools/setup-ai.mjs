// Optional local setup. Start.cmd does not import this script or download models.
import { spawn } from 'node:child_process'
import { existsSync } from 'node:fs'
import { delimiter, isAbsolute, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { setTimeout as wait } from 'node:timers/promises'

const address='127.0.0.1:11434'
const install='请从 https://ollama.com/download/windows 安装并打开 Ollama，然后重新运行 SetupAI.cmd。'

async function startLocal(){
  const dirs=[]
  if(process.env.LOCALAPPDATA)dirs.push(join(process.env.LOCALAPPDATA,'Programs','Ollama'))
  if(process.env.ProgramFiles)dirs.push(join(process.env.ProgramFiles,'Ollama'))
  dirs.push(...(process.env.PATH||'').split(delimiter).filter(isAbsolute))
  const exe=dirs.map(dir=>join(dir,process.platform==='win32'?'ollama.exe':'ollama')).find(existsSync)
  if(!exe)throw Error(install)
  console.log('正在启动本机 Ollama 服务…')
  const child=spawn(exe,['serve'],{stdio:'ignore',windowsHide:true,detached:true,
    env:{...process.env,OLLAMA_HOST:address,OLLAMA_NO_CLOUD:'1'}})
  await new Promise((ok,fail)=>{
    child.once('error',()=>fail(Error('未能启动 Ollama，请手动打开后重试。')))
    child.once('spawn',ok)
  })
  child.unref()
}

async function download(request,model){
  console.log('本机缺少模型，正在联网下载。请稍候…')
  const response=await request('pull',{model,stream:true},3600000)
  if(!response.ok)throw Error('下载模型失败，请核对模型名、网络和可用磁盘空间。')
  const decoder=new TextDecoder()
  let pending='',status='',last=-1
  function progress(line){
    if(!line.trim())return
    const part=JSON.parse(line)
    if(part.error)throw Error('模型下载失败，请核对模型名、网络和可用磁盘空间后重试。')
    status=part.status
    if(part.total>0 && part.completed>0){
      const percent=Math.floor(10*part.completed/part.total)*10
      if(last!==percent)console.log('当前文件已下载 '+percent+'%')
      last=percent
    }
  }
  for await(const chunk of response.body){
    const lines=(pending+decoder.decode(chunk,{stream:true})).split('\n')
    pending=lines.pop()
    for(const line of lines)progress(line)
  }
  progress(pending+decoder.decode())
  if(status!=='success')throw Error('下载未完成，请检查网络后重新运行 SetupAI.cmd。')
}

export async function setup({check=false,model=process.env.WM_ADMISSION_MODEL||'deepseek-r1:1.5b',send=fetch,start=startLocal}={}){
  if(!/^(?:[\w-]+\/)?[\w][\w.-]*(?::[\w][\w.-]*)?$/.test(model)||/(?:^|[-:/])cloud(?:$|[.-])/i.test(model)){
    throw Error('请将 WM_ADMISSION_MODEL 设为本地模型名，例如 deepseek-r1:1.5b。')
  }
  console.log('基金研究与组合诊断 · '+model+' · '+address)
  const request=(path,body,timeout=4000)=>send('http://'+address+'/api/'+path,{
    redirect:'error',signal:AbortSignal.timeout(timeout),
    ...(body?{method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify(body)}:{})
  })
  async function online(){
    let res
    try{res=await request('tags')}
    catch(e){
      if(e.cause?.code==='ECONNREFUSED')return false
      throw Error('无法连接本机 Ollama，请检查 11434 端口及服务状态。')
    }
    if(!res.ok||!Array.isArray((await res.json()).models))throw Error('请确认本机 11434 端口运行的是 Ollama。')
    return true
  }
  if(!await online()){
    if(check)throw Error('本机 Ollama 未运行。请运行 SetupAI.cmd 初始化。')
    await start()
    let ready=false
    for(let i=0;i<40&&!ready;i++){await wait(500);ready=await online()}
    if(!ready)throw Error('未检测到本机服务，请手动打开 Ollama 后重试。')
  }
  let info=await request('show',{model})
  if(info.status===404){
    if(check)throw Error('缺少模型，请运行 SetupAI.cmd 下载。')
    await download(request,model)
    info=await request('show',{model})
  }
  if(!info.ok)throw Error('无法读取本机模型详情，请检查模型名和 Ollama 版本。')
  const meta=await info.json()
  if(meta.remote_model||meta.remote_host||!meta.details?.format)throw Error('请使用完整下载到本机的模型。')
  console.log('正在验证结构化输出，首次加载可能需要一些时间…')
  const res=await request('chat',{model,stream:false,
    messages:[{role:'user',content:'只输出 JSON {"ok":true}。'}],
    format:{type:'object',properties:{ok:{type:'boolean',enum:[true]}},required:['ok']},
    options:{temperature:0,num_predict:64,num_ctx:3072}},65000)
  if(!res.ok)throw Error('推理失败，请检查本机内存、Ollama 版本和模型的结构化输出支持。')
  const reply=await res.json()
  let ok=false
  try{ok=JSON.parse(reply.message.content).ok===true}catch{}
  if(!reply.done||reply.done_reason==='length'||!ok)throw Error('结构化输出验证失败，请改用兼容模型。')
  console.log('本机 AI 验证通过。可用 Start.cmd 启动富伴。')
}

if(process.argv[1]&&resolve(process.argv[1])===fileURLToPath(import.meta.url)){
  try{
    if(Number(process.versions.node.split('.')[0])<18)throw Error('请安装 Node.js 18 或更高版本。')
    const args=process.argv.slice(2)
    if(args.some(a=>a!=='--check'))throw Error('用法为 SetupAI.cmd 或 SetupAI.cmd --check。')
    await setup({check:args.includes('--check')})
  }catch(e){
    console.error(e.name==='TimeoutError'?'服务响应超时，请检查网络或本机资源。':e.message)
    console.error('量化评分、人工入池与组合图表仍可使用。')
    process.exitCode=1
  }
}
