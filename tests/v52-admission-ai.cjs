// Run against a fresh local --test instance, before v52-research-flow.cjs.
// Only the second AI call goes through. All pool writes are intercepted, including explicit confirmation.
const assert = require('node:assert/strict')
const path = require('node:path')
const { chromium } = require(process.env.WM_PLAYWRIGHT || 'playwright')
const host = 'http://127.0.0.1:5186'
const aiURL = host + '/api/team/admission-ai'
const poolURL = host + '/api/team/pool'
const isAI = request => request.method() === 'POST' && request.url() === aiURL

async function data(response) {
  const url = new URL(response.url())
  assert.equal(url.origin, host)
  const result = await response.json()
  assert(response.ok() && result.success, url.pathname + ' HTTP ' + response.status() + ' ' + result.message)
  return result.data
}

async function shot(page, target, name) {
  if (!process.env.WM_SHOTS) return
  const dir = path.resolve(process.env.WM_SHOTS)
  const rel = path.relative(path.resolve(__dirname, '..'), dir)
  assert(path.isAbsolute(rel) || rel === '..' || rel.startsWith('..' + path.sep), 'WM_SHOTS 请选择项目之外的目录')
  await target.scrollIntoViewIfNeeded()
  await page.screenshot({ path: path.join(dir, 'admission-ai-' + name + '.png'), animations: 'disabled' })
}

async function run(page) {
  page.setDefaultTimeout(35000)
  const errors = [], writes = [], attempts = []
  page.on('pageerror', error => errors.push(error.message))
  const session = await data(await page.request.post(host + '/api/auth/login', {
    maxRedirects: 0, data: { username: 'research', password: 'FundDemo@2026' }
  }))
  const headers = { Authorization: 'Bearer ' + session.token }
  const read = async url => data(await page.request.get(host + url, { headers, maxRedirects: 0 }))
  const team = await read('/api/team')
  assert.equal(team.pool.length, 0, '请使用团队基金池为空的独立 --test 库')
  const { funds } = await read('/fund-api/market')
  const eligible = funds.filter(f => team.scores[f.id]?.rank && !team.scores[f.id].errors.length)
  const fund = eligible.find(f => f.code === '000011') ||
    eligible.find(f => team.scores[f.id].advice === '正式入池') || eligible[0]
  assert(fund, '缺少通过入池评估的基金')
  const score = team.scores[fund.id]

  let release
  const delayed = new Promise(resolve => { release = resolve })
  await page.route('**/api/team/**', async route => {
    const req = route.request()
    if (req.method() === 'GET') return route.continue()
    if (isAI(req)) {
      attempts.push(req.postDataJSON())
      if (attempts.length === 1) {
        await delayed
        return route.fulfill({ status: 503, json: { success: false, code: 503, message: '分析服务暂不可用，请重试' } })
      }
      if (attempts.length === 2) return route.continue()
      return route.abort()
    }
    writes.push({ url: req.url(), method: req.method(), body: req.postDataJSON() })
    // Always block real writes, even if a regression submits before confirmation.
    return route.fulfill({ status: 200, json: { success: true, data: fund.id } })
  })
  await page.addInitScript(({ host, token }) => {
    if (location.origin === host) sessionStorage.setItem('ra_token', token)
  }, { host, token: session.token })
  await page.goto(host + '/research.html#picks')
  await page.locator('#scQ').fill(fund.code)
  const row = page.locator('#scRows tr').filter({ hasText: fund.code }).first()
  await Promise.all([page.waitForRequest(isAI),row.getByRole('button', { name: '查看依据' }).click()])
  const dialog = page.locator('dialog[open]')
  await dialog.locator('[data-a="wmEdit"][data-v="' + fund.id + '"]').click()
  const generate = dialog.locator('[data-ai-generate]')
  const output = dialog.locator('[data-ai-output]')
  const error = dialog.locator('[data-ai-error]')
  await generate.waitFor()
  assert.equal(attempts.length, 1, '打开评估后应自动分析一次，转到入池表单复用同一评估')
  const field = id => dialog.locator('#' + id)
  const state = score.advice === '正式入池' ? '重点观察' : '正式入池'
  await field('wmState').selectOption(state)
  await field('scReason').fill('人工复核同类排名和回撤后，调整研究状态并缩短复评周期。')
  await field('wmThesis').fill('保留手写的入池依据，跟踪同类表现和波动变化。')
  await field('wmCycle').fill('35')
  const snapshot = async () => Object.fromEntries(await Promise.all(
    ['wmState', 'wmThesis', 'wmRisk', 'wmCycle', 'wmDue', 'scReason'].map(async id => [id, await field(id).inputValue()])
  ))
  const manual = await snapshot()
  const grade = await dialog.locator('.sc-grade').innerText()
  assert(grade.includes(String(score.score)))
  async function verifyForm(expected) {
    assert.deepEqual(await snapshot(), expected, '人工判断与表单内容应保持不变')
    assert.equal(await dialog.locator('.sc-grade').innerText(), grade, 'AI 不得修改规则评估')
    assert.equal(writes.length, 0, '点击确认前不能提交入池请求')
  }

  try {
    assert(await generate.isDisabled(), '生成中必须防止重复请求')
    await verifyForm(manual)
    await shot(page, generate, 'loading')
  } finally {
    release()
  }
  await error.waitFor()
  assert.match(await error.innerText(), /分析服务暂不可用/)
  assert.match(await generate.innerText(), /重试/)
  await verifyForm(manual)
  await shot(page, error, 'error')
  console.log('PASS delayed failure, retry control, manual values and rule assessment preserved')

  const [response] = await Promise.all([
    page.waitForResponse(r => isAI(r.request()), { timeout: 95000 }), generate.click()
  ])
  const result = await data(response)
  assert.equal(attempts.length, 2)
  assert.deepEqual(attempts[0], attempts[1])
  assert.deepEqual(attempts[1], {
    fund: fund.id, version: score.version, date: score.date, score: score.score, rank: score.rank
  })
  await output.waitFor()
  await error.waitFor({ state: 'hidden' })
  const normalize = s => s.replace(/\s+/g, '')
  const visible = normalize(await output.innerText())
  assert(result.model)
  assert.doesNotMatch(await dialog.innerText(),/本地\s*AI|本地模型|生成 AI 解读|deepseek-r1/i)
  for (const title of ['研究解读','风险分析','入池建议'])assert((await dialog.innerText()).includes(title))
  for (const key of ['research', 'risk', 'advice']) {
    assert(typeof result[key] === 'string' && result[key].trim(), '缺少 AI 返回字段 ' + key)
    assert(visible.includes(normalize(result[key])), '界面未完整展示 ' + key)
  }
  await verifyForm(manual)
  await shot(page, output, 'result')
  assert.equal((await read('/api/team')).pool.length, 0)
  console.log('PASS live AI retry, research, risk, advice and model for ' + fund.code)

  await dialog.locator('[data-ai-apply]').click()
  const fits = result.risk.length <= await field('wmRisk').evaluate(input => input.maxLength)
  const expected = { ...manual, wmRisk: fits ? result.risk.replace(/\r\n?/g, '\n') : manual.wmRisk }
  await verifyForm(expected)
  const [confirmation] = await Promise.all([
    page.waitForResponse(r => r.url() === poolURL && r.request().method() === 'POST'),
    dialog.locator('[data-a="wmSave"]').click()
  ])
  assert(confirmation.ok())
  await dialog.waitFor({ state: 'hidden' })
  assert.equal(writes.length, 1)
  assert.equal(writes[0].url, poolURL)
  assert.equal(writes[0].method, 'POST')
  const saved = writes[0].body
  assert.equal(saved.fund, fund.id)
  assert.equal(saved.state, state)
  assert.equal(saved.thesis, manual.wmThesis)
  assert.equal(saved.judgment, manual.scReason)
  assert.equal(saved.risk, expected.wmRisk.trim())
  assert.equal(saved.cycle, Number(manual.wmCycle))
  assert.equal(saved.due, manual.wmDue)
  assert.deepEqual(saved.evaluated, score)
  assert.equal((await read('/api/team')).pool.length, 0)
  assert.deepEqual(errors, [])
  console.log('PASS explicit draft citation and intercepted confirmation, no real admission')
}

;(async () => {
  const browser = await chromium.launch({ executablePath: process.env.WM_CHROME || undefined })
  try {
    await run(await browser.newPage({ viewport: { width: 1440, height: 960 }, serviceWorkers: 'block' }))
  } finally {
    await browser.close()
  }
})().catch(error => { console.error(error); process.exitCode = 1 })
