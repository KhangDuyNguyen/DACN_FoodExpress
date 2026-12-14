import { test } from 'node:test'
import assert from 'node:assert/strict'
import type { MenuDTO } from '../../api/restaurants'
import { discoveryRows } from './discovery.ts'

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
