import assert from 'node:assert/strict'
import { test } from 'node:test'
import { comboItemsText, comboNote, comboOriginalPrice, comboSaving } from './combo.ts'

const menu = {
  categories: [
    { items: [{ id: 1, price: 45000 }, { id: 2, price: 65000 }] },
    { items: [{ id: 7, price: 20000 }] },
  ],
} as never

test('lists combo items with quantities in the given order', () => {
  assert.equal(comboItemsText([{ name: 'Cơm sườn', quantity: 1 }, { name: 'Canh chua', quantity: 2 }]),
    '1x Cơm sườn, 2x Canh chua')
  assert.equal(comboItemsText([]), '')
})

test('avoids repeating generated ingredients but keeps merchant notes', () => {
  const items = [{ menuItemId: 1, name: 'Mì gà', quantity: 1 }, { menuItemId: 2, name: 'Trà đào', quantity: 2 }]
  assert.equal(comboNote({ items, description: 'Gồm 1 × Mì gà và 2 × Trà đào.' }), null)
  assert.equal(comboNote({ items, description: 'Dùng nóng.' }), 'Dùng nóng.')
})

test('sums the single-item prices across categories', () => {
  const combo = { items: [{ menuItemId: 1, name: 'A', quantity: 1 }, { menuItemId: 7, name: 'B', quantity: 2 }] }
  assert.equal(comboOriginalPrice(combo, menu), 85000)
})

test('returns null when an item is not on the public menu', () => {
  const combo = { items: [{ menuItemId: 1, name: 'A', quantity: 1 }, { menuItemId: 99, name: 'X', quantity: 1 }] }
  assert.equal(comboOriginalPrice(combo, menu), null)
})

test('saving is the difference to the single-item total, never negative', () => {
  const items = [{ menuItemId: 1, name: 'A', quantity: 1 }, { menuItemId: 7, name: 'B', quantity: 2 }]
  assert.equal(comboSaving({ items, price: 75000 }, menu), 10000)
  assert.equal(comboSaving({ items, price: 90000 }, menu), 0)
  assert.equal(comboSaving({ items: [{ menuItemId: 99, name: 'X', quantity: 1 }], price: 1000 }, menu), 0)
})
