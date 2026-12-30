// WealthMate. Local, isolated course instance. Standard Node.js modules only.
import {spawn,spawnSync} from 'node:child_process'
import {resolve,join,delimiter,dirname} from 'node:path'
import {fileURLToPath} from 'node:url'
import {randomBytes,createHash} from 'node:crypto'
import {mkdirSync,openSync,readFileSync,writeFileSync,existsSync,readdirSync,realpathSync,symlinkSync} from 'node:fs'
import {setTimeout as sleep} from 'node:timers/promises'
import net from 'node:net'
import {javaRuntime,mysqlTools,portsFor,checkPort,fileCheck} from './tools/environment.mjs'
import {tmpdir} from 'node:os'
process.chdir(dirname(fileURLToPath(import.meta.url)))
const win=process.platform==='win32'
const demo=process.argv.includes('--demo')
const sandbox=process.argv.includes('--test')||demo
const runName=sandbox&&!demo?(process.env.WM_TEST_RUN||''):''
if(runName&&!/^[a-zA-Z0-9_-]{1,32}$/.test(runName)) throw Error('无效的验收编号')
const state=demo?resolve('runtime','demo'):sandbox?join(tmpdir(),'WealthMate-V5-'+createHash('sha256').update(process.cwd()).digest('hex').slice(0,12)+'-test'+(runName?'-'+runName:'')):resolve('runtime')
const data=join(state,'data'),local='127.0.0.1'
const [dbPort,webPort,factorPort,fundPort,tradePort]=portsFor(sandbox)
if(sandbox)console.log((demo?'独立演示环境 ':'独立验收环境 ')+state)
let url='http://'+local+':'+webPort
function openWeb(){
 if((!sandbox||demo)&&win&&process.env.WEALTHMATE_NO_BROWSER!=='1'){
  spawn('explorer.exe',[url],{windowsHide:true}).on('error',()=>console.warn('请在浏览器打开 '+url))
 }
}
mkdirSync(state,{recursive:true,mode:0o700})
const instanceId=createHash('sha256').update(realpathSync.native(state).toLowerCase()).digest('hex').slice(0,16)
const controlPipe='\\\\.\\pipe\\WealthMate-'+instanceId
// 仅连接本目录的控制管道。重复运行 Start.cmd 可重新打开网页。
if(win){
 const stopping=process.argv.includes('--stop')
 const running=await new Promise(resolve=>{
  const client=net.createConnection(controlPipe)
  client.on('error',()=>resolve(false))
  client.on('connect',()=>{
   client.write(stopping?'stop':'status')
   if(stopping)console.log('正在停止本项目，请稍候。')
  })
  client.on('end',()=>resolve(true))
  client.on('data',b=>{if(/^http:\/\/127\.0\.0\.1:\d+$/.test(b.toString()))url=b.toString()})
 })
 if(stopping){
  console.log(running?'富伴WealthMate 已停止。':'未找到本目录已就绪的富伴WealthMate 实例。')
  process.exit(running?0:1)
 }
 if(running){
  console.log('富伴WealthMate 已在运行   '+url)
  openWeb()
  process.exit(0)
 }
}
const children=[]
let closing=false,sqlUp=false,rootPass,cmd
function mysqlDataPath(){
 if(!win||!/[^\x00-\x7f]/.test(data))return data
 // Windows MySQL 8 可能无法以中文路径重新打开数据目录。联接仍指向项目内的 runtime。
 const base=process.env.LOCALAPPDATA
 if(!base||/[^\x00-\x7f]/.test(base))throw Error('请把项目放到纯英文路径后启动，例如 D:\\WealthMate')
 const alias=join(base,'WealthMate','runtime-'+instanceId)
 mkdirSync(dirname(alias),{recursive:true})
 if(!existsSync(alias))symlinkSync(state,alias,'junction')
 if(realpathSync.native(alias)!==realpathSync.native(state))throw Error('MySQL 目录联接指向了其他项目：'+alias)
 return join(alias,'data')
}
const log=name=>openSync(join(state,name+'.log'),'a')
function run(exe,args,opts={}){
 const r=spawnSync(exe,args,{encoding:'utf8',maxBuffer:16*1024*1024,...opts})
 if(r.status!==0)throw Error(exe+' 执行失败。'+(r.error?.message||r.stderr?.slice(0,750)||'请检查 runtime 内的日志'))
 return r.stdout
}
function launch(name,exe,args,env=process.env){
 const fd=log(name)
 const child=spawn(exe,args,{env,stdio:['ignore',fd,fd],windowsHide:true})
 child.once('exit',code=>{if(!closing){console.error(name+' 已退出，详见 runtime/'+name+'.log');stop(1)}})
 children.push(child);return child
}
const online=port=>new Promise(ok=>{const s=net.createConnection(port,local);s.setTimeout(500);s.on('connect',()=>{s.destroy();ok(true)});s.on('timeout',()=>{s.destroy();ok(false)});s.on('error',()=>ok(false))})
// Ollama is optional. Reuse an existing loopback service, or own just the process we start.
// Its absence or exit must never interrupt the core application or database.
async function startLocalModel(){
 if(process.env.WM_ADMISSION_AUTOSTART==='0'||!win||!process.env.LOCALAPPDATA||await online(11434))return
 const exe=join(process.env.LOCALAPPDATA,'Programs','Ollama','ollama.exe')
 if(!existsSync(exe)||closing)return
 const fd=log('ollama')
 const child=spawn(exe,['serve'],{windowsHide:true,stdio:['ignore',fd,fd],
    env:{...process.env,OLLAMA_HOST:'127.0.0.1:11434'}})
 child.on('error',()=>console.warn('本地模型未能启动，仍可使用量化评估。'))
 children.push(child)
}
async function wait(port){
 for(let i=0;i<360;i++){
   if(await online(port))return
   if(i===120||i===240)console.log('        服务仍在初始化，等待端口 '+port+' …')
   await sleep(500)
 }
 throw Error('端口 '+port+' 启动超时')
}
const conn=['--no-defaults','--protocol=TCP','-h',local,'-P',String(dbPort),'-uroot']
const sql=(stmt,pw=rootPass)=>run(cmd('mysql'),[...conn,'--default-character-set=utf8mb4','-BN'],{env:{...process.env,MYSQL_PWD:pw},input:stmt})
function stop(code=0){
 if(closing)return
 closing=true
 for(const c of children.slice(1).reverse())if(c.exitCode==null)c.kill()
 if(sqlUp){
  const r=spawnSync(cmd('mysqladmin'),[...conn,'shutdown'],{env:{...process.env,MYSQL_PWD:rootPass},timeout:15000})
  if(r.status===0&&children[0]?.exitCode===null){
   // mysqladmin 同步返回后 Node 才能接收 mysqld 的 exit 事件。
   children[0].once('exit',()=>process.exit(code))
   setTimeout(()=>process.exit(code),8000)
   return
  }
 }
 if(children[0]?.exitCode==null)children[0]?.kill()
 process.exit(code)
}
process.on('SIGINT',()=>stop());process.on('SIGTERM',()=>stop())
try{
 if(+process.versions.node.split('.')[0]<18)throw Error('需要 Node.js 18+')
 const java=javaRuntime().cmd
 console.log('使用 Java：'+java)
 cmd=mysqlTools().cmd
 fileCheck()
 for(const port of [dbPort,factorPort,fundPort,tradePort,webPort])await checkPort(port)
 const key=join(state,'local.json'),datadir=mysqlDataPath()
 const fresh=!existsSync(data)
 if(!fresh&&!existsSync(key))throw Error('数据目录已存在但本机凭据缺失。请保留数据备份，在新目录解压。')
 const secrets=fresh?{root:randomBytes(24).toString('hex'),app:randomBytes(24).toString('hex')}:JSON.parse(readFileSync(key))
 rootPass=secrets.root
 if(fresh){
   console.log('1 / 4   初始化独立 MySQL 数据目录，请勿关闭窗口。')
   writeFileSync(key,JSON.stringify(secrets),{mode:0o600})
   run(cmd('mysqld'),['--no-defaults','--initialize-insecure','--datadir='+datadir])
 }
 const args=['--no-defaults','--datadir='+datadir,'--port='+dbPort,'--bind-address='+local,'--mysqlx=0','--secure-file-priv=NULL','--innodb-flush-log-at-trx-commit=2','--default-time-zone=+08:00']
 args.push(win?'--console':'--socket=')
 launch('database',cmd('mysqld'),args)
 await wait(dbPort)
 sqlUp=true
 if(fresh){
   sql("ALTER USER 'root'@'localhost' IDENTIFIED BY '"+secrets.root+"';",'')
   sql("CREATE USER 'advisor_local'@'127.0.0.1' IDENTIFIED BY '"+secrets.app+"'; GRANT SELECT,INSERT,UPDATE,DELETE ON advisor_unified_v3.* TO 'advisor_local'@'127.0.0.1';")
   console.log('2 / 4   导入基金净值、交易样本及交接表。')
   for(const file of ['01_core','02_business','03_views','04_snapshot','05_demo','05_activity','07_handoff','08_lan','09_client_trade','10_rebalance','11_trade_pricing','12_trade_channel','13_trade_funding']){
    console.log('        '+file+'.sql')
    sql(readFileSync('sql/'+file+'.sql'))
   }
   writeFileSync(join(state,'ready'),'V5')
 }
 if(!existsSync(join(state,'ready')))throw Error('初始化曾中断，请保留原目录，在新目录解压运行。')
 // Incremental updates are separate from the initial snapshot. Existing data is preserved.
 for (const migration of readdirSync('sql').filter(file=>/^1[4-9]_|^[2-9][0-9]_/.test(file)&&file.endsWith('.sql')).sort()){
  const id=migration.slice(0,-4)
  if(!/^[a-z0-9_]+$/.test(id))throw Error('迁移名称不规范')
  if(sql("SELECT COUNT(*) FROM advisor_unified_v3.ua_release WHERE release_id='"+id+"'").trim()==='0'){
   console.log('        '+migration)
   sql(readFileSync(join('sql',migration)))
   sql("INSERT IGNORE INTO advisor_unified_v3.ua_release(release_id) VALUES('"+id+"')")
  }
 }
 console.log('3 / 4   正在启动基金、因子和交易服务。')
 const internalKey=randomBytes(32).toString('hex')
 const env={...process.env,ADVISOR_DB_URL:'jdbc:mysql://127.0.0.1:'+dbPort+'/advisor_unified_v3?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true',ADVISOR_DB_USER:'advisor_local',ADVISOR_DB_PASSWORD:secrets.app}
 // Demo fixtures and historical regression cases explicitly acknowledge review warnings.
 env.WM_PUBLISH_DEFAULT=sandbox?(process.env.WM_PUBLISH_DEFAULT||'warn'):'strict'
 const jvm=['-Xmx768m','-Dfile.encoding=UTF-8','-Duser.timezone=Asia/Shanghai']
 // Classroom mode uses this instance's latest imported NAV date; a blank or unknown date never silently becomes today.
 const persistedDay=sql("SELECT DATE_FORMAT(business_day,'%Y-%m-%d') FROM advisor_unified_v3.wm_business_day WHERE id=1").trim()
 const clock=demo?'2026-12-16':process.env.WM_TRADE_DATE==='system'?'system':persistedDay || process.env.WM_TRADE_DATE || (sandbox?'2026-12-16':'') || sql("SELECT DATE_FORMAT(MAX(nav_date),'%Y-%m-%d') FROM advisor_unified_v3.ua_nav").trim()
 if(clock!=='system'&&!/^\d{4}-\d{2}-\d{2}$/.test(clock))throw Error('请检查 WM_TRADE_DATE 或净值导入情况')
 console.log('交易指令时钟：'+(clock==='system'?'本机上海时间':'课程回放 '+clock+' 10:00，业务日随估值推进'))
 const cp=['factor',...readFileSync('factor-cp.txt','utf8').trim().split(/\r?\n/)].join(delimiter)
 launch('fund',java,[...jvm,'-jar','fund-server.jar','--server.address='+local,'--server.port='+fundPort],
  {...env,ADVISOR_JWT:randomBytes(48).toString('hex'),WM_INTERNAL_KEY:internalKey})
 launch('factor',java,[...jvm,'-cp',cp,'com.factor.FactorManagementSubsystemApplication','--server.address='+local,'--server.port='+factorPort],{...env,WM_INTERNAL_KEY:internalKey})
 launch('trade',java,[...jvm,'-Dwealthmate.trade.date='+clock,'-cp','server'+delimiter+'lib/*','com.example.advisor.AdvisorApplication','--server.address='+local,'--server.port='+tradePort,'--spring.profiles.active=unified','--spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration'],env)
 await Promise.all([wait(fundPort),wait(factorPort),wait(tradePort)])
 const health=await fetch('http://'+local+':'+fundPort+'/api/wealthmate/health',{signal:AbortSignal.timeout(45000)})
 if(!health.ok||!(await health.json()).success)throw Error('基金服务检查失败，请看 runtime/fund.log')
 await startLocalModel().catch(()=>console.warn('本地模型未能启动，仍可使用量化评估。'))
 launch('web',process.execPath,['gateway.mjs'],{...process.env,PORT:String(webPort),WM_INTERNAL_KEY:internalKey,FUND_PORT:String(fundPort),FACTOR_PORT:String(factorPort),TRADE_PORT:String(tradePort)})
 await wait(webPort)
 if(demo){
  const stamp=join(state,'case-ready')
  // A slow first boot may stop between schema installation and the first classroom handoff.
  if(fresh||(!existsSync(stamp)&&sql('SELECT COUNT(*) FROM advisor_unified_v3.wm_publication').trim()==='0')){
   console.log('正在独立演示库中生成均衡优选案例：研究、配权、回测、审核、上架、申购与交割。')
   const logText=run(process.execPath,['check.mjs','01'],{timeout:180000})
   if(!logText.includes('端到端验收通过'))throw Error('演示案例未完成，请核对日志。')
   writeFileSync(stamp,'V5')
  }
  if(!existsSync(stamp))throw Error('演示案例初始化中断。请保留 runtime/demo 备份，在新目录解压运行。')
  const teamStamp=join(state,'team-ready')
  if(!existsSync(teamStamp)){
    run(process.execPath,['tools/demo-team.mjs'],{timeout:90000})
    writeFileSync(teamStamp,'V5')
  }
  const ready51=join(state,'demo51-ready')
  if(!existsSync(ready51)){
    console.log('正在准备团队研究、投后复评和不同阶段的交接案例。')
    run(process.execPath,['tools/demo51.mjs'],{timeout:210000})
    writeFileSync(ready51,'5.1')
  }
  const ready52=join(state,'demo52-ready')
  if(!existsSync(ready52)){
    run(process.execPath,['tools/demo52.mjs'],{timeout:120000})
    writeFileSync(ready52,'5.2')
  }
  console.log('已启用独立演示库。进入基金筛选 → 团队优选，或打开组合分析查看收益分布。')
  console.log('演示产品：富伴 · 均衡优选 01  |  首次生成时已确认模拟申购 1,000 元。')
 }
 if(win){
  // 同一项目的 Stop.cmd 复用 Ctrl+C 的关停流程，无需额外的 TCP 端口。
  const control=net.createServer(socket=>{
   socket.on('error',()=>{})
   socket.once('data',command=>{
    if(command.toString()==='stop')stop()
    else socket.end(url)
   })
  })
  control.on('error',e=>console.warn('Stop.cmd 不可用，请按 Ctrl+C 退出。',e.message))
  control.listen(controlPipe)
 }
 console.log('4 / 4   富伴WealthMate V5.2 '+(demo?'独立演示':'联合交付版')+' 已就绪   '+url+'\n退出请按 Ctrl+C。请勿将 runtime 目录分享给其他人。')
 openWeb()
}catch(err){console.error(err.message);stop(1)}
