import assert from 'node:assert/strict'
import { test } from 'node:test'
import {
  MAX_COMBO_ITEMS,
  comboFormFromDTO,
  emptyComboForm,
  partsSingleTotal,
  setPartQuantity,
  toComboRequest,
  validateComboForm,
} from './comboForm.ts'

test('adds, updates and removes items by quantity', () => {
  let parts = setPartQuantity([], 5, 1)
  parts = setPartQuantity(parts, 7, 2)
  assert.deepEqual(parts, [{ menuItemId: 5, quantity: 1 }, { menuItemId: 7, quantity: 2 }])
  parts = setPartQuantity(parts, 5, 3)
  assert.deepEqual(parts, [{ menuItemId: 5, quantity: 3 }, { menuItemId: 7, quantity: 2 }])
  parts = setPartQuantity(parts, 7, 0)
  assert.deepEqual(parts, [{ menuItemId: 5, quantity: 3 }])
})

test('keeps quantities and item count within the backend limits', () => {
  assert.deepEqual(setPartQuantity([], 1, 99), [{ menuItemId: 1, quantity: 20 }])
  assert.deepEqual(setPartQuantity([], 1, -2), [])
  const full = Array.from({ length: MAX_COMBO_ITEMS }, (_, i) => ({ menuItemId: i + 1, quantity: 1 }))
  assert.equal(setPartQuantity(full, 999, 1).length, MAX_COMBO_ITEMS)
})

test('reports the first problem before saving', () => {
  const form = emptyComboForm()
  assert.equal(validateComboForm(form), 'Nhập tên combo')
  assert.equal(validateComboForm({ ...form, name: 'Combo trưa' }), 'Nhập giá combo lớn hơn 0')
  assert.equal(validateComboForm({ ...form, name: 'Combo trưa', price: 75000 }), 'Chọn ít nhất 1 món cho combo')
  assert.equal(validateComboForm({ ...form, name: 'Combo trưa', price: 75000, items: [{ menuItemId: 1, quantity: 1 }] }), null)
})

test('builds the request with trimmed text and nulls for blank fields', () => {
  const request = toComboRequest({
    name: '  Combo trưa ', description: '  ', price: 75000.4, imageUrl: '', isAvailable: false,
    items: [{ menuItemId: 1, quantity: 2 }],
  })
  assert.deepEqual(request, {
    name: 'Combo trưa', description: null, price: 75000, imageUrl: null, isAvailable: false,
    items: [{ menuItemId: 1, quantity: 2 }],
  })
})

test('edits an existing combo starting from its saved values', () => {
  const form = comboFormFromDTO({
    id: 3, name: 'Combo', description: null, price: 50000, imageUrl: null, enabled: false, isAvailable: false,
    items: [{ menuItemId: 4, name: 'Cơm', quantity: 1 }],
  })
  assert.equal(form.isAvailable, false)
  assert.equal(form.description, '')
  assert.deepEqual(form.items, [{ menuItemId: 4, quantity: 1 }])
})

test('sums single-item prices of the chosen items', () => {
  const prices: Record<number, number> = { 1: 45000, 2: 20000 }
  assert.equal(partsSingleTotal([{ menuItemId: 1, quantity: 1 }, { menuItemId: 2, quantity: 2 }], (id) => prices[id]), 85000)
})
