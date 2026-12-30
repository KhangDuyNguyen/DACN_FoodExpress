import { api } from './client'
import type { PageResponse } from './page'

// Khop voi package order o backend

export type OrderStatus =
  | 'PENDING_PAYMENT' | 'PLACED' | 'ACCEPTED' | 'PREPARING' | 'READY_FOR_PICKUP'
  | 'PICKED_UP' | 'DELIVERING' | 'DELIVERED' | 'CANCELLED' | 'REJECTED'

// Cac trang thai dang dung (giong OrderStatusFlow o backend). Tuan 4 them "Cho lay mon",
// tuan 5 them "Cho thanh toan" (don VNPay chua tra tien, chi khach thay)
export const ORDER_STATUS_LABEL: Partial<Record<OrderStatus, string>> = {
  PENDING_PAYMENT: 'Chờ thanh toán',
  PLACED: 'Chờ xác nhận',
  PREPARING: 'Đang chuẩn bị',
  READY_FOR_PICKUP: 'Chờ lấy món',
  DELIVERING: 'Đang giao',
  DELIVERED: 'Hoàn thành',
  CANCELLED: 'Đã hủy',
}

export type PaymentMethod = 'COD' | 'VNPAY' | 'MOMO' | 'VIETQR'

export const PAYMENT_METHOD_LABEL: Record<PaymentMethod, string> = {
  COD: 'COD',
  VNPAY: 'VNPay',
  MOMO: 'MoMo',
  VIETQR: 'VietQR',
}

export function statusLabel(status: OrderStatus): string {
  return ORDER_STATUS_LABEL[status] ?? status
}

// Don da xong (hoan thanh hoac da huy) thi khong doi trang thai nua
export function isFinished(status: OrderStatus | undefined): boolean {
  return status === 'DELIVERED' || status === 'CANCELLED'
}

export interface OrderSummary {
  id: number
  code: string
  restaurantId: number
  restaurantName: string
  status: OrderStatus
  totalAmount: number
  itemCount: number
  receiverName: string
  deliveryAddress: string
  driverName: string | null // null khi chua co tai xe nhan
  createdAt: string
}

export interface MerchantOrderSummary extends OrderSummary {
  receiverPhone: string
  note: string | null
  paymentMethod: PaymentMethod
  items: OrderItem[]
}

// Tinh trang thanh toan online, server tinh tu giao dich + yeu cau hoan tien (tuan 7). Don COD = null.
export type PaymentStatus = 'PENDING' | 'SUCCESS' | 'FAILED' | 'REFUNDING' | 'REFUNDED' | 'REFUND_FAILED'

export const PAYMENT_STATUS_LABEL: Record<PaymentStatus, string> = {
  PENDING: 'chưa thanh toán',
  SUCCESS: 'đã thanh toán',
  FAILED: 'thanh toán không thành công',
  REFUNDING: 'đang hoàn tiền',
  REFUNDED: 'đã hoàn tiền',
  REFUND_FAILED: 'hoàn tiền không thành công, vui lòng liên hệ hỗ trợ',
}

// Tai xe da nhan don (null khi chua co)
export interface OrderDriver {
  name: string
  phone: string
  vehicleType: 'MOTORBIKE' | 'BICYCLE' | 'CAR'
  licensePlate: string | null
}

export interface PriceBreakdown {
  checkoutKey?: string
  subtotal: number
  deliveryFee: number
  discountAmount: number
  totalAmount: number
  distanceKm: number
  // Tuan 5: chi co khi gui voucherCode. Ma va ten chi co khi AP DUNG DUOC;
  // voucherMessage la loi nhan (thanh cong hoac ly do ma khong dung duoc)
  voucherCode: string | null
  voucherTitle: string | null
  voucherMessage: string | null
  // Tuan 8: thoi gian giao du kien (phut) do AI uoc tinh cho gio hien tai. Backend cu chua co truong nay.
  estimatedMinutes?: number | null
  estimatedMinutesLow?: number | null
  estimatedMinutesHigh?: number | null
  etaMethod?: 'RIDGE' | 'HEURISTIC' | null
  etaMethodLabel?: string | null
}

// Tuan 8: thoi gian giao du kien cua 1 don (GET /orders/{id}/eta). Cac truong du doan null khi don chua co du doan.
export interface OrderEta {
  orderId: number
  status: OrderStatus
  active: boolean // don dang lam hoac dang giao
  estimatedDeliveryAt: string | null // gio du kien giao xong (gio cua he thong, khong co mui gio)
  estimatedMinutes: number | null // so phut du kien tu luc dat
  lowMinutes: number | null
  highMinutes: number | null
  remainingMinutes: number | null // con bao nhieu phut, null khi don khong con dang giao
  late: boolean // da qua gio du kien ma chua giao xong
  actualMinutes: number | null // don da giao: so phut thuc te
  method: 'RIDGE' | 'HEURISTIC' | null
  methodLabel: string | null
}

// 1 tuy chon cua mon trong don (ten, gia LUC DAT)
export interface OrderItemOption {
  name: string
  extraPrice: number
}

export interface OrderItem {
  menuItemId: number | null
  name: string // ten mon luc dat
  unitPrice: number // gia luc dat, da gom gia cac tuy chon
  quantity: number
  note: string | null
  lineTotal: number
  options?: OrderItemOption[] // tuan 7: size, topping... (du lieu cu co the khong co); combo: cac mon ben trong
  comboId?: number | null // tuan 8: dong combo (null khi la mon le hoac combo da bi quan xoa)
}

// "Lớn (+10.000đ), Trân châu (+5.000đ)": hien tuy chon da chon duoi ten mon. Tuy chon mien phi thi khong ghi gia.
export function optionText(options: { name: string; extraPrice: number }[] | undefined): string {
  return (options ?? [])
    .map((o) => (o.extraPrice > 0 ? `${o.name} (+${o.extraPrice.toLocaleString('vi-VN')}đ)` : o.name))
    .join(', ')
}

export interface OrderHistory {
  status: OrderStatus
  changedAt: string
  note: string | null
}

export interface OrderDetail {
  id: number
  code: string
  status: OrderStatus
  customerName: string
  restaurant: { id: number; name: string; phone: string | null; address: string }
  driver: OrderDriver | null
  receiverName: string
  receiverPhone: string
  deliveryAddress: string
  note: string | null
  paymentMethod: PaymentMethod
  paymentStatus: PaymentStatus | null
  items: OrderItem[]
  subtotal: number
  deliveryFee: number
  discountAmount: number
  totalAmount: number
  distanceKm: number | null
  cancelReason: string | null
  createdAt: string
  acceptedAt: string | null
  deliveredAt: string | null
  cancelledAt: string | null
  history: OrderHistory[]
}

// Khong gui mon hay gia: server lay mon tu gio va tu tinh tien
export interface CreateOrderBody {
  checkoutKey?: string
  receiverName: string
  receiverPhone: string
  deliveryAddress: string
  deliveryLat: number
  deliveryLng: number
  note?: string
  voucherCode?: string // server tu kiem tra lai va tu tinh so tien giam
  paymentMethod: PaymentMethod
}

// Ket qua dat hang: chi tiet don + link sang trang thanh toan VNPay, MoMo (COD, VietQR thi null)
export interface CreatedOrder extends OrderDetail {
  paymentUrl: string | null
}

export async function previewOrder(body: {
  deliveryLat: number
  deliveryLng: number
  voucherCode?: string
}): Promise<PriceBreakdown> {
  const res = await api.post<PriceBreakdown>('/orders/preview', body)
  return res.data
}

export async function createOrder(body: CreateOrderBody): Promise<CreatedOrder> {
  const { checkoutKey, ...payload } = body
  const res = checkoutKey && payload.paymentMethod === 'COD'
    ? await api.post<CreatedOrder>('/orders', payload, { headers: { 'Idempotency-Key': checkoutKey } })
    : await api.post<CreatedOrder>('/orders', payload)
  return res.data
}

// ── Don cua khach (Module D) ──

export async function fetchMyOrders(params: { status?: OrderStatus; page: number; size: number }): Promise<PageResponse<OrderSummary>> {
  const res = await api.get<PageResponse<OrderSummary>>('/orders', { params })
  return res.data
}

export async function fetchMyOrder(id: number): Promise<OrderDetail> {
  const res = await api.get<OrderDetail>(`/orders/${id}`)
  return res.data
}

export async function cancelMyOrder(id: number, reason: string): Promise<OrderDetail> {
  const res = await api.post<OrderDetail>(`/orders/${id}/cancel`, { reason })
  return res.data
}
