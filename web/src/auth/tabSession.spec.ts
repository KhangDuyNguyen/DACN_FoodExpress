import assert from 'node:assert/strict'
import { test } from 'node:test'
import { createTabSession } from './tabSession.ts'

function tabs() {
  const store = new Map<string, string>()
  const storage = {
    getItem: (k: string) => store.get(k) ?? null,
    setItem: (k: string, v: string) => { store.set(k, v) },
    removeItem: (k: string) => { store.delete(k) },
  }
  storage.setItem('token', 'a')
  return [createTabSession(storage), createTabSession(storage)]
}

test('a stale tab cannot adopt another identity or clear the new login', () => {
  const [a, b] = tabs()
  assert.ok(b.replace('b'))
  assert.equal(a.isCurrent(), false)
  assert.equal(a.owns('Bearer a'), false)
  assert.equal(a.owns('Bearer b'), false)
  assert.equal(a.replace(null), false)
  assert.ok(b.owns('Bearer b'))
})

test('late 401 from the previous session cannot clear a new login in the same tab', () => {
  const [a] = tabs()
  assert.ok(a.replace(null))
  assert.ok(a.owns(undefined))
  assert.ok(a.replace('b'))
  assert.equal(a.owns('Bearer a'), false)
  assert.equal(a.owns(undefined), false)
  assert.ok(a.owns('Bearer b'))
})

test('logout elsewhere invalidates the old tab before storage event delivery', () => {
  const [a, b] = tabs()
  assert.ok(b.replace(null))
  assert.equal(a.isCurrent(), false)
  assert.equal(a.replace('a'), false)
  assert.ok(b.owns(undefined))
})
