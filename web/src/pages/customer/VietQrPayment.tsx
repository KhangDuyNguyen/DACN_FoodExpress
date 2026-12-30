import { useQuery } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { Link, Navigate, useParams } from 'react-router-dom'
import { getApiError } from '../../api/apiError'
import { fetchMyOrder } from '../../api/orders'
import { fetchVietQrPayment, vietQrDemo } from '../../api/payments'
import { formatCountdown, secondsLeft } from './vietqr'

// Trang quet ma cua don VietQR (tuan 11). Trang khong tu biet tien da vao chua: hoi server 3 giay 1 lan,
// server chi xac nhan don khi SePay bao co tien vao. Thiet ke: docs/vietqr-sepay.md.
const POLL_MS = 3000

const CARD = 'mx-auto mt-6 max-w-md rounded-xl border border-gray-200 bg-white p-6 text-center'

function vnd(amount: number) {
  return `${amount.toLocaleString('vi-VN')}đ`
}

// 1 dong thong tin chuyen khoan; co copyText thi them nut chep
function TransferRow({ label, value, copyText }: { label: string; value: string; copyText?: string }) {
  const [copied, setCopied] = useState(false)

  function copy(text: string) {
    navigator.clipboard.writeText(text).then(
      () => {
        setCopied(true)
        window.setTimeout(() => setCopied(false), 2000)
      },
      () => setCopied(false), // trinh duyet khong cho chep: khach van doc duoc tren trang
    )
  }

  return (
    <div className="flex items-center justify-between gap-3 py-2">
      <dt className="shrink-0 text-gray-600">{label}</dt>
      <dd className="flex min-w-0 items-center gap-2 text-right font-semibold text-gray-900">
        <span className="wrap-anywhere">{value}</span>
        {/* Trinh duyet chi cho chep tren https hoac localhost */}
        {copyText && navigator.clipboard && (
          <button
            type="button"
            onClick={() => copy(copyText)}
            aria-label={`Chép ${label.toLowerCase()}`}
            className="shrink-0 rounded border border-green-600 px-2 py-0.5 text-xs font-medium text-green-700 hover:bg-green-50"
          >
            {copied ? 'Đã chép' : 'Chép'}
          </button>
        )}
      </dd>
    </div>
  )
}

export default function VietQrPayment() {
  const orderId = Number(useParams<{ id: string }>().id)
  const [now, setNow] = useState(() => Date.now())
  const [pollUntil, setPollUntil] = useState(() => Date.now() + 18 * 60_000)
  useEffect(() => setPollUntil(Date.now() + 18 * 60_000), [orderId])
  const [qrFailed, setQrFailed] = useState(false)

  const payment = useQuery({
    queryKey: ['vietqr-payment', orderId],
    queryFn: () => fetchVietQrPayment(orderId),
    refetchInterval: (query) => (Date.now() < pollUntil && query.state.data?.orderStatus === 'PENDING_PAYMENT' ? POLL_MS : false),
  })
  // Da nhan tien: lay chi tiet don cho trang dat hang thanh cong
  const paid = payment.data?.orderStatus === 'PLACED'
  const order = useQuery({
    queryKey: ['vietqr-paid-order', orderId],
    queryFn: () => fetchMyOrder(orderId),
    enabled: paid,
  })

  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 1000)
    return () => window.clearInterval(timer)
  }, [])

  if (payment.isPending) return <p className="py-16 text-center text-gray-500">Đang tải mã thanh toán...</p>
  if (!payment.data) {
    return (
      <div className={CARD}>
        <h1 className="text-xl font-bold text-gray-900">Không mở được trang thanh toán</h1>
        <p className="mt-2 text-sm text-gray-600">{getApiError(payment.error).message}</p>
        <Link to="/orders" className="mt-6 inline-block text-green-600 hover:underline">
          ← Đơn hàng của tôi
        </Link>
      </div>
    )
  }

  const { orderStatus, amount, heldAmount } = payment.data
  if (paid) {
    if (order.isPending) return <p className="py-16 text-center text-gray-500">Đã nhận được tiền, đang mở đơn...</p>
    return <Navigate to={`/orders/${orderId}/success`} replace state={{ order: order.data }} />
  }
  if (orderStatus === 'CANCELLED') {
    return (
      <div className={CARD}>
        <p className="text-5xl">❌</p>
        <h1 className="mt-3 text-xl font-bold text-gray-900">Đơn đã hủy</h1>
        <div className="mt-4 space-y-2 text-sm text-gray-600">
          <p>
            Mã đơn: <span className="font-semibold text-gray-900">{payment.data.orderCode}</span>
          </p>
          {payment.data.cancelReason && <p>{payment.data.cancelReason}</p>}
          <p>
            {vietQrDemo ? 'Đơn thử nghiệm. Không chuyển hoặc hoàn tiền thật.' : heldAmount
              ? `Hệ thống đã nhận ${vnd(heldAmount)} của bạn. Nhân viên sẽ gọi cho bạn để chuyển trả.`
              : 'Nếu bạn đã chuyển khoản cho đơn này, nhân viên sẽ gọi cho bạn để chuyển trả.'}
          </p>
        </div>
        <div className="mt-6 flex justify-center gap-3">
          <Link to="/restaurants" className="rounded-lg bg-green-600 px-5 py-2 font-medium text-white hover:bg-green-700">
            Đặt lại món
          </Link>
          <Link to={`/orders/${orderId}`} className="rounded-lg border border-gray-300 px-5 py-2 font-medium text-gray-700 hover:bg-gray-50">
            Xem đơn
          </Link>
        </div>
      </div>
    )
  }
  // Quan da nhan don roi moi mo lai trang nay
  if (orderStatus !== 'PENDING_PAYMENT') return <Navigate to={`/orders/${orderId}`} replace />

  if (now >= pollUntil) {
    return (
      <div className={CARD}>
        <p>Chưa xác minh được thanh toán. Nếu đã gửi giao dịch, đừng gửi lại.</p>
        <button type="button" onClick={() => {
          setPollUntil(Date.now() + 18 * 60_000)
          void payment.refetch()
        }}>Kiểm tra lại</button>
      </div>
    )
  }
  const seconds = secondsLeft(payment.data.remainingSeconds, payment.dataUpdatedAt, now)
  return (
    <div className={CARD}>
      <h1 className="text-xl font-bold text-gray-900">{vietQrDemo ? 'VietQR thử nghiệm' : 'Quét mã để thanh toán'}</h1>
      {vietQrDemo && (
        <p role="alert" className="mt-3 rounded bg-amber-50 p-3 text-amber-900">
          Không quét bằng ứng dụng ngân hàng hoặc chuyển tiền thật. Chỉ dùng mô phỏng giao dịch trong SePay Test Mode.
        </p>
      )}

      {heldAmount && !vietQrDemo && (
        <p role="alert" className="mt-3 rounded bg-amber-50 p-3 text-left text-sm text-amber-900">
          Đã nhận {vnd(heldAmount)} nhưng không khớp với đơn, nên đơn chưa được xác nhận. Bạn cần chuyển lại đúng{' '}
          {vnd(amount)}. Nhân viên sẽ gọi cho bạn để trả lại {vnd(heldAmount)}.
        </p>
      )}

      {vietQrDemo && heldAmount && (
        <p role="alert" className="mt-3">Giao dịch mô phỏng {vnd(heldAmount)} chưa khớp với đơn.</p>
      )}
      {seconds > 0 ? (
        <>
          <p role="timer" className="mt-2 text-sm text-gray-600">
            Còn <span className="font-semibold text-gray-900 tabular-nums">{formatCountdown(seconds)}</span> {vietQrDemo ? 'để mô phỏng' : 'để chuyển khoản'}
          </p>
          {qrFailed ? (
            <p className="mt-4 rounded border border-dashed border-gray-300 p-4 text-sm text-gray-600">
              Không tải được mã QR. {vietQrDemo ? 'Dùng thông tin bên dưới để mô phỏng.' : 'Bạn chuyển khoản theo thông tin bên dưới, đơn vẫn được xác nhận bình thường.'}
            </p>
          ) : (
            <>
              <img
                src={payment.data.qrUrl}
                alt="Mã VietQR để chuyển khoản cho đơn này"
                width={280}
                height={280}
                onError={() => setQrFailed(true)}
                className="mx-auto mt-4 size-70 object-contain"
              />
              <p className="mt-2 text-sm text-gray-600">
                {vietQrDemo ? 'Mô phỏng tiền vào với đúng số tiền và nội dung bên dưới.' : 'Mở ứng dụng ngân hàng và quét mã. Số tiền, nội dung đã điền sẵn.'}
              </p>
            </>
          )}

          <dl className="mt-4 divide-y divide-gray-200 border-y border-gray-200 text-sm">
            <TransferRow label="Ngân hàng" value={payment.data.bank} />
            <TransferRow
              label="Số tài khoản"
              value={payment.data.accountNumber}
              copyText={payment.data.accountNumber}
            />
            <TransferRow label="Chủ tài khoản" value={payment.data.accountName} />
            <TransferRow label="Số tiền" value={vnd(amount)} copyText={String(amount)} />
            <TransferRow label="Nội dung" value={payment.data.content} copyText={payment.data.content} />
          </dl>
          {!vietQrDemo && <p className="mt-3 text-left text-sm text-gray-600">
            Nếu tự nhập, hãy giữ đúng số tiền và nội dung ở trên. Sai một trong hai thì đơn không được xác nhận.
          </p>}
          <p className="mt-2 text-left text-sm text-gray-600">
            {vietQrDemo ? 'Trang tự chuyển khi máy chủ xác nhận giao dịch mô phỏng.' : 'Nhận được tiền, trang này sẽ tự chuyển. Quán chỉ nhận đơn sau khi bạn chuyển khoản xong.'}
          </p>
        </>
      ) : (
        <p role="alert" className="mt-4 rounded bg-red-50 p-3 text-left text-sm text-red-800">
          {vietQrDemo ? 'Đã hết giờ mô phỏng. Đang chờ máy chủ cập nhật trạng thái đơn.' :
            'Đã hết 15 phút. Bạn đừng chuyển khoản nữa, đơn sẽ tự hủy trong khoảng 2 phút. Nếu vừa chuyển xong, hãy giữ trang này để chờ xác nhận.'}
        </p>
      )}

      {payment.isError && (
        <p className="mt-3 text-sm text-amber-800">Đang mất kết nối tới máy chủ, trang sẽ tự thử lại.</p>
      )}
      <Link to={`/orders/${orderId}`} className="mt-5 inline-block text-sm text-green-600 hover:underline">
        Xem chi tiết đơn {payment.data.orderCode}
      </Link>
    </div>
  )
}
