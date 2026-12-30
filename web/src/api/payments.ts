import { api } from './client'
import type { OrderStatus } from './orders'
import type { PageResponse } from './page'

// Khop voi package payment o backend (VNPay tuan 5, MoMo tuan 7, VietQR tuan 11)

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

// ── VietQR: khach chuyen khoan, SePay bao tien vao (docs/vietqr-sepay.md) ──

// UI only. The server must be paired with SePay Test Mode credentials.
export const vietQrDemo = import.meta.env.VITE_VIETQR_SANDBOX_ENABLED === 'true'

export interface VietQrPayment {
  orderId: number
  orderCode: string
  orderStatus: OrderStatus
  cancelReason: string | null
  amount: number
  bank: string
  accountNumber: string
  accountName: string
  content: string // noi dung chuyen khoan bat buoc
  qrUrl: string
  remainingSeconds: number // 0 = het gio chuyen khoan
  heldAmount: number | null // tien da chuyen nhung khong khop don, chua duoc tra lai
}

export async function fetchVietQrPayment(orderId: number): Promise<VietQrPayment> {
  const res = await api.get<VietQrPayment>(`/orders/${orderId}/vietqr`)
  return res.data
}

// 1 khoan tien admin phai tu chuyen tra khach. Khong tim thay ma don thi cac truong order..., customer... la null
export interface VietQrTransfer {
  id: number
  amount: number
  content: string | null
  referenceCode: string | null
  transferredAt: string | null
  reason: string
  orderId: number | null
  orderCode: string | null
  customerName: string | null
  customerPhone: string | null
}

export const VIETQR_TRANSFER_PAGE_SIZE = 20
export const vietQrTransfersQueryKey = ['admin-vietqr-transfers']

export async function fetchVietQrTransfers(page: number): Promise<PageResponse<VietQrTransfer>> {
  const res = await api.get<PageResponse<VietQrTransfer>>('/admin/vietqr/transfers', {
    params: { page, size: VIETQR_TRANSFER_PAGE_SIZE },
  })
  return res.data
}

export async function markVietQrTransferReturned(id: number): Promise<void> {
  await api.post(`/admin/vietqr/transfers/${id}/returned`)
}
