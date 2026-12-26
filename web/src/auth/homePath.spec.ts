import assert from 'node:assert/strict'
import { test } from 'node:test'
import { homePathForRole, safeRedirect, loginDestination } from './homePath.ts'

test('sends each role to its own home page after login', () => {
  assert.equal(homePathForRole('ADMIN'), '/admin')
  assert.equal(homePathForRole('MERCHANT'), '/merchant')
  assert.equal(homePathForRole('CUSTOMER'), '/')
  assert.equal(homePathForRole('DRIVER'), '/')
})

test('keeps internal paths including query and hash', () => {
  assert.equal(safeRedirect('/checkout'), '/checkout')
  assert.equal(safeRedirect('/orders/12?tab=tracking#map'), '/orders/12?tab=tracking#map')
  assert.equal(safeRedirect('/restaurants?q=cơm tấm'), '/restaurants?q=cơm tấm')
})

test('returns null when there is no redirect', () => {
  assert.equal(safeRedirect(null), null)
  assert.equal(safeRedirect(''), null)
})

test('rejects absolute URLs, other schemes and protocol-relative URLs', () => {
  assert.equal(safeRedirect('https://evil.com'), null)
  assert.equal(safeRedirect('javascript:alert(1)'), null)
  assert.equal(safeRedirect('evil.com/login'), null)
  assert.equal(safeRedirect('//evil.com'), null)
  assert.equal(safeRedirect('//evil.com/login'), null)
})

test('rejects paths that browsers normalize into //evil.com', () => {
  // URL parser treats "\" as "/" and strips tab/newline, so these leave the site
  assert.equal(safeRedirect('/\\evil.com'), null)
  assert.equal(safeRedirect('/\t/evil.com'), null)
  assert.equal(safeRedirect('/\n/evil.com'), null)
})

test('return only to authorized internal destinations', () => {
  for (const path of ['/login','/merchant/orders','/admin','//example.org','/checkout/../admin','/%2f%2fexample.org','/admin?next=/checkout']) {
    assert.equal(loginDestination('CUSTOMER',path), '/')
  }
  assert.equal(loginDestination('CUSTOMER','/checkout?a=1'), '/checkout?a=1')
  assert.equal(loginDestination('CUSTOMER','/orders/12/vietqr'), '/orders/12/vietqr')
  assert.equal(loginDestination('ADMIN','/admin/driver-monitoring'), '/admin/driver-monitoring')
  assert.equal(loginDestination('MERCHANT','/merchant/orders'), '/merchant/orders')
  assert.equal(loginDestination('MERCHANT','/checkout'), '/merchant')
  assert.equal(loginDestination('ADMIN','/merchant'), '/admin')
  assert.equal(loginDestination('DRIVER','/admin'), '/')
})
