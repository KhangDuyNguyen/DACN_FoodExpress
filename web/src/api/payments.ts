import { api } from './client'

// Khop voi package payment o backend (VNPay tuan 5, MoMo tuan 7)

export interface PaymentReturnResult {
  orderId: number
  orderCode: string
  paymentStatus: 'PENDING' | 'SUCCESS' | 'FAILED'
  success: boolean
  message: string // cau hien cho khach, kem ly do khi that bai
}

// Gui nguyen query string VNPay tra ve (vd "?vnp_Amount=...&vnp_SecureHash=...").
// Server tu kiem tra chu ky; don con cho thi server tu hoi lai VNPay roi moi tra ket qua.
export async function confirmVnPayReturn(search: string): Promise<PaymentReturnResult> {
  const res = await api.get<PaymentReturnResult>(`/payments/vnpay/return${search}`)
  return res.data
}

// Giong VNPay: gui nguyen query string MoMo tra ve (?partnerCode=...&orderId=...&signature=...)
export async function confirmMomoReturn(search: string): Promise<PaymentReturnResult> {
  const res = await api.get<PaymentReturnResult>(`/payments/momo/return${search}`)
  return res.data
}
