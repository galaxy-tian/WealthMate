// Run on the isolated course fixtures after regression.mjs.
// The flow under test is: unified login -> four role landing pages -> contextual screens and state change.
const {chromium}=require(process.env.WM_PLAYWRIGHT||process.cwd()+'/source/trade/frontend/node_modules/playwright')
const path=require('path'),fs=require('fs')
const base='http://127.0.0.1:5186'
const pathOut=fs.mkdtempSync(path.join(require('node:os').tmpdir(),'WealthMate-ui-'))
console.log('浏览器验收记录',pathOut)
const errors=[]
;(async()=>{
 const b=await chromium.launch({headless:true,executablePath:process.env.WM_CHROME||undefined})
 try{
 for (const [role,label] of Object.entries({trader:'运营管理',admin:'审核管理',client:'投资服务',research:'研究分析'})){
 const p=await b.newPage({viewport:{width:1440,height:900}})
 p.setDefaultTimeout(22000)
 p.on('pageerror',e=>errors.push([role,'pageerror',e.message.slice(0,170)]))
 p.on('response',r=>{if(r.status()>=400) errors.push([role,r.status(),r.url().replace(base,'').slice(0,85)])})
 p.on('console',m=>{if(['error','warning'].includes(m.type()))errors.push([role,m.type(),m.text().slice(0,88)])})
 async function check(step){
   if(role==='research' && step==='home'){
     await p.locator('.wm-primary').waitFor()
     await p.locator('#ic-chart svg').waitFor()
     await p.locator('#fund-ranking tbody tr').first().waitFor()
   }
   await p.waitForLoadState('networkidle',{timeout:5500}).catch(()=>{})
   const body=(await p.locator('body').innerText()).trim()
   const width=await p.evaluate(()=>document.documentElement.scrollWidth)
   console.log(role,step,p.url().replace(base,''),await p.title(),width,body.length,body.slice(0,36).replaceAll('\n',' '))
   if(body.length<18||/Error:|未授权访问|403 Forbidden/.test(body)||await p.locator('vite-error-overlay').count())errors.push([role,step,'blank/overlay'])
   await p.screenshot({animations:'disabled',path:path.join(pathOut,role+'-'+step+'.png')})
 }
 try{
 await p.goto(base+'/login')
 await p.getByRole('button',{name:label,exact:true}).click()
 await p.locator('#password').fill('FundDemo@2026')
 await p.locator('.submit').click()
 await p.waitForURL(u=>!u.pathname.startsWith('/login'))
 await check('home')
 const go=async(url,step)=>{await p.goto(base+url);await check(step)}
 if(role==='trader'){
   await p.getByRole('button',{name:'工作台搜索'}).click()
   await p.getByLabel('搜索关键词').fill('华夏成长混合')
   await p.getByRole('button',{name:'搜索',exact:true}).click()
   await p.waitForLoadState('networkidle')

   await p.getByRole('tab',{name:/^基金/}).first().click()
   await p.locator('.hits a[href*="/operation/funds/"]').first().click()
   await p.waitForURL('**/operation/funds/*')
   await check('fund')
   await go('/operation/strategies/create','create')
   await p.getByText('从研究组合导入',{exact:true}).click()
   await p.locator('.el-dialog:visible').waitFor()
   // Pin check.mjs's allocation. The post-review test also sends a newer, different allocation.
   await p.locator('.el-dialog:visible tr').filter({hasText:'富伴 · 均衡优选'}).first().getByRole('button',{name:'导入',exact:true}).click()
   await p.locator('.el-dialog:visible').waitFor({state:'hidden'})
   const readRatios=async name=>p.locator('.operation-card').filter({has:p.getByText(name,{exact:true})}).locator('tbody tr').evaluateAll(rows=>rows.map(row=>Number(row.querySelector('input[role=spinbutton]')?.value)))
   const groups=await readRatios('大类资产配置')
   const weights=await readRatios('成分基金管理')
   console.log('IMPORT',groups,weights)
   if(groups.length!==3 || groups.slice().sort((a,b)=>a-b).join(',')!=='16,38,46'||weights.join(',')!=='16,18,24,22,20')throw Error('import weights mismatch '+JSON.stringify([groups,weights]))
   await check('import')
   await go('/operation/products/1/rules','rule')
   await p.getByText('规则对比',{exact:true}).click()
   await p.locator('.el-dialog:visible').waitFor()
 } else if(role==='admin'){
  await go('/operation/products/approvals','approve')
  await go('/operation/products','products')
 }else if(role==='client'){
  await go('/client/risk-result','risk')
  await go('/client/risk-assessment','kyc')
  await go('/client/open-account','open')
  await p.waitForURL('**/portfolios')
  await go('/client/ai-advisor','ai')
 }else{
  await go('/quant/workspace/researcher/factor-overview','factor')
  await go('/quant/workspace/researcher/research-handoff','handoff')
  await go('/dashboard','dashboard')
 }
 await go('/me','profile')
 if(role==='client'){await p.setViewportSize({width:390,height:844});await go('/client/home','mobile')}
 }catch(e){errors.push([role,'fatal',e.message.substring(0,220)])}finally{await p.close()}
 }
 }finally{await b.close()}
 const distinct=[...new Set(errors.map(x=>JSON.stringify(x)))]
 fs.writeFileSync(path.join(pathOut,'qa-errors.json'),JSON.stringify(errors))
 console.log('issues',distinct.length,distinct.slice(0,14))
 if(errors.length)process.exitCode=1
})()