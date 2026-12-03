import { useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { getApiError } from '../../api/apiError'
import { fetchMyOrders } from '../../api/orders'
import {
  createSupportTicket,
  fetchMySupportTickets,
  type SupportTicketStatus,
} from '../../api/support'

const STATUS_TABS: { label: string; value?: SupportTicketStatus }[] = [
  { label: 'Tất cả' },
  { label: 'Mới tạo', value: 'OPEN' },
  { label: 'Đang xử lý', value: 'IN_PROGRESS' },
  { label: 'Đã giải quyết', value: 'RESOLVED' },
  { label: 'Đã đóng', value: 'CLOSED' },
]

const STATUS_BADGE: Record<SupportTicketStatus, { label: string; className: string }> = {
  OPEN: { label: 'Mới tạo', className: 'bg-blue-50 text-blue-700 border-blue-200' },
  IN_PROGRESS: { label: 'Đang xử lý', className: 'bg-amber-50 text-amber-700 border-amber-200' },
  RESOLVED: { label: 'Đã giải quyết', className: 'bg-green-50 text-green-700 border-green-200' },
  CLOSED: { label: 'Đã đóng', className: 'bg-gray-100 text-gray-600 border-gray-200' },
}

function formatDateTime(iso?: string | null): string {
  if (!iso) return '—'
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return iso
  return date.toLocaleString('vi-VN')
}

export default function CustomerSupport() {
  const queryClient = useQueryClient()
  const [subject, setSubject] = useState('')
  const [description, setDescription] = useState('')
  const [orderId, setOrderId] = useState<string>('')
  const [formError, setFormError] = useState<string | null>(null)
  const [successMsg, setSuccessMsg] = useState<string | null>(null)
  const [statusFilter, setStatusFilter] = useState<SupportTicketStatus | undefined>(undefined)
  const [page, setPage] = useState(0)

  const { data: ordersPage } = useQuery({
    queryKey: ['my-orders-for-support'],
    queryFn: () => fetchMyOrders({ page: 0, size: 20 }),
  })

  const {
    data: ticketsPage,
    isLoading,
    isError,
    error,
    refetch,
  } = useQuery({
    queryKey: ['my-support-tickets', statusFilter ?? 'ALL', page],
    queryFn: () =>
      fetchMySupportTickets({
        status: statusFilter,
        page,
        size: 10,
      }),
  })

  const createMutation = useMutation({
    mutationFn: createSupportTicket,
    onSuccess: (created) => {
      setSubject('')
      setDescription('')
      setOrderId('')
      setFormError(null)
      setSuccessMsg(`Đã gửi yêu cầu hỗ trợ #${created.id}. Bộ phận CSKH sẽ phản hồi sớm nhất.`)
      void queryClient.invalidateQueries({ queryKey: ['my-support-tickets'] })
    },
    onError: (err) => {
      setSuccessMsg(null)
      setFormError(getApiError(err).message)
    },
  })

  function handleSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const cleanSubject = subject.trim()
    if (!cleanSubject) {
      setFormError('Vui lòng nhập tiêu đề yêu cầu hỗ trợ.')
      return
    }
    setFormError(null)
    setSuccessMsg(null)

    createMutation.mutate({
      subject: cleanSubject,
      description: description.trim() || undefined,
      orderId: orderId ? Number(orderId) : null,
    })
  }

  const tickets = ticketsPage?.items ?? []
  const totalPages = ticketsPage?.totalPages ?? 0

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Trung tâm hỗ trợ khách hàng</h1>
          <p className="mt-1 text-sm text-gray-600">
            Gửi khiếu nại hoặc yêu cầu hỗ trợ về đơn hàng, thanh toán và theo dõi tiến độ xử lý.
          </p>
        </div>
        <Link to="/orders" className="text-sm font-medium text-orange-600 hover:underline">
          ← Xem đơn hàng của tôi
        </Link>
      </div>

      {/* Form gửi ticket */}
      <section className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
        <h2 className="text-lg font-semibold text-gray-900">Tạo yêu cầu hỗ trợ mới</h2>
        <form onSubmit={handleSubmit} className="mt-4 space-y-4">
          {formError && (
            <div role="alert" className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700">
              {formError}
            </div>
          )}
          {successMsg && (
            <div className="rounded-lg border border-green-200 bg-green-50 px-3 py-2 text-sm text-green-700">
              {successMsg}
            </div>
          )}

          <div>
            <label htmlFor="support-subject" className="mb-1 block text-sm font-medium text-gray-700">
              Tiêu đề <span className="text-red-500">*</span>
            </label>
            <input
              id="support-subject"
              type="text"
              value={subject}
              onChange={(e) => setSubject(e.target.value)}
              maxLength={200}
              placeholder="Ví dụ: Giao thiếu món hoặc cần kiểm tra hoàn tiền VNPay"
              className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm text-gray-900 focus:border-orange-500 focus:outline-none"
              disabled={createMutation.isPending}
            />
          </div>

          <div>
            <label htmlFor="support-order" className="mb-1 block text-sm font-medium text-gray-700">
              Đơn hàng liên quan (tùy chọn)
            </label>
            <select
              id="support-order"
              value={orderId}
              onChange={(e) => setOrderId(e.target.value)}
              className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm text-gray-900 focus:border-orange-500 focus:outline-none"
              disabled={createMutation.isPending}
            >
              <option value="">-- Không gắn với đơn hàng cụ thể --</option>
              {(ordersPage?.items ?? []).map((order) => (
                <option key={order.id} value={String(order.id)}>
                  #{order.code} — {order.restaurantName} ({order.totalAmount.toLocaleString('vi-VN')} ₫)
                </option>
              ))}
            </select>
          </div>

          <div>
            <label htmlFor="support-desc" className="mb-1 block text-sm font-medium text-gray-700">
              Mô tả chi tiết
            </label>
            <textarea
              id="support-desc"
              rows={4}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              maxLength={2000}
              placeholder="Mô tả rõ tình huống bạn gặp phải để Admin kiểm tra và xử lý nhanh hơn..."
              className="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm text-gray-900 focus:border-orange-500 focus:outline-none"
              disabled={createMutation.isPending}
            />
          </div>

          <div className="flex justify-end">
            <button
              type="submit"
              disabled={createMutation.isPending || !subject.trim()}
              className="rounded-lg bg-orange-600 px-5 py-2 text-sm font-semibold text-white transition hover:bg-orange-700 disabled:cursor-not-allowed disabled:bg-gray-300"
            >
              {createMutation.isPending ? 'Đang gửi...' : 'Gửi yêu cầu hỗ trợ'}
            </button>
          </div>
        </form>
      </section>

      {/* Danh sách ticket đã gửi */}
      <section className="rounded-xl border border-gray-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-lg font-semibold text-gray-900">Yêu cầu hỗ trợ của bạn</h2>
          <div className="flex flex-wrap gap-1.5">
            {STATUS_TABS.map((tab) => {
              const active = statusFilter === tab.value
              return (
                <button
                  key={tab.label}
                  type="button"
                  onClick={() => {
                    setStatusFilter(tab.value)
                    setPage(0)
                  }}
                  className={`rounded-full px-3 py-1 text-xs font-medium transition ${
                    active
                      ? 'bg-orange-600 text-white'
                      : 'border border-gray-200 bg-gray-50 text-gray-700 hover:bg-gray-100'
                  }`}
                >
                  {tab.label}
                </button>
              )
            })}
          </div>
        </div>

        {isLoading ? (
          <div className="py-10 text-center text-sm text-gray-500">Đang tải danh sách yêu cầu hỗ trợ...</div>
        ) : isError ? (
          <div className="mt-4 rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            <p>{getApiError(error).message}</p>
            <button
              type="button"
              onClick={() => void refetch()}
              className="mt-2 rounded bg-red-600 px-3 py-1 text-xs font-semibold text-white hover:bg-red-700"
            >
              Thử lại
            </button>
          </div>
        ) : tickets.length === 0 ? (
          <div className="py-10 text-center text-sm text-gray-500">
            Bạn chưa có yêu cầu hỗ trợ nào trong mục này.
          </div>
        ) : (
          <div className="mt-4 space-y-3">
            {tickets.map((ticket) => {
              const badge = STATUS_BADGE[ticket.status] ?? {
                label: ticket.status,
                className: 'bg-gray-100 text-gray-700 border-gray-200',
              }
              const linkedOrderId = ticket.orderId ?? ticket.order_id
              return (
                <article
                  key={ticket.id}
                  className="rounded-lg border border-gray-200 p-4 transition hover:border-orange-200"
                >
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div className="space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="text-xs font-semibold text-gray-400">#{ticket.id}</span>
                        <h3 className="text-sm font-bold text-gray-900">{ticket.subject}</h3>
                      </div>
                      {linkedOrderId && (
                        <p className="text-xs text-gray-500">
                          Đơn hàng liên quan:{' '}
                          <Link to={`/orders/${linkedOrderId}`} className="font-medium text-orange-600 hover:underline">
                            Đơn #{linkedOrderId}
                          </Link>
                        </p>
                      )}
                    </div>

                    <span className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${badge.className}`}>
                      {badge.label}
                    </span>
                  </div>

                  {ticket.description && (
                    <p className="mt-2 whitespace-pre-line text-sm text-gray-700">{ticket.description}</p>
                  )}

                  <div className="mt-3 flex flex-wrap gap-x-4 gap-y-1 text-xs text-gray-500">
                    <span>Tạo lúc: {formatDateTime(ticket.createdAt ?? ticket.created_at)}</span>
                    {(ticket.resolvedAt ?? ticket.resolved_at) && (
                      <span>Giải quyết lúc: {formatDateTime(ticket.resolvedAt ?? ticket.resolved_at)}</span>
                    )}
                  </div>
                </article>
              )
            })}
          </div>
        )}

        {totalPages > 1 && (
          <div className="mt-4 flex items-center justify-between border-t pt-4 text-sm">
            <button
              type="button"
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              disabled={page === 0}
              className="rounded border px-3 py-1 disabled:opacity-40"
            >
              ← Trang trước
            </button>
            <span className="text-gray-600">
              Trang {page + 1} / {totalPages}
            </span>
            <button
              type="button"
              onClick={() => setPage((p) => (p + 1 < totalPages ? p + 1 : p))}
              disabled={page + 1 >= totalPages}
              className="rounded border px-3 py-1 disabled:opacity-40"
            >
              Trang sau →
            </button>
          </div>
        )}
      </section>
    </div>
  )
}
