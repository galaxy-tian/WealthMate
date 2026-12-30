// Read-only regression for an isolated "node start.mjs --test" instance.
// The first diagnosis is mocked. A single retry reaches the real research service.
const assert = require('node:assert/strict')
const path = require('node:path')
const { chromium } = require(process.env.WM_PLAYWRIGHT || 'playwright')
const host = 'http://127.0.0.1:5186'
const diagnosisURL = host + '/api/team/portfolio-diagnosis'
const diagnosis = req => req.method() === 'POST' && req.url() === diagnosisURL

async function data(response) {
  const url = new URL(response.url())
  assert.equal(url.origin, host)
  const reply = await response.json()
  assert(response.ok() && reply.success, url.pathname + ' HTTP ' + response.status() + ' ' + reply.message)
  return reply.data
}

async function shot(page, name, target) {
  if (!process.env.WM_SHOTS) return
  const dir = path.resolve(process.env.WM_SHOTS)
  const rel = path.relative(path.resolve(__dirname, '..'), dir)
  assert(path.isAbsolute(rel) || rel === '..' || rel.startsWith('..' + path.sep), 'WM_SHOTS 必须是项目目录外的文件夹')
  await target.scrollIntoViewIfNeeded()
  await page.screenshot({ path: path.join(dir, 'portfolio-' + name + '.png'), animations: 'disabled' })
}

// Independent reference using centered daily returns. The covariance denominators cancel in both ratios.
function reference(pair, days, weights = [50, 50]) {
  const centered = f => {
    const values = f.r.slice(-days).map(Number)
    assert.equal(values.length, days)
    const mean = values.reduce((a, b) => a + b, 0) / days
    return values.map(v => v - mean)
  }
  const dot = (x, y) => x.reduce((sum, v, i) => sum + v * y[i], 0)
  const [x, y] = pair.map(centered)
  const portfolio = x.map((v, i) => (v * weights[0] + y[i] * weights[1]) / 100)
  return {
    contribution: [x, y].map((r, i) => weights[i] * dot(r, portfolio) / dot(portfolio, portfolio)),
    correlation: dot(x, y) / Math.sqrt(dot(x, x) * dot(y, y))
  }
}

async function numberAt(locator, attr) {
  const raw = await locator.getAttribute('data-' + attr)
  assert(raw?.trim() && Number.isFinite(Number(raw)), '应显示有效数值 ' + attr)
  return Number(raw)
}

function closeTo(value, expected, tolerance, label) {
  assert(Math.abs(value - expected) <= tolerance, label + ' 预期 ' + expected + '，实际 ' + value)
}

async function run(page) {
  page.setDefaultTimeout(35000)
  const errors = [], attempts = [], writes = []
  page.on('pageerror', error => { errors.push(error.message); console.error(error.stack) })
  const session = await data(await page.request.post(host + '/api/auth/login', {
    maxRedirects: 0, data: { username: 'research', password: 'FundDemo@2026' }
  }))
  const headers = { Authorization: 'Bearer ' + session.token }
  const read = async url => data(await page.request.get(host + url, { headers, maxRedirects: 0 }))
  const market = await read('/fund-api/market')
  const pair = ['000083', '000191'].map(code => {
    const fund = market.funds.find(f => f.code === code)
    assert(fund, '行情缺少 ' + code)
    return fund
  })
  await page.addInitScript(({ token, host }) => {
    if (location.origin === host) sessionStorage.setItem('ra_token', token)
  }, { token: session.token, host })
  await page.route('**/*', async route => {
    const req = route.request()
    if (req.method() === 'GET' || req.method() === 'HEAD') return route.continue()
    if (diagnosis(req)) {
      attempts.push(req.postDataJSON())
      if (attempts.length === 1) {
        return route.fulfill({ status: 503, json: { success: false, code: 503, message: '诊断服务暂不可用，请重试' } })
      }
      if (attempts.length === 2) return route.continue()
    }
    writes.push(req.method() + ' ' + new URL(req.url()).pathname)
    return route.abort()
  })

  const mode = n => page.locator('[data-a="mode"][data-v="' + n + '"]')
  const range = days => page.locator('[data-a="range"][data-v="' + days + '"]')
  const risk = code => page.locator('[data-risk-code="' + code + '"][data-contribution]').first()
  const heatmap = page.locator('#pfHeatmap')
  const profile = page.locator('#pfProfile [data-profile-ready]')
  const cell = (i, j) => heatmap.locator('[data-pair="' + i + ',' + j + '"][data-correlation]').first()
  const ready = page.locator('[data-diagnosis-ready]')
  const failure = page.locator('[data-diagnosis-error]')
  const generate = page.locator('[data-a="pfDiagnose"]')
  async function open(funds) {
    const ids = funds.map(f => f.id).join(',')
    await page.goto(host + '/research.html?ids=' + ids + '#holding')
    await mode(2).waitFor()
    assert.deepEqual(await page.locator('[data-a="mode"]').allTextContents(),
      ['累计收益', '回撤走势', '风险分析', '因子画像'])
    await range(252).click()
    await mode(2).click()
    await heatmap.waitFor()
  }

  async function verifyRisk(days, weights) {
    assert.equal(await range(days).getAttribute('aria-pressed'), 'true')
    const expected = reference(pair, days, weights)
    const contributions = await Promise.all(pair.map(f => numberAt(risk(f.code), 'contribution')))
    contributions.forEach((value, i) => closeTo(value, expected.contribution[i], 0.0051, days + '日 ' + pair[i].code + ' 风险贡献'))
    closeTo(contributions[0] + contributions[1], 100, 0.011, '风险贡献合计')
    const rho = await numberAt(cell(0, 1), 'correlation')
    closeTo(rho, expected.correlation, 0.0001, days + '日收益相关系数')
    return rho
  }

  async function checkWidth() {
    await page.evaluate(() => document.fonts.ready.then(() => true))
    const overflow = await page.evaluate(() => document.documentElement.scrollWidth - innerWidth)
    assert(overflow <= 0, '窄屏页面出现横向溢出 ' + overflow + 'px')
  }

  await open(pair)
  const annual = await verifyRisk(252)
  await shot(page, 'risk-252', heatmap)
  await cell(1, 0).click()
  assert.equal(await cell(1, 0).getAttribute('aria-pressed'), 'true')
  const readout = await heatmap.locator('.pr-pair').innerText()
  assert(readout.includes(pair[1].name) && readout.includes(annual.toFixed(4)))
  await range(126).click()
  await verifyRisk(126)
  await range(63).click()
  const quarter = await verifyRisk(63)
  assert.notEqual(annual, quarter, '切换观测区间后应重算相关系数')
  await range(252).click()
  await verifyRisk(252)
  console.log('PASS 252, 126 and 63 observation risk contributions and correlation', { annual, quarter })

  assert.equal(attempts.length, 0, '未主动生成时不应请求诊断')
  await generate.click()
  await failure.waitFor()
  assert((await failure.innerText()).trim(), '诊断失败应显示提示')
  await verifyRisk(252)
  const [response] = await Promise.all([
    page.waitForResponse(r => diagnosis(r.request()), { timeout: 100000 }), generate.click()
  ])
  const result = await data(response)
  assert.equal(attempts.length, 2)
  assert.deepEqual(attempts[1], attempts[0], '重试应沿用相同的组合与观测区间')
  assert.deepEqual(attempts[1].ids, pair.map(f => f.id))
  assert.deepEqual(attempts[1].weights, [50, 50])
  assert.equal(attempts[1].period, 252)
  assert.equal(attempts[1].date, market.dates.at(-1))
  await ready.waitFor()
  await failure.waitFor({ state: 'hidden' })
  const normalize = s => s.replace(/\s+/g, '')
  const displayed = normalize(await ready.innerText())
  for (const key of ['summary', 'risk', 'review']) {
    assert(typeof result[key] === 'string' && result[key].trim(), '缺少诊断字段 ' + key)
    assert(displayed.includes(normalize(result[key])), '未显示对应诊断内容 ' + key)
  }
  await shot(page, 'diagnosis', ready)
  await range(63).click()
  assert(await ready.isHidden(), '区间改变后不能继续展示上一份诊断')
  assert.equal(attempts.length, 2)
  console.log('PASS failed diagnosis, live retry, matching evidence and period change')

  await range(252).click()
  await mode(3).click()
  await profile.waitFor()
  const day = await profile.getAttribute('data-profile-date')
  assert(day && day <= market.dates.at(-1), '画像日期不得晚于行情')
  const workspace = await read('/quant-api/factors/workspace')
  const factor = workspace.factors.find(f => f.code === 'MOMENTUM' && f.status === 'ACTIVE')
  assert(factor, '缺少在用的动量评分因子')
  const query = new URLSearchParams({ factorId: factor.id, startDate: day, endDate: day, page: 1, size: 500 })
  const values = await read('/quant-api/factors/' + factor.kind.toLowerCase() + '/value?' + query)
  const scores = pair.map(f => {
    const row = values.find(r => r.dataDate === day && r.fundCode === f.code)
    assert(row?.value != null && Number.isFinite(+row.value), day + ' 缺少动量值 ' + f.code)
    return +row.value
  })
  const momentum = profile.locator('[data-factor-code="MOMENTUM"]')
  const score = await numberAt(momentum, 'score')
  closeTo(score, (scores[0] + scores[1]) / 2, 0.0001, '动量加权评分')
  closeTo(await numberAt(momentum, 'coverage'), 100, 0.001, '动量覆盖率')
  await shot(page, 'profile', profile)
  console.log('PASS factor profile checked against both dated momentum values', { day, score })

  await page.setViewportSize({ width: 390, height: 844 })
  await checkWidth()
  await profile.locator('.pp-detail summary').click()
  assert.equal(await profile.locator('.pp-detail tbody tr').count(), pair.length)
  await checkWidth()
  await mode(2).click()
  await verifyRisk(252)
  await checkWidth()
  await shot(page, 'risk-mobile', heatmap)

  await page.setViewportSize({ width: 1280, height: 900 })
  await page.locator('.pf-views [data-a=weight]').click()
  await page.locator('#w0').fill('20')
  await page.locator('#w1').fill('80')
  await page.locator('[data-a=saveWeights]').click()
  await verifyRisk(252, [20, 80])
  assert(await ready.isHidden(), '权重调整后不能展示之前的诊断')
  await mode(3).click()
  await profile.waitFor()
  closeTo(await numberAt(momentum, 'score'), (scores[0] + 4*scores[1]) / 5, 0.0001, '调权后的加权评分')
  closeTo(await numberAt(momentum, 'equal-score'), score, 0.0001, '调权后的等权评分应稳定')
  await shot(page, 'profile-weighted', profile)
  console.log('PASS 20/80 risk and factor comparison after editing weights')
  await page.setViewportSize({ width: 390, height: 844 })
  const large = market.funds.slice(0, 68)
  assert(large.length > 5, '行情样本不足以验证大组合')
  await open(large)
  await checkWidth()
  await mode(3).click()
  await profile.waitFor()
  await profile.locator('.pp-detail summary').click()
  assert.equal(await profile.locator('.pp-detail tbody tr').count(), large.length, '成分不得被截为五只')
  await checkWidth()
  await page.setViewportSize({ width: 1440, height: 960 })
  await mode(2).click()
  await heatmap.waitFor()
  await shot(page, 'large-heatmap', heatmap)
  await page.locator('.pr-expand').click()
  assert.equal(await page.locator('[data-risk-code]:visible').count(), large.length)
  await cell(large.length - 1, 0).click()
  assert((await heatmap.locator('.pr-pair').innerText()).includes(large.at(-1).name))
  assert.equal(attempts.length, 2)
  assert.deepEqual(writes, [])
  assert.deepEqual(errors, [])
  console.log('PASS mobile risk, profile and large portfolio without writes', large.length)
}

;(async () => {
  const browser = await chromium.launch({ executablePath: process.env.WM_CHROME || undefined })
  try {
    await run(await browser.newPage({ viewport: { width: 1440, height: 960 }, serviceWorkers: 'block' }))
  } finally {
    await browser.close()
  }
})().catch(error => { console.error(error); process.exitCode = 1 })
