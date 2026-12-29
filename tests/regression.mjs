// Only uses the V5 test gateway. Run in the project directory after node start.mjs --test.
import {spawnSync} from 'node:child_process'
import {fileURLToPath} from 'node:url'
import {dirname,resolve} from 'node:path'
import {tmpdir} from 'node:os'
import {existsSync} from 'node:fs'
import {createHash} from 'node:crypto'
import net from 'node:net'
import {realpathSync} from 'node:fs'
process.chdir(resolve(dirname(fileURLToPath(import.meta.url)),'..'))
const tag=process.env.WM_TEST_RUN||''
if(tag&&!/^[a-zA-Z0-9_-]{1,32}$/.test(tag))throw Error('验收编号不合法')
const hash=s=>createHash('sha256').update(s).digest('hex')
const state=resolve(tmpdir(),'WealthMate-V5-'+hash(process.cwd()).slice(0,12)+'-test'+(tag?'-'+tag:''))
if(!existsSync(resolve(state,'ready')))throw Error('请在同一目录、同一验收编号下启动 node start.mjs --test')
if(process.platform==='win32')await new Promise((ok,fail)=>{
 const id=hash(realpathSync.native(state).toLowerCase()).slice(0,16)
 const c=net.createConnection('\\\\.\\pipe\\WealthMate-'+id)
 c.once('connect',()=>c.write('status'))
 c.resume() // 启动器会在控制管道返回当前网关地址。
 c.once('end',ok)
 c.once('error',()=>fail(Error('此 V5 目录的验收实例未启动。')))
})
const tests=['check-accounts','tests/v4-research','tests/v4-factor','tests/v4-handoff','tests/v4-tracking','tests/v4-strategy','tests/v4-strategy-identity','tests/v4-approval','tests/v4-product-integrity','tests/v4-product','tests/v4-access','tests/v4-activity','check','tests/v5-team','tests/v4-trade','tests/v4-rebalance','tests/v4-partial','tests/v4-valuation','tests/v4-billing','tests/v4-trade-dates','tests/v4-factor --recompute','tests/v4-factor-history','tests/v4-replay']
let count=0
for(const name of tests){
 console.log('['+(++count)+'/'+tests.length+'] '+name)
 const [file,...args]=name.split(' ')
 const proc=spawnSync(process.execPath,[file+'.mjs',...args],{stdio:'inherit',windowsHide:true,timeout:240000})
 if(proc.error)throw proc.error
 if(proc.status!==0)process.exit(proc.status||1)
}
console.log('PASS '+count+'/'+tests.length+' V5 联合验收')
