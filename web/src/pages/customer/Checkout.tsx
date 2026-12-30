import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { isAxiosError } from 'axios'
import { useRef, useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { addressesQueryKey, fetchMyAddresses } from '../../api/addresses'
import { getApiError } from '../../api/apiError'
import { cartQueryKey, fetchCart } from '../../api/cart'
import { createOrder, optionText, PAYMENT_METHOD_LABEL, previewOrder, type PaymentMethod } from '../../api/orders'
import { fetchAvailableVouchers, type Voucher } from '../../api/voucher'
import { previewEtaText } from './orderEta'
import { vietQrDemo } from '../../api/payments'
import { orderDestination } from './vietqr'

// Trang so dia chi, luu xong quay lai day
const ADDRESS_BOOK_LINK = '/profile/addresses?redirect=/checkout'

const PAYMENT_OPTIONS: { value: PaymentMethod; label: string; hint: string }[] = [
  { value: 'COD', label: '💵 Thanh toán khi nhận hàng (COD)', hint: 'Trả tiền mặt khi nhận món' },
  {
    value: 'VNPAY',
    label: '💳 Thanh toán qua VNPay',
    hint: 'Thẻ ATM, tài khoản ngân hàng hoặc QR. Quán nhận đơn sau khi bạn thanh toán xong',
  },
  {
    value: 'MOMO',
    label: '📱 Thanh toán qua ví MoMo',
    hint: 'Quét mã QR hoặc mở ứng dụng MoMo. Quán nhận đơn sau khi bạn thanh toán xong',
  },
  {
    value: 'VIETQR',
    label: '🏦 VietQR (thử nghiệm)',
    hint: 'Chỉ mô phỏng giao dịch bằng SePay Test Mode. Không chuyển tiền thật.',
  },
]

function vnd(amount: number) {
  return `${amount.toLocaleString('vi-VN')}đ`
}

// Mo ta ngan dieu kien cua 1 voucher de khach chon (so tien giam that do server tinh)
function describeVoucher(v: Voucher) {
  let text =
    v.discountType === 'PERCENT'
      ? `Giảm ${v.discountValue}%${v.maxDiscount ? `, tối đa ${vnd(v.maxDiscount)}` : ''}`
      : v.discountType === 'FIXED'
        ? `Giảm ${vnd(v.discountValue)}`
        : v.discountValue > 0
          ? `Giảm phí giao tối đa ${vnd(v.discountValue)}`
          : 'Miễn phí giao hàng'
  if (v.minOrder > 0) text += ` · đơn từ ${vnd(v.minOrder)}`
  return `${text} · hạn ${new Date(v.endAt).toLocaleDateString('vi-VN')}`
}

export default function Checkout() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { data: cart, isLoading } = useQuery({ queryKey: cartQueryKey, queryFn: fetchCart })
  const { data: addresses = [], isLoading: loadingAddresses } = useQuery({
    queryKey: addressesQueryKey,
    queryFn: fetchMyAddresses,
  })
  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [note, setNote] = useState('')
  const [voucherInput, setVoucherInput] = useState('')
  const [appliedCode, setAppliedCode] = useState<string | null>(null)
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('COD')
  const [redirecting, setRedirecting] = useState(false) // dang chuyen sang trang cong thanh toan

  // Chua chon thi lay dia chi dau tien (backend tra dia chi mac dinh len dau)
  const selected = addresses.find((a) => a.id === selectedId) ?? addresses[0]

  // Doi dia chi hoac doi ma giam gia thi tinh lai tien (server tinh, client chi hien thi)
  const preview = useQuery({
    queryKey: ['order-preview', selected?.lat, selected?.lng, appliedCode, cart?.items.map(({ id, quantity, unitPrice }) => [id, quantity, unitPrice])],
    queryFn: () =>
      previewOrder({ deliveryLat: selected!.lat, deliveryLng: selected!.lng, voucherCode: appliedCode ?? undefined }),
    enabled: !!cart && cart.items.length > 0 && !!selected,
    placeholderData: keepPreviousData, // giu so cu trong luc tinh lai, khong bi nhay
  })

  // Ma giam gia dung duoc cho gio nay (API cua Diep). Server van kiem tra lai khi dat hang
  const { data: vouchers = [] } = useQuery({
    queryKey: ['available-vouchers', cart?.restaurantId, cart?.subtotal],
    queryFn: () => fetchAvailableVouchers(cart!.restaurantId ?? undefined, cart!.subtotal),
    enabled: !!cart && cart.items.length > 0,
  })

  // Ma da duoc server xac nhan ap dung (nam trong ket qua xem truoc)
  const appliedVoucherCode = preview.data?.voucherCode ?? null
  const voucherError = appliedCode && preview.data && !appliedVoucherCode ? preview.data.voucherMessage : null
  // Tuan 8: thoi gian giao du kien (AI uoc tinh tu lich su don da giao)
  const etaText = preview.data ? previewEtaText(preview.data) : null

  function applyVoucher(code: string) {
    const trimmed = code.trim()
    setVoucherInput(trimmed)
    setAppliedCode(trimmed || null)
  }

  // A second click can precede React's pending render. Never retry an ambiguous POST.
  const submitting = useRef(false)
  const [unknownOutcome, setUnknownOutcome] = useState(false)
  const orderMutation = useMutation({
    mutationFn: createOrder,
    retry: false,
    onError: (error) => {
      const status = isAxiosError(error) ? error.response?.status : undefined
      if (status && status >= 400 && status < 500 && status !== 408) {
        submitting.current = false
      } else {
        setUnknownOutcome(true)
      }
    },
    onSuccess: (order) => {
      // VNPay, MoMo: chuyen ca trang sang cong thanh toan. Tra xong cong dua ve /payment/vnpay-return
      // hoac /payment/momo-return. (Khong lam moi gio o day: gio rong se dua trang ve /cart truoc khi kip roi trang.)
      if (order.paymentUrl) {
        setRedirecting(true)
        window.location.assign(order.paymentUrl)
        return
      }
      // COD, VietQR: server da xoa gio sau khi dat thanh cong
      queryClient.invalidateQueries({ queryKey: cartQueryKey })
      navigate(orderDestination(order), { replace: true, state: { order } })
    },
  })

  function placeOrder() {
    if (!selected || !preview.data || preview.isFetching || preview.isPlaceholderData || preview.isError || submitting.current || unknownOutcome) return
    submitting.current = true
    orderMutation.mutate({
      receiverName: selected.receiverName,
      receiverPhone: selected.receiverPhone,
      deliveryAddress: selected.addressLine,
      deliveryLat: selected.lat,
      deliveryLng: selected.lng,
      note: note.trim() || undefined,
      // Chi gui ma da duoc xem truoc xac nhan; server van kiem tra lai va tu tinh so tien giam
      voucherCode: appliedVoucherCode ?? undefined,
      paymentMethod,
      checkoutKey: paymentMethod === 'COD' ? preview.data.checkoutKey : undefined,
    })
  }

  function buttonText() {
    if (redirecting) return `Đang chuyển sang ${PAYMENT_METHOD_LABEL[paymentMethod]}...`
    if (unknownOutcome) return 'Chờ xác minh đơn hàng'
    if (orderMutation.isPending) return 'Đang đặt hàng...'
    if (paymentMethod === 'VIETQR' && vietQrDemo) return 'Đặt đơn thử và xem mã VietQR'
    return paymentMethod === 'COD' ? 'Đặt hàng' : `Đặt hàng và thanh toán ${PAYMENT_METHOD_LABEL[paymentMethod]}`
  }

  // Preserve the successful destination while the cleared cart refetch completes.
  if (orderMutation.isSuccess && orderMutation.data && !orderMutation.data.paymentUrl) {
    return <Navigate to={orderDestination(orderMutation.data)} replace state={{ order: orderMutation.data }} />
  }

  if (isLoading || loadingAddresses) return <p className="text-gray-500">Đang tải...</p>
  // Gio trong (vd vua dat xong hoac vao thang link) thi quay ve trang gio
  if (!cart || cart.items.length === 0) return <Navigate to="/cart" replace />

  return (
    <div className="mx-auto grid grid-cols-1 max-w-5xl gap-6 md:grid-cols-5">
      <div className="min-w-0 space-y-4 md:col-span-3">
        <h1 className="text-2xl font-bold text-gray-900">Thanh toán</h1>

        <div className="rounded-xl border border-gray-200 bg-white p-4">
          <div className="flex items-center justify-between gap-2">
            <p className="font-medium text-gray-800">Giao đến</p>
            <Link to={ADDRESS_BOOK_LINK} className="text-sm text-green-600 hover:underline">
              Quản lý sổ địa chỉ
            </Link>
          </div>

          {addresses.length === 0 ? (
            <div className="mt-3 rounded border border-dashed p-4 text-center text-sm text-gray-600">
              Bạn chưa có địa chỉ giao hàng.{' '}
              <Link to={ADDRESS_BOOK_LINK} className="font-medium text-green-600 hover:underline">
                Thêm địa chỉ
              </Link>
            </div>
          ) : (
            <div className="mt-3 space-y-2">
              {addresses.map((a) => (
                <label key={a.id} className="flex cursor-pointer items-start gap-2 rounded border p-2 hover:bg-gray-50">
                  <input
                    type="radio"
                    name="address"
                    checked={selected?.id === a.id}
                    onChange={() => setSelectedId(a.id)}
                    className="mt-1"
                  />
                  <span>
                    <span className="font-medium text-gray-800">
                      {a.label ?? 'Địa chỉ'}
                      {a.isDefault && <span className="ml-2 text-xs text-green-600">(mặc định)</span>}
                    </span>
                    <span className="block text-sm text-gray-600">
                      {a.receiverName} · {a.receiverPhone}
                    </span>
                    <span className="block text-sm text-gray-500">{a.addressLine}</span>
                  </span>
                </label>
              ))}
            </div>
          )}

          <label className="mt-3 block text-sm text-gray-700">Ghi chú cho tài xế (không bắt buộc)</label>
          <input
            value={note}
            onChange={(e) => setNote(e.target.value)}
            maxLength={255}
            className="mt-1 w-full rounded border px-3 py-2 focus:border-green-500 focus:outline-none"
            placeholder="Ví dụ: gọi trước khi tới"
          />
        </div>

        <div className="rounded-xl border border-gray-200 bg-white p-4">
          <p className="font-medium text-gray-800">Thanh toán</p>
          <div className="mt-2 space-y-2">
            {PAYMENT_OPTIONS.filter(option => option.value === 'COD' ||
              (option.value === 'VNPAY' && import.meta.env.VITE_VNPAY_SANDBOX_ENABLED === 'true') ||
              (option.value === 'MOMO' && import.meta.env.VITE_MOMO_SANDBOX_ENABLED === 'true') ||
              (option.value === 'VIETQR' && vietQrDemo)).map((option) => (
              <label
                key={option.value}
                className="flex cursor-pointer items-start gap-2 rounded border p-2 hover:bg-gray-50"
              >
                <input
                  type="radio"
                  name="paymentMethod"
                  checked={paymentMethod === option.value}
                  onChange={() => setPaymentMethod(option.value)}
                  className="mt-1"
                />
                <span>
                  <span className="font-medium text-gray-800">{option.label}</span>
                  <span className="block text-sm text-gray-500">{option.hint}</span>
                </span>
              </label>
            ))}
          </div>
        </div>

        <div className="rounded-xl border border-gray-200 bg-white p-4">
          <p className="font-medium text-gray-800">Mã giảm giá</p>
          <div className="mt-2 flex gap-2">
            <input
              value={voucherInput}
              onChange={(e) => setVoucherInput(e.target.value)}
              onKeyDown={(e) => e.key === 'Enter' && applyVoucher(voucherInput)}
              maxLength={30}
              className="min-w-0 flex-1 rounded border px-3 py-2 focus:border-green-500 focus:outline-none"
              placeholder="Nhập mã giảm giá"
            />
            <button
              onClick={() => applyVoucher(voucherInput)}
              disabled={!voucherInput.trim()}
              className="rounded-lg border border-green-600 px-4 text-sm font-medium text-green-600 hover:bg-green-50 disabled:cursor-not-allowed disabled:opacity-50"
            >
              Áp dụng
            </button>
          </div>
          {appliedVoucherCode && (
            <p className="mt-2 text-sm text-green-700">
              ✓ Đã áp dụng {appliedVoucherCode}: {preview.data?.voucherTitle}
              <button onClick={() => applyVoucher('')} className="ml-2 text-gray-500 underline hover:text-gray-700">
                Bỏ mã
              </button>
            </p>
          )}
          {voucherError && <p className="mt-2 text-sm text-red-600">{voucherError}</p>}

          {vouchers.length > 0 && (
            <div className="mt-3 space-y-2">
              <p className="text-xs text-gray-500">Mã dùng được cho đơn này (bấm để chọn):</p>
              {vouchers.map((v) => (
                <button
                  key={v.id}
                  onClick={() => applyVoucher(v.code)}
                  className={`block w-full rounded border border-dashed p-2 text-left text-sm hover:bg-green-50 ${
                    v.code === appliedVoucherCode ? 'border-green-500 bg-green-50' : 'border-green-300'
                  }`}
                >
                  <span className="font-semibold text-green-600">{v.code}</span>
                  <span className="text-gray-700"> · {v.title}</span>
                  <span className="block text-xs text-gray-500">{describeVoucher(v)}</span>
                </button>
              ))}
            </div>
          )}
        </div>
      </div>

      <div className="min-w-0 md:col-span-2">
        <div className="rounded-xl border border-gray-200 bg-white p-4 md:sticky md:top-4">
          <p className="font-medium text-gray-800">{cart.restaurantName}</p>
          <ul className="mt-3 space-y-1 text-sm">
            {cart.items.map((item) => (
              <li key={item.id} className="flex justify-between gap-2">
                <span>
                  {item.quantity} × {item.name}
                  {item.options.length > 0 && (
                    <span className="block text-xs text-gray-500">{optionText(item.options)}</span>
                  )}
                  {item.comboItems && item.comboItems.length > 0 && (
                    <span className="block text-xs text-gray-500">{item.comboItems.join(', ')}</span>
                  )}
                </span>
                <span>{vnd(item.lineTotal)}</span>
              </li>
            ))}
          </ul>

          <div className="mt-3 space-y-1 border-t pt-3 text-sm">
            {!selected && <p className="text-gray-500">Chọn địa chỉ giao để tính phí ship.</p>}
            {preview.isLoading && <p className="text-gray-500">Đang tính phí giao...</p>}
            {preview.isError && <p className="text-red-600">{getApiError(preview.error).message}</p>}
            {preview.data && (
              <>
                <div className="flex justify-between">
                  <span className="text-gray-600">Tạm tính</span>
                  <span>{vnd(preview.data.subtotal)}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-gray-600">Phí giao ({preview.data.distanceKm.toLocaleString('vi-VN')} km)</span>
                  <span>{vnd(preview.data.deliveryFee)}</span>
                </div>
                {preview.data.discountAmount > 0 && (
                  <div className="flex justify-between text-green-700">
                    <span>Giảm giá{appliedVoucherCode && ` (${appliedVoucherCode})`}</span>
                    <span>−{vnd(preview.data.discountAmount)}</span>
                  </div>
                )}
                <div className="flex justify-between pt-1 text-base font-semibold">
                  <span>Tổng cộng</span>
                  <span className="text-green-600">{vnd(preview.data.totalAmount)}</span>
                </div>
                {etaText && (
                  <div className="mt-2 rounded-lg bg-green-50 px-3 py-2">
                    <div className="flex justify-between gap-2">
                      <span className="text-gray-700">Dự kiến giao</span>
                      <span className="font-semibold text-green-800">{etaText}</span>
                    </div>
                    <p className="mt-0.5 text-xs text-gray-600">Bao gồm thời gian chuẩn bị món và giao hàng.</p>
                  </div>
                )}
              </>
            )}
          </div>

          {unknownOutcome && (
            <div role="alert" className="mt-3 rounded bg-amber-50 p-2 text-sm text-amber-900">
              Chưa xác định được kết quả đặt hàng. Vui lòng kiểm tra đơn trước khi đặt lại để tránh trùng đơn.{' '}
              <Link to="/orders" className="font-semibold underline">Xem đơn hàng của tôi</Link>
            </div>
          )}
          {orderMutation.isError && !unknownOutcome && (
            <p className="mt-3 rounded bg-red-50 p-2 text-sm text-red-700">{getApiError(orderMutation.error).message}</p>
          )}

          <button
            onClick={placeOrder}
            disabled={unknownOutcome || orderMutation.isPending || redirecting || preview.isFetching || preview.isPlaceholderData || preview.isError || !preview.data || !selected}
            className="mt-4 w-full rounded-lg bg-green-600 py-2 font-medium text-white hover:bg-green-700 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {buttonText()}
          </button>
          <Link to="/cart" className="mt-2 block text-center text-sm text-gray-500 hover:text-green-600">
            ← Sửa giỏ hàng
          </Link>
        </div>
      </div>
    </div>
  )
}
