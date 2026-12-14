import { test } from 'node:test'
import assert from 'node:assert/strict'
import { existsSync } from 'node:fs'
import { restaurantArt } from './catalogArt.ts'

test('matches approved catalog assets independent of origin, query string and fragment', () => {
  for (const name of ['restaurant-16-demo-bep-viet', 'restaurant-17-demo-mi-com']) {
    const art = restaurantArt('https://example.invalid/catalog/' + name + '-logo.png?v=1#logo')
    assert.ok(art.banner?.endsWith(name + '-cover.webp'))
    assert.ok(existsSync('public' + art.banner))
    assert.ok(existsSync('public' + art.front))
  }
})

test('unmapped restaurants keep their own cover or logo, then use local placeholder', () => {
  assert.equal(restaurantArt('/logo.png', '/cover.webp').front, '/cover.webp')
  assert.equal(restaurantArt('/logo.png').front, '/logo.png')
  assert.ok(existsSync('public' + restaurantArt(null).front))
  assert.equal(restaurantArt(null).banner, null)
})
