import type { PaymentMethod } from '../../api/orders'

// Trang mo ra sau khi dat hang ma khong phai sang cong thanh toan: don VietQR con phai quet ma, don COD la xong.
export function orderDestination(order: { id: number; paymentMethod: PaymentMethod }): string {
  return `/orders/${order.id}/${order.paymentMethod === 'VIETQR' ? 'vietqr' : 'success'}`
}

// Server tra so giay con lai luc tra loi (answeredAt); giua 2 lan hoi thi trang tu tru dan.
export function secondsLeft(remainingSeconds: number, answeredAt: number, now: number): number {
  return Math.max(0, remainingSeconds - Math.floor(Math.max(0, now - answeredAt) / 1000))
}

// 65 -> "1:05"
export function formatCountdown(seconds: number): string {
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`
}
