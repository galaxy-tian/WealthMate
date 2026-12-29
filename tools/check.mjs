import {fileURLToPath} from 'node:url'
import {existsSync, readFileSync} from 'node:fs'
import {createHash} from 'node:crypto'
import {javaRuntime,mysqlTools,portsFor,checkPort,fileCheck} from './environment.mjs'
import {execFileSync} from 'node:child_process'
process.chdir(fileURLToPath(new URL('../',import.meta.url)))
console.log('富伴 WealthMate V5.2 · 联合交付版环境检查\n')
let failed=0
async function test(name,fn) {
 try{console.log('[通过] '+name+'  '+await fn())}
 catch(e){console.error('[检查] '+name+'  '+e.message);failed++}
}
await test('Node.js',()=>{if(+process.versions.node.split('.')[0]<18)throw Error('需要 Node.js 18+，推荐 22');return process.version})
await test('Java',()=>{const v=javaRuntime();return v.info+'  '+v.cmd})
await test('MySQL',()=>mysqlTools().info)
await test('程序',fileCheck)
await test('完整 SQL',()=>execFileSync(process.execPath,['tools/prepare-sql.mjs','--check'],{encoding:'utf8',windowsHide:true}).trim())
if(existsSync('tools/files.sha256')){
 await test('交付文件校验',()=>{
   const bad=[],rows=readFileSync('tools/files.sha256','utf8').trimEnd().split(/\r?\n/)
   for (const row of rows){
     const path=row.slice(66)
     if(!existsSync(path)||createHash('sha256').update(readFileSync(path)).digest('hex')!==row.slice(0,64))bad.push(path)
   }
   if(bad.length)throw Error(bad.length+' 个文件缺失或与交付版不同：'+bad.slice(0,4).join('、')+'。自行改过代码或重建后出现差异属正常。')
   return rows.length+' 个文件一致'
 })
}
const demo=process.argv.includes('--demo')
await test(demo?'演示端口':'日常端口',async()=>{
 const ports=portsFor(demo)
 for(const port of ports)await checkPort(port)
 return ports.join('、')
})
console.log(failed?'\n请先核对上述 '+failed+' 项提示。运行中再次检测会提示端口占用。':'\n检查通过。可以启动 '+(demo?'Demo.cmd':'Start.cmd')+'。')
process.exitCode=failed?1:0
