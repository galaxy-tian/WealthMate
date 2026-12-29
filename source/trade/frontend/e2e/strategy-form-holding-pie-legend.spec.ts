import { expect, test, type Page } from '@playwright/test'
import { mkdir } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import {
  backendAvailable,
  collectBlockingConsoleErrors,
  expectAppReady,
  expectNoBlockingErrors,
  loginAsAdmin,
} from './helpers/auth'

const __filename = fileURLToPath(import.meta.url)
const __dirname = path.dirname(__filename)
const fixedScreenshotDir = path.resolve(__dirname, '../../wrong-interface/fixed')

let hasBackend = false

test.beforeAll(async ({ request }) => {
  hasBackend = await backendAvailable(request)
  await mkdir(fixedScreenshotDir, { recursive: true })
})

test.beforeEach(async () => {
  test.skip(!hasBackend, 'backend service is not available at http://localhost:18080')
})

test('编辑策略成分基金权重饼图不显示图例', async ({ page, request }) => {
  test.setTimeout(120_000)
  await page.setViewportSize({ width: 1600, height: 900 })
  await installCanvasTextProbe(page)
  const consoleErrors = collectBlockingConsoleErrors(page)

  try {
    await loginAsAdmin(page, request)
    await page.goto('/operation/strategies/77/edit', { waitUntil: 'domcontentloaded' })
    await expect(page).not.toHaveURL(/\/login/)
    await expectAppReady(page)
    await page.waitForLoadState('networkidle').catch(() => undefined)
    await expect.poll(async () => page.locator('.el-loading-mask').count()).toBe(0)
    await expect(page.getByText('成分基金权重')).toBeVisible()

    const allocationLegendTexts = await chartTexts(page, '大类资产配置')
    expect(allocationLegendTexts.join(' '), 'asset allocation pie should still render its legend').toMatch(/权益类|固收类|货币现金类|商品及另类|海外资产/)

    const holdingLegendTexts = (await chartTexts(page, '成分基金权重')).filter((item) => !/^\d+(?:\.\d+)?%$/.test(item))
    expect(holdingLegendTexts, 'holding weight pie legend should be removed').toEqual([])

    await page.screenshot({ path: path.join(fixedScreenshotDir, '31-编辑策略成分基金权重图例删除.png'), fullPage: true })
    await expectNoBlockingErrors(consoleErrors)
  } finally {
    consoleErrors.dispose()
  }
})

async function installCanvasTextProbe(page: Page) {
  await page.addInitScript(() => {
    const originalFillText = CanvasRenderingContext2D.prototype.fillText
    CanvasRenderingContext2D.prototype.fillText = function patchedFillText(text: string, x: number, y: number, maxWidth?: number) {
      const canvas = this.canvas as HTMLCanvasElement & { __paintedTexts?: Array<{ text: string; x: number; y: number }> }
      canvas.__paintedTexts ||= []
      canvas.__paintedTexts.push({ text: String(text).trim(), x: Number(x), y: Number(y) })
      return originalFillText.call(this, text, x, y, maxWidth as number)
    }
  })
}

async function chartTexts(page: Page, title: string) {
  await expect.poll(async () => page.evaluate((cardTitle) => {
    const card = Array.from(document.querySelectorAll('.chart-card')).find((item) => item.textContent?.includes(cardTitle))
    const canvas = card?.querySelector('canvas') as (HTMLCanvasElement & { __paintedTexts?: Array<{ text: string }> }) | null
    return (canvas?.__paintedTexts || []).map((item) => item.text).filter(Boolean).length
  }, title)).toBeGreaterThan(0)
  return page.evaluate((cardTitle) => {
    const card = Array.from(document.querySelectorAll('.chart-card')).find((item) => item.textContent?.includes(cardTitle))
    const canvas = card?.querySelector('canvas') as (HTMLCanvasElement & { __paintedTexts?: Array<{ text: string }> }) | null
    if (!canvas) return []
    return (canvas.__paintedTexts || [])
      .filter((item) => item.text)
      .map((item) => item.text)
  }, title)
}
