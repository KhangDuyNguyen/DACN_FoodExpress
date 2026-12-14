import assert from 'node:assert/strict'
import { test } from 'node:test'
import type { OrderEta } from '../../api/orders'
import { describeOrderEta, previewEtaText } from './orderEta.ts'

const label = 'Mô hình hồi quy Ridge học từ 1998 đơn đã giao, sai số trung bình khoảng 6 phút'
// Giong JSON that cua GET /api/orders/4110/eta (backend chay tren may local)
const active: OrderEta = {
  orderId: 4110,
  status: 'PLACED',
  active: true,
  estimatedDeliveryAt: '2026-12-09T11:14:50',
  estimatedMinutes: 32,
  lowMinutes: 26,
  highMinutes: 38,
  remainingMinutes: 32,
  late: false,
  actualMinutes: null,
  method: 'RIDGE',
  methodLabel: label,
}
const delivered: OrderEta = { ...active, status: 'DELIVERED', active: false, remainingMinutes: null }

test('checkout shows the predicted range', () => {
  assert.equal(previewEtaText({ estimatedMinutes: 32, estimatedMinutesLow: 26, estimatedMinutesHigh: 38 }), '26–38 phút')
})

test('checkout shows nothing when the server sent no estimate', () => {
  assert.equal(previewEtaText({}), null) // backend cu chua co truong nay
  assert.equal(previewEtaText({ estimatedMinutes: null, estimatedMinutesLow: null, estimatedMinutesHigh: null }), null)
})

test('active order shows the delivery clock time and minutes left', () => {
  assert.deepEqual(describeOrderEta(active), {
    tone: 'normal',
    headline: 'Dự kiến giao lúc 11:14',
    detail: 'Còn khoảng 32 phút (dự đoán 26–38 phút từ lúc đặt)',
    note: label,
  })
})

test('order due right now says it is about to arrive', () => {
  assert.equal(describeOrderEta({ ...active, remainingMinutes: 0 })?.detail, 'Sắp giao tới (dự đoán 26–38 phút từ lúc đặt)')
})

test('order past the predicted time is shown as late', () => {
  assert.deepEqual(describeOrderEta({ ...active, status: 'DELIVERING', remainingMinutes: 0, late: true }), {
    tone: 'late',
    headline: 'Đơn đang trễ hơn dự kiến (11:14)',
    detail: 'Quán và tài xế vẫn đang xử lý đơn của bạn.',
    note: label,
  })
})

test('delivered order compares the real time with the predicted range', () => {
  assert.deepEqual(describeOrderEta({ ...delivered, actualMinutes: 30 }), {
    tone: 'done',
    headline: 'Đã giao sau 30 phút',
    detail: 'Đúng dự kiến (26–38 phút)',
    note: label,
  })
  assert.equal(describeOrderEta({ ...delivered, actualMinutes: 20 })?.detail, 'Nhanh hơn dự kiến (26–38 phút)')
  assert.equal(describeOrderEta({ ...delivered, actualMinutes: 45 })?.detail, 'Chậm hơn dự kiến (26–38 phút)')
})

test('both ends of the predicted range count as on time', () => {
  assert.equal(describeOrderEta({ ...delivered, actualMinutes: 26 })?.detail, 'Đúng dự kiến (26–38 phút)')
  assert.equal(describeOrderEta({ ...delivered, actualMinutes: 38 })?.detail, 'Đúng dự kiến (26–38 phút)')
})

test('nothing is shown without a prediction or for a cancelled order', () => {
  const none: OrderEta = {
    ...active,
    estimatedDeliveryAt: null,
    estimatedMinutes: null,
    lowMinutes: null,
    highMinutes: null,
    remainingMinutes: null,
    method: null,
    methodLabel: null,
  }
  assert.equal(describeOrderEta(none), null)
  assert.equal(describeOrderEta({ ...active, status: 'CANCELLED', active: false, remainingMinutes: null }), null)
  assert.equal(describeOrderEta({ ...delivered, actualMinutes: null }), null)
})

test('UTC ETA crosses midnight in Vietnam without changing remaining minutes', () => {
  const view = describeOrderEta({ ...active, estimatedDeliveryAt: '2026-12-14T17:03:00Z' })
  assert.match(view!.headline, /00:03/)
  assert.match(view!.detail, /32/)
})
