import { test } from 'node:test'
import assert from 'node:assert/strict'
import { existsSync, readFileSync } from 'node:fs'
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

test('V1 maps nine approved logos to nine storefronts without replacing covers', () => {
  const stores = JSON.parse(readFileSync('../tools/catalog/catalog.json', 'utf8'))
  const paths = new Set<string>()
  for (const store of stores) {
    for (const logo of [store.logo, 'https://example.invalid' + store.logo + '?x=1#photo']) {
      const { front, banner } = restaurantArt(logo)
      assert.equal(front, '/catalog/goal3/' + store.slug + '-front.webp')
      assert.equal(banner, store.cover)
      assert.equal(restaurantArt(logo, '/custom.webp').banner, '/custom.webp')
      for (const url of [front, store.logo, banner, ...store.items.map((i: {image: string}) => i.image),
        ...store.combos.map((c: {image: string}) => c.image)]) {
        assert.match(url, /^\/catalog\//)
        assert.ok(existsSync('public' + url), url)
        paths.add(url)
      }
    }
  }
  assert.equal(stores.length, 9)
  assert.equal(paths.size, 97)
})

test('similar filenames outside V1 catalog or unknown slugs do not select demo photos', () => {
  for (const url of ['/upload/bepviet-logo.png', '/catalog/goal3/unknown-logo.png']) {
    assert.equal(restaurantArt(url).front, url)
    assert.equal(restaurantArt(url).banner, null)
  }
})
