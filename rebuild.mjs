// Rebuild in a unique staging folder. No tools run in the user's frontend source tree.
import {spawnSync} from 'node:child_process'
import {basename,dirname,join,resolve} from 'node:path'
import {cpSync,existsSync,mkdirSync,mkdtempSync,readdirSync,readFileSync,renameSync,rmSync} from 'node:fs'
import {fileURLToPath} from 'node:url'

const home = dirname(fileURLToPath(import.meta.url))
process.chdir(home)
const mode = process.argv[2] || 'all'
const win = process.platform === 'win32'
function fail(message){throw Error(message)}
function run(exe,args,cwd=home){
  const res=spawnSync(exe,args,{cwd,stdio:'inherit',windowsHide:true})
  if(res.error)throw res.error
  if(res.status!==0)fail(exe+' 执行失败，退出码 '+res.status)
}
function java21(){
  const file=win?'java.exe':'java'
  const homes=[process.env.JAVA_HOME]
  if(win){
    const root=process.env.ProgramFiles||'C:/Program Files'
    for(const base of ['Java','Eclipse Adoptium','JetBrains']){
      const dir=join(root,base)
      if(existsSync(dir))for(const child of readdirSync(dir))homes.push(join(dir,child,base==='JetBrains'?'jbr':''))
    }
  }
  const candidates=homes.filter(Boolean).map(h=>join(h,'bin',file)).filter(existsSync)
  candidates.push(file)
  for(const exe of candidates){
    const result=spawnSync(exe,['--list-modules'],{encoding:'utf8',windowsHide:true})
    if(result.status===0 && /^jdk\.compiler@21(?:\.|\+|\s|$)/m.test(result.stdout))return exe
  }
  fail('编译需要 JDK 21。请将 JAVA_HOME 指向包含 bin 和 jmods 的 JDK 21 目录，或将它加入 PATH。')
}
function frontend(folder,stage,prefix){
  const work=join(stage,basename(folder))
  cpSync(folder,work,{recursive:true,filter:p=>!['node_modules','dist','coverage','test-results','playwright-report','.git','.idea','.vscode'].includes(basename(p))})
  if(!existsSync(join(work,'package-lock.json')))fail(folder+' 缺少 package-lock.json')
  for(const task of ['ci --prefer-offline --no-audit --no-fund','test','run build']){
    console.log('\n'+folder+'  npm '+task)
    if(win)run(process.env.ComSpec||'cmd.exe',['/d','/c','npm.cmd',...task.split(' ')],work)
    else run('npm',task.split(' '),work)
  }
  const dist=join(work,'dist')
  const entry=readFileSync(join(dist,'index.html'),'utf8')
  const links=[...entry.matchAll(/(?:src|href)="(\/(?:quant\/)?assets\/[^"]+)"/g)].map(x=>x[1])
  if(!links.length || links.some(link=>!link.startsWith(prefix+'assets/')||!existsSync(join(dist,link.slice(prefix.length)))))fail(folder+' 构建入口或资源缺失')
  return dist
}
// Commit only build outputs. If a file is locked, restore previously moved items in reverse order.
function publish(items,stage){
  const backup=join(stage,'previous')
  mkdirSync(backup)
  const done=[]
  try{
    for(const [from,target] of items){
      const saved=join(backup,String(done.length))
      if(existsSync(target))renameSync(target,saved)
      const item={target,saved,from,installed:false}
      done.push(item)
      renameSync(from,target)
      item.installed=true
    }
  }catch(err){
    for(const it of done.reverse()){
      if(it.installed)renameSync(it.target,it.from)
      if(existsSync(it.saved))renameSync(it.saved,it.target)
    }
    throw err
  }
}
let stage
try{
  if(!['all','backend','frontend'].includes(mode))fail('用法  Rebuild.cmd [all|backend|frontend]')
  const [major,minor]=process.versions.node.split('.').map(Number)
  if(mode!=='backend' && !((major===20 && minor>=19)||(major===22 && minor>=13)||major>=24))fail('前端开发需要 Node.js 20.19.x、22.13+ 的 22 系列或 24 及以上版本，建议 22.19.0。')
  stage=mkdtempSync(join(home,'.wm-build-'))
  const items=[]
  if(mode!=='frontend'){
    const java=java21()
    console.log('编译后端，使用 '+java)
    run(java,['-Dfile.encoding=UTF-8','-Duser.language=en','tools/BackendBuild.java',stage])
    for(const name of ['server','factor','fund-server.jar','trade-sources.txt','factor-sources.txt'])items.push([join(stage,name),name])
  }
  if(mode!=='backend'){
    const trade=frontend('source/trade/frontend',stage,'/')
    const quant=frontend('source/factor/frontend-vue',stage,'/quant/')
    for(const item of readdirSync(trade)){
      if(/^research(?:\.|-)|^quant$/i.test(item))fail('交易前端输出与研究或因子页面冲突  '+item)
      items.push([join(trade,item),join('web',item)])
    }
    items.push([quant,'web/quant'])
  }
  publish(items,stage)
  console.log('\n构建完成，可运行 Start.cmd 进行验证。')
}catch(err){
  process.exitCode=1
  console.error('构建失败  '+err.message)
}finally{
  if(stage && dirname(resolve(stage))===home && basename(stage).startsWith('.wm-build-')){
    const saved=join(stage,'previous')
    if(process.exitCode===1 && existsSync(saved) && readdirSync(saved).length){
      console.error('部分文件被占用，原文件已保存在 '+saved+'，请检查后恢复。')
    }else{
      try{rmSync(stage,{recursive:true,force:true,maxRetries:3})}
      catch{console.warn('临时文件被占用，请稍后检查 '+stage)}
    }
  }
}
