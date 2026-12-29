// Run from V4 on the isolated "node start.mjs --test" gateway, no regression fixtures needed.
const {chromium}=require(process.env.WM_PLAYWRIGHT||process.cwd()+'/source/trade/frontend/node_modules/playwright')
const assert=require('node:assert/strict')
const fs=require('node:fs'), path=require('node:path')
const base='http://127.0.0.1:5186'
const folder=fs.mkdtempSync(path.join(require('node:os').tmpdir(),'WealthMate-nav-'))
const roles={research:'研究分析',client:'投资服务',trader:'运营管理',admin:'审核管理'}
const errors=[]
async function verify(browser,role){
 const p=await browser.newPage({viewport:{width:1440,height:900}})
 p.setDefaultTimeout(14000)
 p.on('pageerror',e=>errors.push([role,'page error',e.message.slice(0,140)]))
 p.on('response',r=>{if(r.status()>=400)errors.push([role,r.status(),r.url().replace(base,'').slice(0,90)])})
 p.on('console',e=>{if(e.type()==='error')errors.push([role,e.text().slice(0,125)])})
 const workspace=['admin','trader'].includes(role)?'operation':role
 const personal='/'+workspace+'/me'
 const tabNames=['个人资料',...(role==='client'?['投资档案']:role==='research'?['研究偏好','个性化显示']:[]),'修改密码']
 const primary=p.locator('.wm-primary')
 const user=p.locator('.wm-icon[aria-label="个人菜单"]')
 const secondary=p.locator('.wm-secondary')
 async function labels(){await primary.waitFor();return primary.locator(':scope > *').allTextContents()}
 async function enter(text){
  await user.click()
  await p.getByText(text,{exact:true}).filter({visible:true}).first().click()
 }
 async function shot(key){
  await p.screenshot({path:path.join(folder,role+'-'+key+'.png'),animations:'disabled'})
 }
 async function account(step){
  const before=await labels()
  const alerts=await p.locator('.wm-icon .unread').count()
  await enter('个人中心')
  await p.waitForURL(u=>u.pathname===personal)
  await p.locator('.me-form input[autocomplete=nickname]').waitFor()
  assert.deepEqual(await labels(),before)
  assert.equal(await primary.locator('[aria-current=page],.is-current').count(),0)
  assert.equal(await p.locator('.wm-header').count(),1)
  assert.equal(await p.locator('.wm-header .wm-icon').count(),2)
  assert.equal(await user.getAttribute('aria-current'),'page')
  // Read the settled navigation color after the active tab's CSS transition.
  await primary.evaluate(nav=>Promise.allSettled(nav.getAnimations({subtree:true}).map(a=>a.finished)))
  const colors=await p.locator('.wm-header').evaluate(header=>{
   const color=selector=>getComputedStyle(header.querySelector(selector)).color
   return [color('.wm-primary > :first-child'),color('[aria-label="个人菜单"]'),color('.wm-secondary [aria-current=page]')]
  })
  assert.notEqual(colors[0],colors[1])
  assert.notEqual(colors[0],colors[2])
  assert.equal(await p.locator('vite-error-overlay').count(),0)
  assert.match(await p.title(),/个人中心.*富伴WealthMate/)
  await p.locator('.wm-header').screenshot({path:path.join(folder,role+'-'+step+'-header.png'),animations:'disabled'})
  assert.deepEqual(await secondary.locator('button').allTextContents(),tabNames)
  assert.equal(await secondary.locator('[aria-current=page]').innerText(),'个人资料')
  assert.equal(await p.getByText(/^返回(研究工作台|运营工作台|因子管理|首页总览)$/).count(),0)
  if(alerts)assert.equal(await p.locator('.wm-icon .unread').count(),alerts)
  await shot(step)
  console.log(role,step,p.url().slice(base.length),before.join(' / '),tabNames.join(' / '))
  return before
 }
 async function select(label){
  await secondary.getByRole('button',{name:label,exact:true}).click()
  await secondary.locator('[aria-current=page]').filter({hasText:label}).waitFor()
  if(label==='投资档案')await p.locator('.profile-page').waitFor()
  else await p.locator('.me-form h1').filter({hasText:label}).waitFor()
 }
 try{
  await p.goto(base+'/login')
  await p.getByRole('button',{name:roles[role],exact:true}).click()
  await p.locator('#password').fill('FundDemo@2026')
  await p.locator('.submit').click()
  await p.waitForURL(u=>!u.pathname.startsWith('/login'))
  await primary.waitFor()
  await p.waitForLoadState('networkidle')
  const before=await account('personal')
  for(const label of tabNames.slice(1)) await select(label)
  await p.reload()
  await p.locator('input[autocomplete=current-password]').waitFor()
  assert.deepEqual(await labels(),before)
  await select('个人资料')
  if(role==='research'){
   await primary.getByText('因子管理',{exact:true}).click()
   await p.waitForURL('**/factor-overview')
   await account('from-factor')
   await primary.getByText('基金研究',{exact:true}).click()
   await p.waitForURL('**/research.html#funds')
   await primary.waitFor()
   await p.goto(base+'/dashboard')
   const data=await account('from-data')
   assert(data.includes('数据中心'))
   await p.goto(base+'/me?from=factor&tab=preferences')
   await p.locator('.me-form h1').filter({hasText:'研究偏好'}).waitFor()
   await p.getByLabel('全局搜索',{exact:true}).click()
   await p.waitForURL('**/research.html#search')
   await p.locator('dialog[open] input').first().waitFor()
  }else{
   await p.getByRole('button',{name:'工作台搜索'}).click()
   await p.getByLabel('搜索关键词').waitFor()
   await p.keyboard.press('Escape')
   await p.getByLabel('搜索关键词').waitFor({state:'hidden'})
   await primary.locator('a').first().click()
   await p.waitForURL(u=>u.pathname===(role==='client'?'/client/home':'/operation/workbench'))
   if(role==='client'){
    await p.goto(base+'/client/profile')
    await p.locator('.profile-page').waitFor()
    assert.equal(new URL(p.url()).pathname,personal)
    await enter('消息中心')
    await p.waitForURL('**/client/messages')
    await p.goto(base+'/operation/me')
    await p.waitForURL('**/403')
   }
   if(role==='admin'){
    await enter('系统管理')
    await p.waitForURL('**/system/users')
    assert.deepEqual(await labels(),before)
    await secondary.getByText('操作日志').click()
    await p.waitForURL('**/system/operation-logs')
    await account('from-system')
   }
  }
  await p.goto(base+'/me')
  await p.locator('.me-form').waitFor()
  assert.equal(new URL(p.url()).pathname,personal)
  assert.deepEqual(await labels(),before)
  await p.setViewportSize({width:390,height:844})
  await select('修改密码')
  assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth),390)
  await shot('mobile')
  console.log(role,'PASS')
 }catch(e){
  errors.push([role,p.url().replace(base,''),e.message.slice(0,320)])
  await shot('failure')
 }finally{await p.close()}
}
;(async()=>{
 console.log(folder)
 const browser=await chromium.launch({headless:true,executablePath:process.env.WM_CHROME||undefined})
 try{await Promise.all(Object.keys(roles).map(role=>verify(browser,role)))}finally{await browser.close()}
 console.log('issues',errors.length,JSON.stringify(errors))
 if(errors.length)process.exitCode=1
})()