import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { scenarios, simulate, production, validWeights } from './dispatchSimulation.ts'
import type { Scene, Entry } from './dispatchSimulation.ts'

const examples: {scene: Scene, expected: {assignable:boolean, winner:number|null, entries:Entry[]}}[] =
  JSON.parse(readFileSync(new URL('../../../../backend/src/test/resources/dispatch-parity.json',import.meta.url),'utf8'))

test('All Lab presets match the shared Java parity scenarios', () => {
  assert.deepEqual(scenarios.map(s=>s.scene), examples.map(e=>e.scene))
  assert.ok(examples.length >= 8)
})
for (const [i, {scene,expected}] of examples.entries()) {
  test('Dispatch · ' + scenarios[i].name, () => {
    const result = simulate(scene)
    assert.equal(result.assignable, expected.assignable)
    assert.equal(result.winner, expected.winner)
    assert.equal(result.entries.length, expected.entries.length)
    for (const [j, {points, km, total, ...rest}] of result.entries.entries()) {
      const {points: p, km: k, total: t, ...remaining} = expected.entries[j]
      assert.deepEqual(rest, remaining)
      if (!p || !points) assert.deepEqual([points,km,total],[p,k,t])
      else for (const [a,b] of [[km,k],[total,t],[points.distance,p.distance],
        [points.completion,p.completion],[points.rating,p.rating],[points.acceptance,p.acceptance]]) {
        assert.ok(a!==null && b!==null && Math.abs(a-b)<1e-6)
      }
    }
  })
}

test('Nearest keeps history priority, exclusion and recheck; delivery point has no influence',()=>{
  assert.equal(simulate(scenarios[0].scene,'nearest').winner, 1)
  assert.equal(simulate(scenarios[0].scene).winner, 2)
  assert.equal(simulate(scenarios[1].scene).winner, 1)
  for (const i of [3,4,6,7]) assert.equal(simulate(scenarios[i].scene,'nearest').winner, 3)
  for (const {scene} of scenarios) assert.deepEqual(simulate({...scene,destination:{lat:0,lng:0}}), simulate(scene))
})

test('Custom weights reject invalid sums and cannot affect production defaults',()=>{
  const scene=scenarios[0].scene
  const invalid={...production,distance:51}
  assert.throws(()=>simulate(scene,invalid))
  assert.equal(validWeights({...production,distance:61,rating:-1}),false)
  assert.equal(simulate(scene,{distance:100,completion:0,acceptance:0,rating:0}).winner,1)
  assert.equal(simulate(scene).winner,2)
})

test('Age boundary and missing coordinates',()=>{
  const scene = scenarios[0].scene
  for (const patch of [{gpsAge:60.001},{lat:91},{lng:181},{lng:NaN},{gpsAge:null}]) {
    assert.equal(simulate({...scene,drivers:[{...scene.drivers[0],...patch}]}).winner, null)
  }
})
