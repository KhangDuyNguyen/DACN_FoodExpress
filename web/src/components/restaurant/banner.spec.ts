import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { AUTOPLAY_MS, bannerSlides, nextSlide, swipeStep } from './banner.ts'

test('Promo artwork and destination order match the Customer apps', () => {
  const slides = bannerSlides(314)
  assert.deepEqual(slides.map(s => s.id), ['delivery', 'combo', 'voucher', 'tracking'])
  assert.deepEqual(slides.map(s => s.to), [undefined, '/restaurants/314#combos', '/cart', '/orders'])
  for (const slide of slides) {
    assert.doesNotMatch(slide.title + slide.caption, /freeship|miễn phí|%|\d/i)
    for (const variant of ['', '-mobile']) {
      const bytes = readFileSync(new URL('../../../public/promos/v1/' + slide.id + variant + '.webp', import.meta.url))
      assert.equal(bytes.toString('ascii', 8, 12), 'WEBP')
      assert.ok(bytes.length < 160_000)
    }
  }
})

test('No unverified combo offer or stale target when no qualifying shop is found', () => {
  const slide = bannerSlides()[1]
  assert.doesNotMatch(slide.title, /tiết kiệm/i)
  assert.equal(slide.to, undefined)
  assert.equal(slide.action, 'Khám phá quán')
})

test('Promo carousel cycles every 12s and ignores small or vertical gestures', () => {
  assert.equal(AUTOPLAY_MS, 12_000)
  assert.equal(nextSlide(3, swipeStep(-60, 12), 4), 0)
  assert.equal(nextSlide(0, swipeStep(60, 12), 4), 3)
  assert.equal(swipeStep(-50, 53), 0)
  assert.equal(swipeStep(15, 1), 0)
})
