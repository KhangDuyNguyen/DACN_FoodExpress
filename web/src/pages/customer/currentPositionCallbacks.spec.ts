import assert from 'node:assert/strict'
import { test } from 'node:test'
import { currentPositionCallbacks } from './currentPositionCallbacks.ts'

for (const change of ['none', 'cancel', 'switch']) {
  test('address GPS callbacks after ' + change, () => {
    for (const outcome of ['success', 'failure'] as const) {
      const lookup = new AbortController()
      let active = true
      const seen: string[] = []
      const callbacks = currentPositionCallbacks(
        lookup.signal, () => active, () => seen.push('success'), () => seen.push('failure'),
      )
      if (change === 'cancel') lookup.abort()
      if (change === 'switch') active = false
      if (outcome === 'success') callbacks.success({} as GeolocationPosition)
      else callbacks.failure({} as GeolocationPositionError)
      assert.deepEqual(seen, change === 'none' ? [outcome] : [])
    }
  })
}
