# Tài liệu Tích hợp Chatbot Tư vấn Món ăn AI cho Android Customer App

- **Người phụ trách Backend & AI Service:** Sầm Xuân Điệp
- **Phạm vi tích hợp Android (`android/customer-app`):** Trần Xuân Dưỡng
- **Ngày cập nhật:** 02/12/2026

> **Quy tắc bảo mật bắt buộc:**
> - **TUYỆT ĐỐI KHÔNG** gọi trực tiếp LLM API (Gemini / OpenAI / Anthropic) từ Android App.
> - **TUYỆT ĐỐI KHÔNG** lưu hoặc truyền `LLM_API_KEY` trong `BuildConfig`, `strings.xml`, Gradle hay Kotlin code.
> - Android App chỉ gọi qua Spring Boot Backend endpoint `POST /api/ai/chat`.

---

## 1. Endpoints Backend

Tất cả endpoint sử dụng `baseUrl` đã cấu hình sẵn trong `ApiConfig` / `NetworkModule` (ví dụ `http://10.0.2.2:8080/api/` trên Android Emulator).

### 1.1. Gửi câu hỏi tới Chatbot

- **Method & Path:** `POST /api/ai/chat`
- **Auth:** Tùy chọn (`Bearer <JWT>` nếu khách đã đăng nhập để lưu theo `ai_chat_sessions.user_id`; khách vãng lai vẫn dùng được).
- **Rate Limit:** Giới hạn tần suất theo user (hoặc client IP nếu chưa đăng nhập) để chống spam (`429 Too Many Requests`).

#### Request Body (`application/json`)

```json
{
  "message": "Tôi muốn tìm món ăn cay, giá dưới 50.000 đồng",
  "conversationId": "12",
  "restaurantId": null
}
```

| Trường | Kiểu | Bắt buộc | Ràng buộc | Mô tả |
|---|---|---|---|---|
| `message` | `String` | Có | `@NotBlank`, tối đa 500 ký tự | Câu hỏi tiếng Việt của khách |
| `conversationId` | `String?` | Không | Tối đa 100 ký tự | Gửi lại `conversationId` nhận được từ phản hồi trước để giữ ngữ cảnh |
| `restaurantId` | `Long?` | Không | Số dương | Giới hạn tư vấn trong 1 nhà hàng cụ thể nếu cần |

#### Response Body (`200 OK`)

```json
{
  "conversationId": "12",
  "reply": "Bạn có thể tham khảo các món cay giá dưới 50.000đ đang bán sau đây...",
  "mode": "MOCK",
  "provider": "mock",
  "suggestedItems": [
    {
      "itemId": 15,
      "itemName": "Mì cay hải sản cấp 1",
      "price": 45000,
      "description": "Nước dùng kim chi cay nồng với tôm và mực tươi",
      "imageUrl": "https://example.com/images/mi-cay.jpg",
      "restaurantId": 3,
      "restaurantName": "Quán Mì Cay Sasin",
      "restaurantOpenStatus": "OPEN",
      "available": true
    }
  ]
}
```

| Trường | Kiểu | Mô tả |
|---|---|---|
| `mode` | `String` | `"LOCAL"` (mô hình tự train, mặc định, xem [chatbot-tu-train.md](../ai/chatbot-tu-train.md)), `"LLM"` (kết nối LLM thật), `"MOCK"` (chế độ dev/test khi backend chưa có `LLM_API_KEY`), hoặc `"FALLBACK"` |
| `provider` | `String` | Nhà cung cấp backend đang dùng (`local`, `gemini`, `openai`, `anthropic`, `mock`) |
| `suggestedItems` | `List<SuggestedMenuItemDto>` | Danh sách món có thật trong database (chỉ gợi ý món `available = true` tại quán đang `OPEN` hoặc hiển thị trạng thái rõ ràng). Không tự bịa món hoặc giá |

### 1.2. Xem lại lịch sử hội thoại (Tùy chọn)

- **Method & Path:** `GET /api/ai/chat/history?conversationId={conversationId}`
- **Auth:** Yêu cầu đúng chủ sở hữu phiên chat nếu là phiên gắn `user_id`. Trả về danh sách tin nhắn `id`, `role` (`"USER"` / `"ASSISTANT"`), `content`, `createdAt`.

### 1.3. Mã lỗi cần xử lý trên UI

Backend trả về định dạng `ApiError` (`{ "status": number, "message": string, "fieldErrors": {...} }`):

- **`400 Bad Request`**: Tin nhắn rỗng hoặc vượt quá 500 ký tự.
- **`403 Forbidden`**: Cố truy cập `conversationId` thuộc tài khoản khác.
- **`429 Too Many Requests`**: Gửi quá nhiều yêu cầu trong 1 phút. Hiển thị nguyên thông báo `message` bằng tiếng Việt.
- **`503 Service Unavailable`**: AI Service hoặc nhà cung cấp LLM không phản hồi / timeout. Không hiển thị câu trả lời giả, chỉ hiện thông báo lỗi + nút gửi lại.

---

## 2. Mẫu tích hợp Kotlin + Retrofit + Jetpack Compose

Đặt trong module `android/customer-app` của Dưỡng mà không cần thêm dependency mới:

### 2.1. Retrofit DTO & Interface

```kotlin
package vn.hutech.fooddelivery.customer.ai

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

data class ChatRequestDto(
    val message: String,
    val conversationId: String? = null,
    val restaurantId: Long? = null
)

data class SuggestedMenuItemDto(
    val itemId: Long,
    val itemName: String,
    val price: Double,
    val description: String? = null,
    val imageUrl: String? = null,
    val restaurantId: Long,
    val restaurantName: String,
    val restaurantOpenStatus: String,
    val available: Boolean
)

data class ChatResponseDto(
    val conversationId: String,
    val reply: String,
    val mode: String,
    val provider: String,
    val suggestedItems: List<SuggestedMenuItemDto> = emptyList()
)

data class ChatMessageDto(
    val id: Long,
    val role: String,
    val content: String,
    val createdAt: String
)

data class ChatHistoryResponseDto(
    val conversationId: String,
    val messages: List<ChatMessageDto> = emptyList()
)

interface AiChatApiService {
    @POST("ai/chat")
    suspend fun sendMessage(@Body request: ChatRequestDto): ChatResponseDto

    @GET("ai/chat/history")
    suspend fun getHistory(@Query("conversationId") conversationId: String): ChatHistoryResponseDto
}
```

### 2.2. Nguyên tắc UX trên App khách

1. **Giữ state phiên chat** (`conversationId` + danh sách tin nhắn) trong `ViewModel` để người dùng bấm vào thẻ món ăn chuyển sang màn hình `RestaurantDetailScreen(restaurantId)` rồi quay lại vẫn còn cuộc trò chuyện.
2. **Trạng thái loading & chống gửi trùng**: Khóa nút Gửi khi `isSending == true` và hiện chỉ báo `"Đang trả lời..."`.
3. **Hiển thị chế độ MOCK**: Nếu `response.mode == "MOCK"`, hiển thị badge nhỏ `"Chế độ thử nghiệm (MOCK)"` ở thanh tiêu đề khung chat để phân biệt với LLM thật.
4. **Thẻ món gợi ý**: Hiển thị `imageUrl`, `itemName`, giá định dạng VNĐ (`price`), `restaurantName` và hành động điều hướng sang chi tiết quán `restaurantId`.
