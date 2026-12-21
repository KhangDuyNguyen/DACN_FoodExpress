import test from 'node:test'
import assert from 'node:assert/strict'
import {gpsAge,displayTime} from './monitorTime.ts'

test('server wall time, fractional seconds and minute boundary',()=>{
  assert.equal(gpsAge('2026-12-12T23:59:00.001000','2026-12-13T00:00:00.001'),'1 phút 0 giây trước')
})
test('explicit offsets compare as instants',()=>{
  assert.equal(gpsAge('2026-12-13T01:01:00+07:00','2026-12-12T18:01:05Z'),'5 giây trước')
})
test('missing, invalid, mixed and future GPS',()=>{
  assert.equal(gpsAge(null,''),'Chưa có GPS')
  for(const value of ['bad','2026-02-31T00:00:00','2026-12-13T10:35:00Z','2026-12-13T10:37:00'])
    assert.equal(gpsAge(value,'2026-12-13T10:36:00'),'Chưa rõ thời điểm')
  assert.equal(displayTime('invalid'),'Chưa rõ thời điểm')
})
