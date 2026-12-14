import test from 'node:test'
import assert from 'node:assert/strict'
import { optionLimitsError } from './optionLimits.ts'

test('optional multiple toppings and single size are supported', () => {
  assert.equal(optionLimitsError(false, 0, 2, 2), null)
  assert.equal(optionLimitsError(true, 1, 1, 1), null)
  assert.equal(optionLimitsError(false, 0, 1, 0), null)
})

test('invalid limits and unsatisfiable choices are rejected', () => {
  assert.ok(optionLimitsError(false, 1, 1, 2))
  assert.ok(optionLimitsError(true, 1, 1, 0))
  assert.ok(optionLimitsError(true, 3, 2, 3))
  for (const count of [0, -1, 21, 1.5, NaN]) assert.ok(optionLimitsError(false, 0, count, 3))
})
