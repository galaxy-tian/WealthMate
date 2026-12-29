// Transform only dated index rows supplied by the unified database.
// Never substitute a fund NAV calendar or generated intraday prices.
export function indexSeries(rows = []) {
  const groups = new Map()
  for (const row of rows) {
    if (!groups.has(row.code)) groups.set(row.code, [])
    groups.get(row.code).push(row)
  }
  return [...groups.values()].map(group => {
    const sample = group.slice().sort((a,b) => a.day.localeCompare(b.day))
    const end = sample.at(-1)
    const history = sample.map(row => Number(row.pointValue))
    const point = history.at(-1)
    const rate = history.length > 1 ? (point / history.at(-2) - 1) * 100 : null
    return { code:end.code, name:end.name, asOf:end.day, source:end.sourceName,
      point, rate, history, series:history.slice(-60),
      days:sample.map(row => row.day),
      turnover:sample.map(row => Number(row.turnover)) }
  })
}
