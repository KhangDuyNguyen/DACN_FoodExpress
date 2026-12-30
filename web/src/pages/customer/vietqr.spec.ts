import assert from 'node:assert/strict'
import { test } from 'node:test'
import { formatCountdown, orderDestination, secondsLeft } from './vietqr.ts'

test('a VietQR order opens the QR page first, not the success page', () => {
  assert.equal(orderDestination({ id: 12, paymentMethod: 'VIETQR' }), '/orders/12/vietqr')
  assert.equal(orderDestination({ id: 12, paymentMethod: 'COD' }), '/orders/12/success')
})

test('counts down between two answers from the server and stops at zero', () => {
  const answeredAt = 1_766_800_000_000
  assert.equal(secondsLeft(900, answeredAt, answeredAt), 900)
  assert.equal(secondsLeft(900, answeredAt, answeredAt + 28_000), 872)
  assert.equal(secondsLeft(5, answeredAt, answeredAt + 60_000), 0)
  // Dong ho tren trang cham hon cau tra loi vai phan muoi giay: khong duoc hien 15:01
  assert.equal(secondsLeft(900, answeredAt, answeredAt - 300), 900)
})

test('shows minutes and two-digit seconds', () => {
  assert.equal(formatCountdown(900), '15:00')
  assert.equal(formatCountdown(65), '1:05')
  assert.equal(formatCountdown(0), '0:00')
})
