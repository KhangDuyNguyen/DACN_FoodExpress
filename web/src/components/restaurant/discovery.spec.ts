import { test } from 'node:test'
import assert from 'node:assert/strict'
import type { MenuDTO } from '../../api/restaurants'
import { discoveryRows, dishScope, scopedRecommendations } from './discovery.ts'

const shops = [1, 2, 3].map(id => ({ id, name: 'Quán ' + id, openStatus: 'OPEN' as const }))
function menu(restaurantId: number, ids: number[]): MenuDTO {
  return {
    restaurantId, categories: [{
      name: 'Thực đơn', id: 1, sortOrder: 1,
      items: ids.map(id => ({
        id, name: 'Món ' + id, price: 20000, imageUrl: null, description: null,
        isAvailable: id !== 0, sortOrder: 1, optionGroups: [],
      })),
    }],
  }
}

test('Discovery mixes two menus without fabricating recommendation or score', () => {
  const first = menu(1, [10,11,12])
  Object.assign(first.categories[0].items[0], { reason: 'Bán chạy', score: 1 })
  const rows = discoveryRows(shops, [first, menu(2, [20,21])])
  assert.deepEqual(rows.map(x => x.id), [10,20,11,21,12])
  assert.equal(rows[1].restaurantName, shops[1].name)
  assert.ok(rows.every(x => !('reason' in x) && !('score' in x)))
})

test('Discovery keeps earlier cards when more menus arrive and skips unavailable or duplicate items', () => {
  const menus = [menu(1, [10,0,11]), menu(2, [20,20])]
  const first = discoveryRows(shops, menus)
  const more = discoveryRows(shops, [...menus, menu(3, [30,31])])
  assert.deepEqual(more.slice(0, first.length), first)
  assert.deepEqual(more.map(x => x.id), [10,20,11,30,31])
})

test('Discovery rejects stale menu IDs, closed restaurants and missing responses', () => {
  const closed = { ...shops[1], openStatus: 'TEMP_CLOSED' as const }
  assert.deepEqual(discoveryRows([shops[0],closed,shops[2]], [menu(2, [10]), menu(2,[20]), undefined]), [])
})

const cuisines = ['Món Việt', 'Nướng', 'Lẩu', 'Đồ Ăn Nhanh', 'Món Hàn', 'Món Nhật', 'Tráng Miệng', 'Đồ Uống']
const catalog = [...cuisines, 'Món Việt'].map((name, index) => ({
  id: index + 10, name: 'Quán ' + name, cuisine: name, openStatus: 'OPEN' as const,
}))
const ranked = catalog.map(({ id, name }) => ({
  restaurantId: id, restaurantName: name, name: 'Món ' + id, score: id / 100,
})).reverse()

for (const [index, cuisine] of cuisines.entries()) {
  test('recommendations and discovery respect server results for ' + cuisine, () => {
    const page = catalog.filter(s => s.cuisine === cuisine)
    const scope = dishScope(page, '', index + 1)
    const recommendations = scopedRecommendations(ranked, scope)
    const rows = discoveryRows(page, page.map(s => menu(s.id, [s.id])))
    assert.deepEqual(recommendations.map(x => x.restaurantId), page.map(s => s.id).reverse())
    assert.deepEqual(rows.map(x => x.restaurantId), page.map(s => s.id))
    assert.equal(recommendations[0], ranked.find(x => x.restaurantId === recommendations[0].restaurantId))
  })
}

test('All keeps global ranking, empty category and missing suggestions have no fallback', () => {
  assert.equal(scopedRecommendations(ranked, dishScope(catalog, '')), ranked)
  assert.deepEqual(scopedRecommendations(ranked, dishScope([], '', 4)), [])
  assert.deepEqual(scopedRecommendations(ranked, dishScope(shops, '', 4)), [])
  assert.deepEqual(discoveryRows([], [menu(1, [2])]), [])
})

test('combined keyword and cuisine match dishes or shop names without accents', () => {
  const page = [{ ...shops[0], name: 'Bếp Việt' }]
  const data = menu(1, [11, 12])
  data.categories[0].items[0].name = 'Cơm đậu hũ'
  const suggestions = data.categories[0].items.map(item => ({
    ...item, restaurantId: 1, restaurantName: page[0].name,
  }))
  suggestions.push({ ...suggestions[0], restaurantId: 2, id: 13 })
  for (const [keyword, ids] of [['COM dau', [11]], ['bếp viet', [11,12]], ['burger', []]] as const) {
    assert.deepEqual(discoveryRows(page, [data], keyword).map(x => x.id), ids)
    assert.deepEqual(scopedRecommendations(suggestions, dishScope(page, keyword, 1)).map(x => x.id), ids)
  }
})

test('load more keeps only current shops and search even when another menu arrives late', () => {
  const page = shops.slice(0, 2)
  const first = menu(1, Array.from({ length: 13 }, (_, i) => 100 + i))
  const stale = menu(3, [131])
  const current = menu(2, [140, 211])
  const rows = discoveryRows(page, [first, stale], 'mon 1')
  assert.equal(rows.length, 13)
  const more = discoveryRows(page, [first, current], 'mon 1')
  assert.equal(more.length, 14)
  assert.ok(more.every(row => row.restaurantId !== 3 && row.id !== 211))
  assert.deepEqual(discoveryRows([shops[2]], [current], 'mon 1'), [])
})

test('rapid switches never reuse a previous scope when a stale response resolves', () => {
  const [a,b] = catalog
  const oldScope = dishScope([a], '', 1)
  const currentScope = dishScope([b], '', 2)
  const late = scopedRecommendations(ranked, oldScope)
  assert.deepEqual(scopedRecommendations(late, currentScope), [])
  assert.deepEqual(discoveryRows([b], [menu(a.id, [1])]), [])
  assert.equal(scopedRecommendations(ranked, currentScope)[0].restaurantId, b.id)
  assert.equal(scopedRecommendations(ranked, dishScope(catalog, '')), ranked)
})
