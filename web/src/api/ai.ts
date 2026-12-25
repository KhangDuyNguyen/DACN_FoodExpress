import { api } from './client'

export type InteractionType = 'VIEW' | 'ADD_TO_CART' | 'ORDER' | 'FAVORITE'

export interface RecordInteractionBody {
  menuItemId: number
  type: InteractionType
  quantity?: number
  orderId?: number
  eventId?: string
}

export interface RecommendedItemDTO {
  id: number
  name: string
  description: string | null
  price: number
  imageUrl: string | null
  isAvailable: boolean
  restaurantId: number
  restaurantName: string
  restaurantAddress: string
  restaurantOpenStatus: 'OPEN' | 'CLOSED' | 'TEMP_CLOSED'
  restaurantAvgRating: number
  score: number
  reason: string
}

export type RecommendationStrategy = 'PERSONALIZED' | 'POPULARITY'

export interface RecommendationResponse {
  strategy: RecommendationStrategy
  fallbackUsed: boolean
  message: string
  items: RecommendedItemDTO[]
}

/**
 * Lấy danh sách món gợi ý cho bạn (hỗ trợ cả khi chưa đăng nhập -> POPULARITY).
 * GET /api/ai/recommendations
 */
export async function fetchRecommendations(params?: {
  limit?: number
  restaurantId?: number
}): Promise<RecommendationResponse> {
  const res = await api.get<RecommendationResponse>('/ai/recommendations', { params })
  return res.data
}

/**
 * Ghi nhận hành vi người dùng (VIEW, ADD_TO_CART, ORDER, FAVORITE).
 * Không ném lỗi để tránh làm chậm hoặc gián đoạn trải nghiệm đặt món.
 */
export async function trackInteraction(body: RecordInteractionBody): Promise<void> {
  try {
    await api.post('/interactions', body)
  } catch {
    // Bỏ qua lỗi tracking để không ảnh hưởng luồng xem menu / thêm giỏ hàng
  }
}

export interface ChatRequest {
  message: string
  conversationId?: string
  restaurantId?: number
}

export interface SuggestedMenuItemDTO {
  itemId: number
  itemName: string
  price: number
  description: string | null
  imageUrl: string | null
  restaurantId: number
  restaurantName: string
  restaurantOpenStatus: 'OPEN' | 'CLOSED' | 'TEMP_CLOSED'
  available: boolean
}

// LOCAL: mo hinh tu train trong ai-service (khong goi API ngoai)
export type ChatMode = 'LOCAL' | 'LLM' | 'MOCK' | 'FALLBACK'

export interface ChatResponse {
  conversationId: string
  reply: string
  mode: ChatMode
  provider: string
  suggestedItems: SuggestedMenuItemDTO[]
}

export interface ChatMessageDTO {
  id: number
  role: 'USER' | 'ASSISTANT'
  content: string
  createdAt: string
}

export interface ChatHistoryResponse {
  conversationId: string
  messages: ChatMessageDTO[]
}

export async function sendChatMessage(body: ChatRequest): Promise<ChatResponse> {
  // Bound only the chat request. Allow the backend connect + read deadlines to finish first.
  const res = await api.post<ChatResponse>('/ai/chat', body, { timeout: 22_000 })
  return res.data
}

export async function fetchChatHistory(conversationId: string): Promise<ChatHistoryResponse> {
  const res = await api.get<ChatHistoryResponse>('/ai/chat/history', {
    params: { conversationId },
  })
  return res.data
}

