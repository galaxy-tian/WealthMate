// Product forms display percentages with four decimals. DTOs store ratios to six decimals.
export function toPercentWeight(ratio: number | null | undefined) {
  return Number((Number(ratio ?? 0) * 100).toFixed(4))
}

export function toRatioWeight(percent: number) {
  return Number((percent / 100).toFixed(6))
}

export function weightUnits(percent: number) {
  return Math.round(percent * 10000)
}
