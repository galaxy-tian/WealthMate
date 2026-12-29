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
 await a('launchSaved','balanced')
 await loc('.ex-main').waitFor()
 const {funds,dates}=await read('/fund-api/market')
 const box=loc('.ex-dist'),graph=loc('.ex-main'),pause=(n=350)=>p.waitForTimeout(n)
 const marker=()=>loc('.pf-marker').evaluate(e=>({...e.dataset}))
 const xy=async (selector,dx=.5,dy=.5)=>{
   const b=await loc(selector).boundingBox()
   return [b.x+b.width*dx,b.y+b.height*dy]
 }
 const snap=async file=>{if(process.env.WM_QA_SHOTS)await p.screenshot({path:process.env.WM_QA_SHOTS+'/'+file+'.png'})}
 const grid=()=>p.locator('.ex-window').innerText()
 const sign=x=>(x>0?'+':'')+x.toFixed(3)+'%'
 const point=async(i,k)=>xy(`[data-curve="${i}"] circle:nth-of-type(${k+1})`)
 const checkDaily=async()=>{
   const m=await marker(),i=+m.seriesIndex
   const code=await loc(`[data-box="${i}"] text`).textContent()
   const f=funds.find(x=>x.code===code)
   assert(f,code)
   const value=f.r[dates.indexOf(m.date)]
   assert.equal(+m.value,value)
   assert.equal(await loc('.pf-info strong').textContent(),sign(value))
   assert.equal((await loc('.ex-cross text').textContent()),m.date)
   assert.equal(await loc('[data-curve].selected').getAttribute('data-curve'),m.seriesIndex)
 }
 await z('help')
 assert((await loc('.ex-guide').innerText()).includes('四分位距'))
 await p.keyboard.press('Escape')
 assert(await loc('.ex-guide').isHidden())
 await p.mouse.move(...await xy('.ex-main',.45,.34))
 for(let j=0;j<3;j++){await p.mouse.wheel(0,-120);await pause()}
 await panel.waitFor()
 const rect=await box.boundingBox()
 assert(rect.height<320&&rect.width<=480)
 assert(await loc('.pf-sum').count()===0)
 assert(await loc('.pf-five').isHidden())
 // Underlying endpoints and the selected date must not be covered at the zoom anchor.
 const cross=await loc('.ex-cross line').boundingBox()
 assert(cross.x<rect.x||cross.x>rect.x+rect.width)
 await p.mouse.move(...await point(1,2));await pause(180)
 await checkDaily()
 const first=await marker()
 const y0=(await loc('.pf-marker').boundingBox()).y
 await p.mouse.move(...await point(1,4));await pause(200)
 const second=await marker()
 assert.notEqual(first.date,second.date)
 assert(Math.abs(y0-(await loc('.pf-marker').boundingBox()).y)>1)
 await checkDaily();await snap('light')
 await p.mouse.click(...await point(1,4))
 assert(await loc('[data-zoom=unlock]').isVisible())
 await p.mouse.move(...await point(1,1))
 assert.equal((await marker()).date,second.date)
 await z('pin');await pause()
 assert(await loc('.pf-five').isVisible())
 assert((await loc('.pf-sum').innerText()).includes('组合区间表现'))
 assert.equal((await marker()).date,second.date)
 assert((await loc('.ex-cross line').boundingBox()).x<(await panel.boundingBox()).x)
 const win=(await grid()).match(/\d{4}-\d{2}-\d{2}/g)
 const start=dates.indexOf(win[0]),end=dates.indexOf(win[1])
 const fs=[]
 for(const code of await p.locator('[data-box] text').allTextContents()){
   if(code!=='组合')fs.push(funds.find(x=>x.code===code))
 }
 const r=dates.slice(start,end+1).map((_,j)=>fs.reduce((s,f)=>s+f.r[start+j],0)/fs.length)
 let nav=1,peak=1,loss=0
 for(const v of r){nav*=1+v/100;peak=Math.max(peak,nav);loss=Math.max(loss,1-nav/peak)}
 const mean=r.reduce((a,b)=>a+b)/r.length
 const vol=Math.sqrt(252*r.reduce((a,v)=>a+(v-mean)**2,0)/(r.length-1))
 const result=(await p.locator('.pf-stats b').allTextContents()).map(parseFloat)
 assert.deepEqual(result,[(nav-1)*100,loss*100,vol].map(v=>Number(v.toFixed(2))))
 await z('unlock')
 await loc('[data-box="2"]').hover()
 await checkDaily()
 await snap('fixed')
 const y=await marker()
 await loc('[data-box="2"]').focus()
 await p.keyboard.press('ArrowRight')
 assert.equal((await marker()).date,dates[dates.indexOf(y.date)+1])
 await checkDaily()
 await z('parts');assert.equal(await p.locator('.pf-parts>span').count(),fs.length)
 await z('parts');await z('pin');await pause()
 assert(await loc('.pf-sum').count()===0)
 console.log('PASS zoom anchor, light view, marker, lock, dock, reverse focus, daily values, interval return / drawdown / volatility')
 await z('reset');await pause()
 assert(await box.isHidden())
 await z('box');await pause()
 await z('pin');await pause()
 const out=loc('.ex-out')
 const day=(await out.getAttribute('aria-label')).split(' ')[1]
 await out.click()
 assert.equal((await marker()).date,day)
 assert.equal(await loc('.ex-cross text').textContent(),day)
 assert(await loc('.pf-at.unusual').count())
 await z('unlock')
 await z('full');await pause()
 assert(await p.evaluate(()=>!!document.fullscreenElement))
 await z('full');await pause()
 await z('close')
 await a('mode',1)
 await z('box');await pause();await z('pin');await pause()
 await loc('[data-box="1"]').hover()
 const dd=await marker()
 const date=dates.indexOf(dd.date)
 let price=1,high=1
 for(const val of fs[0].r.slice(-252).slice(0,date-dates.length+253)){price*=1+val/100;high=Math.max(high,price)}
 assert(Math.abs(+dd.value-(price/high-1)*100)<1e-8)
 assert((await loc('.pf-kind').innerText()).includes('回撤'))
 console.log('PASS outlier date and series, fullscreen, daily drawdown based on observation-period peak')
 await p.emulateMedia({reducedMotion:'reduce'})
 for(const width of [1100,900,768,390,360]){
   await p.setViewportSize({width,height:844});await pause()
   assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth))
   const card=await box.boundingBox()
   assert(card.x>=0&&card.x+card.width<=width)
   const track=await loc('.ex-track').boundingBox()
   assert(card.y+card.height<=track.y+2,JSON.stringify([width,card,track]))
   if(width===390){await panel.scrollIntoViewIfNeeded();await snap('mobile')}
 }
 await z('pin');await pause(100)
 await z('close');await pause(100)
 assert(await box.isHidden())
 assert.deepEqual(errors,[])
 console.log('PASS responsive widths 360–1100, reduced motion, unpin and close')
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exitCode=1})
