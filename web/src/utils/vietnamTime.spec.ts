import assert from 'node:assert/strict'
import { test } from 'node:test'
import { vietnamClock, vietnamTime, businessDay } from './vietnamTime.ts'

test('Vietnam wall clock, UTC and offset denote the same order', () => {
  for (const value of ['2026-12-14T15:31:32Z', '2026-12-14T22:31:32+07:00', '2026-12-14T22:31:32']) {
    assert.equal(vietnamClock(value), '22:31')
    assert.match(vietnamTime(value), /22:31:32/)
  }
})
test('business day boundary for revenue, including year rollover', () => {
  const now = new Date('2026-12-31T17:00:00Z')
  assert.equal(businessDay(0, now), '2027-01-01')
  assert.equal(businessDay(-1, now), '2026-12-31')
  assert.equal(vietnamClock(now.toISOString()), '00:00')
})
test('invalid ETA and missing times never become a device timestamp', () => {
  for (const value of [null, '2026-02-30T10:00:00', '2026-10-01T25:00', 'not a date']) {
    assert.equal(vietnamClock(value), null)
    assert.equal(vietnamTime(value), '—')
  }
})
