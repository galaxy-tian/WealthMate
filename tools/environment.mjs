// Shared by CheckEnv.cmd and the launcher. No npm modules required.
import {spawnSync} from 'node:child_process'
import {join} from 'node:path'
import {existsSync,readdirSync,readFileSync,statSync,accessSync,constants} from 'node:fs'
import net from 'node:net'
const windows=process.platform==='win32'
const programFiles=process.env.ProgramFiles||'C:/Program Files'
const exe=name=>name+(windows?'.exe':'')
function children(root) {
 try { return readdirSync(root,{withFileTypes:true}).filter(x=>x.isDirectory()).map(x=>join(root,x.name)) }
 catch { return [] }
}
function version(program,args){
 const r=spawnSync(program,args,{encoding:'utf8',windowsHide:true,timeout:10000})
 return r.status===0 ? (r.stdout+'\n'+r.stderr).trim().split(/\r?\n/)[0] : ''
}
export function javaRuntime(){
 const options=[]
 if(process.env.JAVA_HOME)options.push(join(process.env.JAVA_HOME,'bin',exe('java')))
 options.push('java')
 if(windows){
   for (const vendor of ['Java','Eclipse Adoptium','Microsoft','Amazon Corretto']) {
     for (const d of children(join(programFiles,vendor))) options.push(join(d,'bin','java.exe'))
   }
   for (const d of children(join(programFiles,'JetBrains'))) options.push(join(d,'jbr','bin','java.exe'))
 }
 let fallback
 for(const cmd of options){
   if(cmd!=='java'&&!existsSync(cmd)) continue
   const info=version(cmd,['-version'])
   const n=Number(info.match(/version "(\d+)/)?.[1]||0)
   if(n===21)return {cmd,info}
   if(n>21&&!fallback)fallback={cmd,info}
 }
 if(fallback)return fallback
 throw Error('找不到 Java 21。安装 JDK 21，将 JAVA_HOME 指向安装目录，或把 bin 加入 PATH。')
}
export function mysqlTools(){
 const choice=process.env.MYSQL_BIN
 const candidates=choice?[choice]:[...(windows?children(join(programFiles,'MySQL')).filter(x=>/MySQL Server 8\./i.test(x)).sort().reverse().map(x=>join(x,'bin')):[]),'']
 for(const dir of candidates) {
   const cmd=name=>dir?join(dir,exe(name)):name
   if (dir&&!['mysql','mysqld','mysqladmin'].every(name=>existsSync(cmd(name))))continue
   const info=version(cmd('mysqld'),['--no-defaults','--version'])
   if(!/Ver\s+8\./i.test(info))continue
   if (['mysql','mysqladmin'].every(name=>version(cmd(name),['--no-defaults','--version'])))return {cmd,info}
 }
 throw Error('需要 MySQL Server 8 的 mysql、mysqld 和 mysqladmin。检查 MYSQL_BIN 是否指向正确的 bin 目录。')
}
export function portsFor(sandbox=false){
 if(sandbox)return [33732,5186,8095,8096,18093]
 const offset=Number(process.env.WM_PORT_OFFSET||0)
 if(!Number.isInteger(offset)||offset<0||offset>30000)throw Error('WM_PORT_OFFSET 应为 0 至 30000 的整数')
 return [33742,5197,8105,8106,18103].map(p=>p+offset)
}
export function checkPort(port){
 return new Promise((resolve,reject)=>{
   const s=net.createServer()
   s.once('error',e=>reject(Error('127.0.0.1:'+port+' 不可用（'+e.code+'）。请检查旧版是否仍在运行，或参考常见问题中的备用端口。')))
   s.listen(port,'127.0.0.1',()=>s.close(resolve))
 })
}
export function fileCheck(){
 const expected=['start.mjs','gateway.mjs','web/index.html','web/research.html','web/research-team.js','web/research-team.css','web/screening.js','web/explore.js','web/distribution.mjs','web/analysis.mjs','web/portfolio.css','tools/demo52.mjs','tools/demo51.mjs','web/research-board.js','web/research-board.css','web/research-tracking.js','web/market.js','web/quant/index.html','fund-server.jar','server/com/example/advisor/AdvisorApplication.class','server/application-unified.yml','factor/com/factor/FactorManagementSubsystemApplication.class','factor/application.yml']
 for(const f of ['trade-sources.txt','factor-sources.txt','factor-cp.txt']){
   expected.push(...readFileSync(f,'utf8').trim().split(/\r?\n/))
 }
 for(const name of ['fund','factor','trade'])expected.push('source/'+name+'/pom.xml')
 const sqlList=JSON.parse(readFileSync('tools/sql-files.json','utf8'))
 for(const name of sqlList) expected.push('sql/'+name)
 for(const [base,prefix] of [['web',''],['web/quant','quant/']]){
   const html=readFileSync(base+'/index.html','utf8')
   for(const [,asset] of html.matchAll(/(?:href|src)=["']([^"']*assets\/[^"']+)["']/g)){
     const path=asset.replace(/^\.?\//,'').split(/[?#]/)[0]
     expected.push(path.startsWith('quant/')?'web/'+path:'web/'+prefix+path)
   }
 }
 for(const f of expected)if(!existsSync(f)||!statSync(f).size)throw Error('缺少或为空：'+f+'，请重新完整解压。')
 accessSync('.',constants.W_OK)
 return '运行文件、源码清单、'+sqlList.length+' 份分步 SQL 及目录写入权限'
}
