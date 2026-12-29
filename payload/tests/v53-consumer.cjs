// Browser verification on the original isolated demo data. No portfolio edits.
const {chromium}=require(process.env.WM_PLAYWRIGHT||'playwright')
const assert=require('node:assert/strict')
;(async()=>{
 const b=await chromium.launch({executablePath:process.env.WM_CHROME||undefined})
 try{
 const p=await b.newPage({viewport:{width:1440,height:900}})
 p.setDefaultTimeout(35000)
 const errors=[]
 p.on('pageerror',e=>{errors.push(e.message);console.error(e.stack)})
 const host='http://127.0.0.1:5186'
 const token=(await (await p.request.post(host+'/api/auth/login',{data:{username:'research',password:'FundDemo@2026'}})).json()).data.token
 await p.addInitScript(t=>sessionStorage.setItem('ra_token',t),token)
 const read=async path=>(await (await p.request.get(host+path,{headers:{Authorization:'Bearer '+token}})).json()).data
 const loc=s=>p.locator(s).first()
 const a=(k,v)=>loc('[data-a="'+k+'"]'+(v===undefined?'':'[data-v="'+v+'"]')).click()
 const z=k=>loc('[data-zoom="'+k+'"]').click()
 const panel=loc('.ex-dist.shown')
 const open=async()=>{await p.goto(host+'/research.html#analysis');await loc('.pf-index').waitFor()}
 await open()
 await a('launchSaved','deskConsumer')
 const {dates}=await read('/fund-api/market')
 const xFor=(b,day)=>b.x+56+(b.width-68)*dates.slice(-252).indexOf(day)/251
 await z('brush')
 const b0=await loc('.ex-main').boundingBox()
 const y=b0.y+60
 await p.mouse.move(xFor(b0,'2026-03-13'),y)
 await p.mouse.down();await p.mouse.move(xFor(b0,'2026-04-10'),y,{steps:8});await p.mouse.up()
 await panel.waitFor();await p.waitForTimeout(360)
 assert.match(await loc('.ex-window').innerText(),/2026-03-13.*2026-04-10.*20 日/)
 await z('pin');await p.waitForTimeout(400)
 const dayBox=await loc('[data-curve="2"] circle:nth-of-type(6)').boundingBox()
 await p.mouse.click(dayBox.x+dayBox.width/2,dayBox.y+dayBox.height/2)
 await loc('[data-box="2"]').hover()
 await p.waitForTimeout(300)
 assert.equal(await loc('.ex-date').innerText(),'2026-03-20')
 assert.equal(await loc('.pf-info strong').innerText(),'-0.490%')
 assert.equal(await loc('.pf-five span:nth-child(3) b').innerText(),'-0.130%')
 assert.deepEqual(await p.locator('.pf-stats b').allTextContents(),['-3.24%','5.62%','18.97%'])
 assert.equal(await loc('.metrics dd').innerText(),'-7.57%')
 console.log('PASS consumption theme / 252 & 20 sessions, 000248 on 2026-03-20 and median')
 if(process.env.WM_QA_SHOTS)await p.screenshot({path:process.env.WM_QA_SHOTS+'/consumer.png'})
 assert.deepEqual(errors,[])
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
