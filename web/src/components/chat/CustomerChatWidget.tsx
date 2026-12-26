import { CommentOutlined } from '@ant-design/icons'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { isAxiosError } from 'axios'
import { chatFeedback } from './chatFeedback'
import { sendChatMessage, type ChatMode, type SuggestedMenuItemDTO } from '../../api/ai'

interface ChatBubble {
  id: string
  role: 'USER' | 'ASSISTANT'
  content: string
  mode?: ChatMode
  provider?: string
  suggestedItems?: SuggestedMenuItemDTO[]
}

interface CustomerChatWidgetProps {
  customerName?: string
  isCustomer?: boolean
}

const QUICK_SUGGESTIONS = [
  'Tôi muốn tìm món cay dưới 50.000 đồng',
  'Gợi ý món ăn ngon giá hợp lý',
  'Có món nước hoặc mì nào ngon không?',
  'Quán nào đang mở cửa?',
  'Đơn của tôi tới đâu rồi?',
]

const MAX_MESSAGE_LENGTH = 500

function formatVnd(price: number): string {
  return `${Math.round(price || 0).toLocaleString('vi-VN')} ₫`
}

function getRestaurantStatusLabel(status: SuggestedMenuItemDTO['restaurantOpenStatus']): string | null {
  if (status === 'CLOSED') return 'Quán đóng cửa'
  if (status === 'TEMP_CLOSED') return 'Quán tạm nghỉ'
  return null
}

export default function CustomerChatWidget({ customerName, isCustomer }: CustomerChatWidgetProps) {
  const [open, setOpen] = useState(false)
  const [conversationId, setConversationId] = useState<string | undefined>(undefined)
  const [messages, setMessages] = useState<ChatBubble[]>([
    {
      id: 'welcome',
      role: 'ASSISTANT',
      content: customerName
        ? `Chào ${customerName}! Mình là Trợ lý Food Express. Bạn muốn tìm món ăn, mức giá hoặc quán nào hôm nay?`
        : 'Chào bạn! Mình là Trợ lý Food Express. Hãy hỏi mình để được gợi ý món ăn phù hợp từ thực đơn của các quán nhé.',
    },
  ])
  const [input, setInput] = useState('')
  const [sending, setSending] = useState(false)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)
  const [activeMode, setActiveMode] = useState<ChatMode | null>(null)
  const [activeProvider, setActiveProvider] = useState<string | null>(null)

  const messagesEndRef = useRef<HTMLDivElement | null>(null)
  const panel = useRef<HTMLElement>(null)
  useEffect(() => {
    if (!open) return
    const viewport = window.visualViewport
    const update = () => {
      panel.current?.style.setProperty('--chat-top', (viewport?.offsetTop ?? 0) + 'px')
      panel.current?.style.setProperty('--chat-height', (viewport?.height ?? window.innerHeight) + 'px')
    }
    update()
    viewport?.addEventListener('resize', update)
    viewport?.addEventListener('scroll', update)
    window.addEventListener('resize', update)
    return () => {
      viewport?.removeEventListener('resize', update)
      viewport?.removeEventListener('scroll', update)
      window.removeEventListener('resize', update)
    }
  }, [open])

  const msgCounterRef = useRef(0)

  function nextId(prefix: string): string {
    msgCounterRef.current += 1
    return `${prefix}-${msgCounterRef.current}`
  }

  useEffect(() => {
    if (open) {
      messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' })
    }
  }, [open, messages, sending, errorMessage])

  async function submitQuestion(rawQuestion: string) {
    const trimmed = rawQuestion.trim()
    if (!trimmed || sending) return

    if (trimmed.length > MAX_MESSAGE_LENGTH) {
      setErrorMessage(`Câu hỏi tối đa ${MAX_MESSAGE_LENGTH} ký tự.`)
      return
    }

    setErrorMessage(null)
    setSending(true)

    const userMsg: ChatBubble = {
      id: nextId('user'),
      role: 'USER',
      content: trimmed,
    }
    setMessages((prev) => [...prev, userMsg])
    setInput('')

    try {
      const res = await sendChatMessage({
        message: trimmed,
        conversationId,
      })

      setConversationId(res.conversationId)
      setActiveMode(res.mode)
      setActiveProvider(res.provider)

      const assistantMsg: ChatBubble = {
        id: nextId('assistant'),
        role: 'ASSISTANT',
        content: res.reply,
        mode: res.mode,
        provider: res.provider,
        suggestedItems: res.suggestedItems ?? [],
      }
      setMessages((prev) => [...prev, assistantMsg])
    } catch (err) {
      const status = isAxiosError(err)
        ? err.response?.status ?? (err.code === 'ECONNABORTED' || err.code === 'ETIMEDOUT' ? 504 : 0)
        : 0
      setErrorMessage(chatFeedback(status))
    } finally {
      setSending(false)
    }
  }

  function handleSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    void submitQuestion(input)
  }

  function handleResetConversation() {
    if (sending) return
    setConversationId(undefined)
    setErrorMessage(null)
    setActiveMode(null)
    setActiveProvider(null)
    setMessages([
      {
        id: nextId('welcome'),
        role: 'ASSISTANT',
        content: 'Đã bắt đầu cuộc trò chuyện mới. Bạn đang muốn tìm món gì hôm nay?',
      },
    ])
  }

  return (
    <div className="fe-chat">
      {open && (
        <section
          ref={panel}
          aria-label="Trợ lý Food Express"
          className="fixed inset-x-0 top-[var(--chat-top,0px)] z-50 flex h-[var(--chat-height,100dvh)] flex-col overflow-hidden border border-orange-200 bg-white shadow-2xl lg:!top-20 lg:!left-auto lg:right-5 lg:h-[min(74vh,calc(100dvh-6rem))] lg:max-h-[580px] lg:w-[390px] lg:rounded-2xl"
        >
          {/* Header */}
          <div className="flex shrink-0 items-center justify-between bg-gradient-to-r from-orange-600 to-amber-500 px-4 py-3 text-white">
            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <span aria-hidden="true" className="text-lg">
                  🍜
                </span>
                <h2 className="truncate text-sm font-bold sm:text-base">Trợ lý Food Express</h2>
              </div>
              <div className="mt-0.5 flex flex-wrap items-center gap-1.5 text-[11px] text-orange-50">
                <span>Tư vấn theo thực đơn minh họa</span>
                {activeMode === 'LOCAL' && (
                  <span className="rounded bg-white/20 px-1.5 py-0.5 font-medium text-white">Mô hình tự train</span>
                )}
                {activeMode === 'MOCK' && (
                  <span
                    title="Hệ thống đang chạy chế độ MOCK phát triển/kiểm thử (chưa cấu hình LLM API key)"
                    className="rounded bg-white/20 px-1.5 py-0.5 font-semibold text-white"
                  >
                    MOCK Dev
                  </span>
                )}
                {activeMode === 'LLM' && activeProvider && (
                  <span className="rounded bg-white/20 px-1.5 py-0.5 font-medium text-white uppercase">
                    {activeProvider}
                  </span>
                )}
              </div>
            </div>

            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={handleResetConversation}
                disabled={sending}
                title="Cuộc hội thoại mới"
                className="rounded-lg px-2 py-1 text-xs font-medium text-white/90 transition hover:bg-white/20 disabled:opacity-50"
              >
                Mới
              </button>
              <button
                type="button"
                onClick={() => setOpen(false)}
                aria-label="Thu gọn hộp thoại"
                className="rounded-lg px-2 py-1 text-sm font-bold text-white transition hover:bg-white/20"
              >
                ✕
              </button>
            </div>
          </div>

          {/* Banner gợi ý đăng nhập nếu là khách vãng lai */}
          {!isCustomer && (
            <div className="border-b border-amber-100 bg-amber-50 px-3 py-1.5 text-[11px] text-amber-800">
              Bạn có thể hỏi món ngay cả khi chưa đăng nhập.{' '}
              <Link to="/login" className="font-semibold text-orange-700 underline">
                Đăng nhập
              </Link>{' '}
              để đặt món nhanh hơn.
            </div>
          )}

          {/* Danh sách tin nhắn */}
          <div className="flex-1 space-y-3 overflow-y-auto bg-gray-50 p-3">
            {messages.map((msg) => (
              <div
                key={msg.id}
                className={`flex flex-col ${msg.role === 'USER' ? 'items-end' : 'items-start'}`}
              >
                <div
                  className={`max-w-[88%] [overflow-wrap:anywhere] whitespace-pre-line rounded-2xl px-3.5 py-2.5 text-sm leading-relaxed shadow-sm ${
                    msg.role === 'USER'
                      ? 'rounded-br-sm bg-orange-600 text-white'
                      : 'rounded-bl-sm border border-gray-200 bg-white text-gray-800'
                  }`}
                >
                  {msg.role === 'ASSISTANT'
                    ? msg.content.split(/\*\*([^*\n]+)\*\*/g).map((part, index) =>
                        index % 2 ? <strong key={index}>{part}</strong> : part)
                    : msg.content}
                </div>

                {/* Danh sách món được gợi ý */}
                {msg.role === 'ASSISTANT' && msg.suggestedItems && msg.suggestedItems.length > 0 && (
                  <div className="mt-2 w-[92%] space-y-2">
                    <p className="text-[11px] font-semibold uppercase tracking-wide text-gray-500">
                      Món gợi ý phù hợp
                    </p>
                    {msg.suggestedItems.map((item) => {
                      const openStatusLabel = getRestaurantStatusLabel(item.restaurantOpenStatus)
                      return (
                        <div
                          key={`${msg.id}-${item.itemId}`}
                          className="flex gap-2.5 rounded-xl border border-gray-200 bg-white p-2 shadow-sm transition hover:border-orange-300"
                        >
                          {item.imageUrl ? (
                            <img
                              src={item.imageUrl}
                              alt={item.itemName}
                              className="h-14 w-14 shrink-0 rounded-lg bg-gray-100 object-cover"
                            />
                          ) : (
                            <div className="flex h-14 w-14 shrink-0 items-center justify-center rounded-lg bg-orange-50 text-xl">
                              🍽️
                            </div>
                          )}

                          <div className="min-w-0 flex-1">
                            <div className="flex items-start justify-between gap-2">
                              <p className="truncate text-xs font-bold text-gray-900" title={item.itemName}>
                                {item.itemName}
                              </p>
                              <span className="shrink-0 text-xs font-bold text-orange-600">
                                {formatVnd(item.price)}
                              </span>
                            </div>
                            <p className="truncate text-[11px] text-gray-500" title={item.restaurantName}>
                              🏪 {item.restaurantName}
                            </p>
                            <div className="mt-1 flex flex-wrap items-center justify-between gap-1">
                              <div className="flex items-center gap-1">
                                {!item.available && (
                                  <span className="rounded bg-red-50 px-1.5 py-0.5 text-[10px] font-semibold text-red-600">
                                    Ngừng bán
                                  </span>
                                )}
                                {openStatusLabel && (
                                  <span className="rounded bg-gray-100 px-1.5 py-0.5 text-[10px] font-medium text-gray-600">
                                    {openStatusLabel}
                                  </span>
                                )}
                              </div>
                              <Link
                                to={`/restaurants/${item.restaurantId}`}
                                className="text-[11px] font-semibold text-orange-600 hover:underline"
                              >
                                Xem chi tiết →
                              </Link>
                            </div>
                          </div>
                        </div>
                      )
                    })}
                  </div>
                )}
              </div>
            ))}

            {/* Quick suggestions khi mới bắt đầu */}
            {messages.length === 1 && !sending && (
              <div className="flex flex-wrap gap-1.5 pt-1">
                {QUICK_SUGGESTIONS.map((suggestion) => (
                  <button
                    key={suggestion}
                    type="button"
                    onClick={() => void submitQuestion(suggestion)}
                    className="rounded-full border border-orange-200 bg-white px-3 py-1 text-left text-xs text-orange-700 transition hover:bg-orange-50"
                  >
                    {suggestion}
                  </button>
                ))}
              </div>
            )}

            {/* Trạng thái đang trả lời */}
            {sending && (
              <div role="status" className="flex items-start">
                <div className="rounded-2xl rounded-bl-sm border border-gray-200 bg-white px-3.5 py-2 text-xs text-gray-500 shadow-sm">
                  Đang tìm món phù hợp và trả lời...
                </div>
              </div>
            )}

            {/* Thông báo lỗi thực tế */}
            {errorMessage && (
              <div
                role="alert"
                className="rounded-xl border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700"
              >
                {errorMessage}
              </div>
            )}

            <div ref={messagesEndRef} />
          </div>

          {/* Ô nhập câu hỏi */}
          <form onSubmit={handleSubmit} className="shrink-0 border-t border-gray-200 bg-white p-2.5">
            <div className="flex items-center gap-2">
              <input
                type="text"
                value={input}
                onChange={(e) => setInput(e.target.value)}
                maxLength={MAX_MESSAGE_LENGTH}
                placeholder="Hỏi món cay, giá dưới 50k, trà sữa..."
                disabled={sending}
                aria-label="Nhập câu hỏi tư vấn món ăn"
                className="min-w-0 flex-1 rounded-xl border border-gray-300 px-3 py-2 text-base lg:text-sm text-gray-900 placeholder-gray-400 focus:border-orange-500 focus:outline-none disabled:bg-gray-100"
              />
              <button
                type="submit"
                disabled={sending || !input.trim()}
                className="shrink-0 rounded-xl bg-orange-600 px-3.5 py-2 text-sm font-semibold text-white transition hover:bg-orange-700 disabled:cursor-not-allowed disabled:bg-gray-300"
              >
                {sending ? 'Đang gửi' : 'Gửi'}
              </button>
            </div>
            <div className="mt-1 flex justify-between px-1 text-[10px] text-gray-400">
              <span>Chỉ gợi ý món có trong hệ thống</span>
              <span>
                {input.length}/{MAX_MESSAGE_LENGTH}
              </span>
            </div>
          </form>
        </section>
      )}


      <button
        type="button"
        onClick={() => setOpen((prev) => !prev)}
        aria-expanded={open}
        aria-label={open ? 'Đóng Trợ lý Food Express' : 'Mở Trợ lý Food Express'}
        title="Trợ lý chọn món"
        className="fe-chat-toggle"
      >
        <CommentOutlined />
      </button>
    </div>
  )
}
