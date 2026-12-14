import { test } from 'node:test'
import assert from 'node:assert/strict'
import { minimum, selection, toggleOption } from './selection.ts'

const toppings = {
  name: 'Thêm phần', id: 3, sortOrder: 0, isRequired: false, minSelect: 0, maxSelect: 2,
  options: [
    { id: 7, name: 'Rau', extraPrice: 5000, sortOrder: 0, isAvailable: true },
    { id: 8, name: 'Trứng', extraPrice: 7000, sortOrder: 1, isAvailable: true },
    { id: 9, name: 'Món đã hết', extraPrice: 9000, sortOrder: 2, isAvailable: false },
  ],
}
const item = {
  id: 1, name: 'Cơm thịt kho', price: 40000, description: null, imageUrl: null, isAvailable: true,
  sortOrder: 0, optionGroups: [toppings],
}

test('optional extras multiply per portion and support independent toggles', () => {
  const both = toggleOption(toppings, toggleOption(toppings, [], 7), 8)
  assert.deepEqual(both, [7, 8])
  assert.deepEqual(toggleOption(toppings, both, 7), [8])
  assert.equal(selection(item, [], 1).total, 40000)
  assert.equal(selection(item, [7], 1).total, 45000)
  assert.equal(selection(item, [8], 1).total, 47000)
  assert.deepEqual(selection(item, both, 1), { total: 52000, error: null })
  assert.deepEqual(selection(item, both, 2), { total: 104000, error: null })
})

test('switching a required single option preserves choices in other groups', () => {
  const single = { ...toppings, isRequired: true, maxSelect: 1 }
  assert.equal(minimum(single), 1)
  assert.deepEqual(toggleOption(single, [5, 7], 8), [5, 8])
  assert.ok(selection({ ...item, optionGroups: [single] }, [], 1).error)
  assert.ok(selection({ ...item, optionGroups: [single] }, [7, 8], 1).error)
})

test('sold-out, missing and duplicate choices cannot be submitted', () => {
  assert.deepEqual(toggleOption(toppings, [7], 9), [7])
  for (const choices of [[7, 9], [321], [8, 8]]) assert.ok(selection(item, choices, 1).error)
})

test('quantity and option count respect the existing cart contract', () => {
  assert.equal(selection(item, [], 99).error, null)
  for (const n of [0, 100, 1.2]) assert.ok(selection(item, [], n).error)
  const full = Array.from({ length: 20 }, (_, index) => index + 100)
  assert.deepEqual(toggleOption(toppings, full, 8), full)
})
