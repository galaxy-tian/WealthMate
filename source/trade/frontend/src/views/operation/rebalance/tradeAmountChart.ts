import type { EChartsOption } from 'echarts'
import type { ComparisonItem, NumericValue, RebalanceTaskDetail, RebalanceTaskItem } from '@/types/rebalanceMonitor'
import { cleanText, formatMoney, normalizeRatio } from '@/utils/format'

function numeric(value?: NumericValue) {
  if (value == null || String(value).trim() === '' || !Number.isFinite(Number(value))) return null
  return Number(value)
}

// 零是有效建议。旧任务可能只提供 estimateAmount，不能用它覆盖已明确的零金额。
export function suggestedAmount(item: RebalanceTaskItem) {
  if ((item.adjustmentDirection || item.tradeDirection) === 'HOLD') return 0
  return numeric(item.adjustmentAmount) ?? numeric(item.estimateAmount)
}

function marketValue(value: NumericValue | undefined, weight: NumericValue | undefined, total: number | null) {
  const ratio = numeric(weight)
  return numeric(value) ?? (total != null && ratio != null ? total * normalizeRatio(ratio) / 100 : null)
}

// 单户方案在交割前没有调仓后快照。使用任务明细作当前与目标对照，不推测成交结果。
export function weightComparisonRows(task?: RebalanceTaskDetail): (ComparisonItem & { targetMarketValue?: NumericValue })[] {
  if (task?.comparisons?.length) return task.comparisons
  const total = numeric(task?.totalAsset)
  return (task?.details || []).map(item => {
    const beforeWeight = item.currentWeight ?? item.oldWeight
    const targetWeight = item.targetWeight ?? item.newWeight
    return {
      fundId: item.fundId, fundName: item.fundName || item.fundCode || `基金 ${item.fundId}`,
      beforeWeight, targetWeight,
      beforeMarketValue: marketValue(item.currentMarketValue, beforeWeight, total),
      targetMarketValue: marketValue(item.targetMarketValue, targetWeight, total),
    }
  })
}

export function tradeAmountRows(task: RebalanceTaskDetail) {
  const snapshots = new Map(task.comparisons?.map(row => [row.fundId, row]))
  const total = numeric(task.totalAsset)
  return (task.details || []).map(item => {
    const snapshot = snapshots.get(item.fundId)
    const direction = item.adjustmentDirection || item.tradeDirection
    const amount = suggestedAmount(item)
    const currentValue = marketValue(item.currentMarketValue ?? snapshot?.beforeMarketValue,
      item.currentWeight ?? item.oldWeight ?? snapshot?.beforeWeight, total)
    const targetValue = marketValue(item.targetMarketValue, item.targetWeight ?? item.newWeight ?? snapshot?.targetWeight, total)
    return {
      ...(direction === 'MIXED' ? { mixed: true } : {}),
      name: cleanText(item.fundName || snapshot?.fundName) || item.fundCode || `基金 ${item.fundId}`,
      amount: amount == null ? null : direction === 'SELL' && amount !== 0 ? -Math.abs(amount) : amount,
      // 目标差额不代表实际买卖，尤其不能把因交易门槛而保持的基金改成买入或卖出。
      gap: currentValue == null || targetValue == null ? null : Math.round((targetValue - currentValue) * 100) / 100,
    }
  })
}

export function tradeAmountChart(task?: RebalanceTaskDetail): EChartsOption {
  if (!task) return {}
  let rows = tradeAmountRows(task)
  if (!rows.some(row => row.amount != null)) {
    const totals = [numeric(task.estimatedBuyAmount), numeric(task.estimatedSellAmount)]
    if (totals.every(value => value == null)) return {}
    rows = [
      { mixed: false, name: '预计买入', amount: totals[0], gap: null },
      { mixed: false, name: '预计卖出', amount: totals[1] ? -Math.abs(totals[1]) : totals[1], gap: null },
    ]
  }
  const zero = rows.every(row => row.amount === 0)
  const showGaps = zero && rows.some(row => row.gap != null && row.gap !== 0)
  const labels = rows.map(row => row.name)
  const options: EChartsOption = {
    tooltip: { trigger: 'axis', confine: true, axisPointer: { type: 'shadow' },
      valueFormatter: value => value == null ? '—' : `${formatMoney(Number(value))} 元` },
    legend: { top: 0, itemHeight: 10, itemWidth: 16, selectedMode: false },
    grid: { left: 6, right: 34, top: 44, bottom: 8, containLabel: true },
    xAxis: { type: 'value', ...(zero && !showGaps ? { min: -1, max: 1, show: false } : {}), splitNumber: 4, splitLine: { lineStyle: { color: '#edf2fa' } },
      axisLabel: { color: '#64748b', hideOverlap: true, formatter: (n: number) => Math.abs(n) >= 10000 ? `${n / 10000}万` : String(n) } },
    yAxis: { type: 'category', data: labels, inverse: true, axisLine: { show: false }, axisTick: { show: false },
      axisLabel: { color: '#435571', width: 116, overflow: 'truncate', margin: 12 } },
  }
  if (zero) {
    options.series = [
      { name: '建议交易 0.00 元', type: 'line', data: rows.map(() => 0), symbol: 'circle', symbolSize: 9,
        showAllSymbol: true, itemStyle: { color: '#215fcb', borderWidth: 2, borderColor: '#fff' },
        lineStyle: { width: 2, color: '#215fcb' }, label: { show: !showGaps, position: 'right', formatter: '0.00' } },
    ]
    if (showGaps) options.series.push({
      name: '目标配置差额（元）', type: 'bar', barMaxWidth: 20, itemStyle: { color: '#88c8ef', borderRadius: 4 },
      data: rows.map(row => row.gap ?? '-'),
    })
  } else {
    options.series = [{ name: '建议交易金额（元）', type: 'bar', barMaxWidth: 22,
      data: rows.map(({ amount, mixed }) => amount == null ? '-' : {
        value: amount,
        itemStyle: { color: mixed ? '#6c6a9b' : amount < 0 ? '#139e87' : '#417cef', borderRadius: amount < 0 ? [4, 0, 0, 4] : [0, 4, 4, 0] },
        label: { show: true, position: amount < 0 ? 'left' : 'right', formatter: mixed ? '双向' : amount < 0 ? '卖出' : amount > 0 ? '买入' : '保持' },
      }),
    }]
  }
  return options
}
