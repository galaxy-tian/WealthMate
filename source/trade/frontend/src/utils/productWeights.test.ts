import { expect, test } from 'vitest'
import { toPercentWeight, toRatioWeight, weightUnits } from './productWeights'

test('percentage input has an explicit unit at, below and above 1%', () => {
  expect([0.0001, 0.5, 1, 24, 100].map(toRatioWeight)).toEqual([0.000001, 0.005, 0.01, 0.24, 1])
  const weights = [1, 24, 25, 25, 25].map(toRatioWeight)
  expect(weights.reduce((a, b) => a + b)).toBe(1)
  expect(weights.map(toPercentWeight)).toEqual([1, 24, 25, 25, 25])
})

test('a six-decimal signal survives product copy edits without changing its weights', () => {
  const ratios = [0.212341, 0.187659, 0.3, 0.299999, 0.000001]
  const input = ratios.map(toPercentWeight)
  expect(input.map(toRatioWeight)).toEqual(ratios)
  expect(input.map(weightUnits).reduce((a, b) => a + b)).toBe(1_000_000)
})
