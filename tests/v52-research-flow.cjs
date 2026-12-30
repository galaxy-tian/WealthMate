// Only for a fresh, isolated "node start.mjs --test" instance. Writes test records via the UI.
// Set WM_PUBLISH_DEFAULT=strict and a fresh WM_TEST_RUN before startup. Run node tests/v52-research-flow.cjs from the project root.
const assert = require('node:assert/strict')
const { chromium } = require(process.env.WM_PLAYWRIGHT || 'playwright')
const host = 'http://127.0.0.1:5186'
const sorted = ids => ids.map(Number).sort((a, b) => a - b)

async function data(response) {
  const path = new URL(response.url()).pathname
  assert.equal(new URL(response.url()).origin, host)
  assert(response.ok(), path + ' HTTP ' + response.status())
  const result = await response.json()
  assert(result.success, path + ' ' + result.message)
  return result.data
}

async function run(page) {
  page.setDefaultTimeout(35000)
  const errors = [], submissions = []
  page.on('pageerror', error => { errors.push(error.message); console.error(error.stack) })
  page.on('request', r => {
    if (r.method() === 'POST' && r.url() === host + '/quant-api/publish') submissions.push(r.postDataJSON())
  })
  const login = await data(await page.request.post(host + '/api/auth/login', {
    maxRedirects: 0, data: { username: 'research', password: 'FundDemo@2026' }
  }))
  const headers = { Authorization: 'Bearer ' + login.token }
  const read = async path => data(await page.request.get(host + path, { headers, maxRedirects: 0 }))
  const initial = await read('/api/team')
  assert.equal(initial.pool.length, 0, '请使用团队基金池为空的独立 --test 库，禁止在日常库或演示库运行')
  assert.equal(initial.publishPolicy, 'strict', '此用例要求严格交接校验')
  const market = await read('/fund-api/market')
  const ranked = market.funds.map(f => ({ ...f, evaluation: initial.scores[f.id] }))
    .filter(f => f.evaluation && !f.evaluation.errors.length &&
      ['正式入池', '重点观察'].includes(f.evaluation.advice))
    .sort((a, b) => Number(b.evaluation.advice === '正式入池') - Number(a.evaluation.advice === '正式入池')
      || b.evaluation.score - a.evaluation.score || a.code.localeCompare(b.code))
  assert(ranked.length >= 4, '至少需要四只有效的正式或观察候选')
  const funds = ranked.slice(0, 4)
  const ids = funds.map(f => f.id)
  const fifth = ranked[4] || market.funds.find(f => !ids.includes(f.id) && initial.scores[f.id] && !initial.scores[f.id].errors.length)
  assert(fifth, '缺少第五只可勾选的候选基金')
  const tag = String(Date.now())
  const button = (key, value) => page.locator('[data-a="' + key + '"]' +
    (value === undefined ? '' : '[data-v="' + value + '"]')).first()
  const pick = id => page.locator('[data-pick="' + id + '"]')
  const dialog = page.locator('dialog[open]')
  const checked = attr => page.locator('[' + attr + ']:checked')
    .evaluateAll((els, key) => els.map(el => Number(el.getAttribute(key))), attr)
  const open = async step => {
    await page.goto(host + '/research.html?flow=' + step + '#picks')
    await pick(ids[0]).waitFor()
  }
  const selectFour = async () => {
    for (const id of ids) await pick(id).check()
    assert.deepEqual(sorted(await checked('data-pick')), sorted(ids))
    assert(await button('compareSel').isEnabled())
  }
  async function save(name) {
    await button('wmReasons').click()
    const roles = ['核心配置', '收益增强', '风险缓冲', '分散风险']
    for (const [i, f] of funds.entries()) {
      await dialog.locator('#role' + f.id).fill(roles[i])
      await dialog.locator('#why' + f.id).fill('同类评分 ' + f.evaluation.score + ' 分，定期复核回撤与波动')
    }
    await button('wmApply').click()
    await button('saveWork').click()
    await dialog.locator('#nameEntry').fill(name)
    const [response] = await Promise.all([
      page.waitForResponse(r => r.request().method() === 'PUT' && r.url().startsWith(host + '/api/me/simulations/')),
      button('confirmName').click()
    ])
    const plan = await data(response)
    assert.equal(plan.name, name)
    assert.deepEqual(sorted(plan.ids), sorted(ids))
    ids.forEach((id, i) => {
      assert.equal(plan.reasons[id].role, roles[i])
      assert(plan.reasons[id].why.includes('复核回撤'))
    })
    await page.getByRole('heading', { name, exact: true }).first().waitFor()
    return plan
  }

  await page.addInitScript(({ host, token }) => {
    if (location.origin === host) sessionStorage.setItem('ra_token', token)
  }, { host, token: login.token })
  await open('watch')
  const nav=page.locator('[aria-label="二级导航"] button')
  assert.deepEqual(await nav.allTextContents(),['基金筛选','基金对比','团队基金池','构建组合','组合分析','提交因子分析','我的研究','公司与经理'])
  await nav.nth(7).click()
  await page.locator('[data-a="directoryTab"]').first().waitFor()
  await nav.first().click()
  await pick(ids[0]).waitFor()
  await button('detail', ids[0]).click()
  const fav = button('fav', ids[0])
  await fav.waitFor()
  if ((await fav.innerText()).includes('加自选')) await fav.click()
  await page.locator('[data-a="fav"][data-v="' + ids[0] + '"]').filter({ hasText: '已自选' }).first().waitFor()
  assert((await read('/api/me/watchlist')).some(x => x.type === 'FUND' && Number(x.id) === ids[0]))
  await open('draft')
  await selectFour()
  await pick(fifth.id).check()
  assert.deepEqual(sorted(await checked('data-pick')), sorted([...ids, fifth.id]))
  assert(await button('compareSel').isDisabled(), '选中第五只后，基金对比必须禁用')
  await pick(fifth.id).uncheck()
  assert(await button('compareSel').isEnabled())
  await button('buildSel').click()
  const draft = await save('未入池试算' + tag)
  await button('flowPublish').click()
  await dialog.locator('[data-a="flowConfirm"]').waitFor()
  assert.match(await dialog.innerText(), /未.*入池|未.*在池|待入池|先.*入池|正式入池|团队基金池/)
  assert(await button('flowConfirm').isDisabled(), '未入池自选不可提交')
  assert.equal((await read('/api/team')).pool.length, 0)
  assert.equal(submissions.length, 0)
  await dialog.locator('[data-a="close"]').first().click()
  console.log('PASS five picks, four-fund comparison limit, watchlist and blocked unapproved draft')

  await open('admit')
  await selectFour()
  await button('compareSel').click()
  for (const f of funds) {
    await button('flowAdmit', f.id).click()
    await dialog.waitFor()
    assert.match(await dialog.innerText(), new RegExp(f.code))
    await dialog.locator('#wmThesis').fill('同类评分 ' + f.evaluation.score + ' 分，纳入组合跟踪样本')
    await dialog.locator('#wmRisk').fill('关注同类排名、波动与回撤变化')
    const state = dialog.locator('#wmState')
    assert.equal(await state.inputValue(), f.evaluation.advice)
    if (f.evaluation.advice === '重点观察') {
      await state.selectOption('正式入池')
      await dialog.locator('#scReason').fill('通过准入检查，作为补充样本纳入，定期复核波动变化')
    }
    await button('wmSave', f.id).click()
    await dialog.waitFor({ state: 'hidden' })
  }
  const team = await read('/api/team')
  assert.deepEqual(sorted(team.pool.filter(f => f.state === '正式入池').map(f => f.fund)), sorted(ids))
  await button('flowTeam').click()
  await page.locator('[data-pool-pick]:checked').first().waitFor()
  assert.deepEqual(sorted(await checked('data-pool-pick')), sorted(ids))
  await nav.nth(3).click()
  assert.deepEqual(sorted(await checked('data-opt')), sorted(ids))
  await dialog.locator('[data-a="close"]').click()
  await button('wmBuild').click()
  await dialog.locator('[data-a="applyPicker"]').waitFor()
  assert.deepEqual(sorted(await checked('data-opt')), sorted(ids))
  await button('applyPicker').click()
  const plan = await save('团队优选交接' + tag)
  assert.notEqual(plan.key, draft.key)
  console.log('PASS comparison, four admissions, preselected pool, component picker and saved rationale')

  await nav.nth(5).click()
  await dialog.locator('[data-a="flowConfirm"]').waitFor()
  assert(await button('flowConfirm').isEnabled())
  assert.equal(submissions.length, 0, '核对之前不能提交')
  const [response] = await Promise.all([
    page.waitForResponse(r => r.request().method() === 'POST' && r.url() === host + '/quant-api/publish'),
    button('flowConfirm').click()
  ])
  const packet = await data(response)
  assert.equal(submissions.length, 1)
  assert.equal(submissions[0].key, plan.key)
  assert.equal(submissions[0].revision, plan.revision)
  const basket = packet.body.basket
  assert.equal(basket.source.portfolioId, plan.portfolioId)
  assert.equal(basket.source.revision, plan.revision)
  assert.deepEqual(basket.items.map(f => f.code).sort(), funds.map(f => f.code).sort())
  assert.equal(basket.items.reduce((n, f) => n + f.ppm, 0), 1000000)
  const next = dialog.locator('[data-a="analyze"][data-v="' + packet.digest + '"]')
  await next.waitFor()
  const stored = await read('/api/me/simulations')
  assert.equal(stored.find(p => p.key === draft.key).published, false)
  assert.equal(stored.find(p => p.key === plan.key).published, true)
  await next.click()
  await page.waitForURL(host + '/quant/workspace/researcher/research-handoff?source=' + packet.digest)
  await page.getByRole('button', { name: '预览配权' }).waitFor()
  await page.locator('.flow small').filter({ hasText: packet.digest.slice(0, 12) }).first().waitFor()
  assert.deepEqual(errors, [])
  console.log('PASS verified publication and exact version selected on the allocation page')
}

;(async () => {
  const browser = await chromium.launch({ executablePath: process.env.WM_CHROME || undefined })
  try {
    await run(await browser.newPage({ viewport: { width: 1440, height: 900 } }))
  } finally {
    await browser.close()
  }
})().catch(e => { console.error(e); process.exitCode = 1 })
