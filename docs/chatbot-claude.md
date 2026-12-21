# Bật chatbot trả lời bằng Claude

Mặc định chatbot chạy **chế độ mock**: vẫn gợi ý món từ thực đơn thật, nhưng câu trả lời theo mẫu cố định và kết thúc bằng dòng *(Chế độ Mock dev/test — chưa cấu hình LLM_API_KEY)*. Chế độ này miễn phí và đủ để demo.

Muốn chatbot hiểu câu hỏi tự nhiên và tự viết câu trả lời bằng Claude thì cần một **API key** của Anthropic. Gọi API phải trả tiền: không có gói dùng thử miễn phí, nạp tối thiểu 5 USD (chi phí ở mục 7).

Các lệnh bên dưới chạy trong cmd, ở **thư mục gốc** (thư mục có file `docker-compose.yml`).

## 1. Tạo tài khoản Claude Console

Vào https://platform.claude.com, đăng ký hoặc đăng nhập.

Console là tài khoản dành cho lập trình viên, tính tiền riêng với ứng dụng chat claude.ai. Gói Free hay Pro trên claude.ai **không** kèm tiền để gọi API.

## 2. Nạp credit

1. Mở https://platform.claude.com/spending/billing và mua credit. Mức thấp nhất là 5 USD, trả bằng thẻ tín dụng quốc tế.
2. Chưa nạp thì chatbot vẫn báo lỗi dù key đúng (log ghi `credit balance is too low`).
3. Credit là tiền trả trước: dùng hết thì chatbot báo lỗi chứ không trừ thêm tiền. Nếu trang thanh toán có tùy chọn tự động nạp lại (auto-reload), hãy để tắt.
4. Muốn chặn thêm, đặt hạn mức theo tháng ở https://platform.claude.com/spending/spend-limits: bấm **Set limit** (hoặc **Adjust limit**) cạnh **Monthly spend limit**.

## 3. Tạo API key

1. Mở https://platform.claude.com/keys/api-keys, bấm **Create key**. Nếu hộp thoại hỏi cách kết nối, chọn **Somewhere else** hoặc **Continue with an API key**.
2. Đặt tên dễ nhận ra, ví dụ `foodexpress-demo`, rồi chọn:
   - **Expires**: thời hạn của key. Chọn vừa đủ tới hết buổi demo; không đổi được sau khi tạo.
   - **Linked account**: chọn tên của bạn (có chữ **(you)**).
   - **Scope**: chọn một workspace, ví dụ workspace mặc định. **Không chọn Organization**: key loại này bắt mỗi lần gọi phải ghi kèm mã workspace, AI service không gửi mã đó nên chatbot sẽ lỗi.
3. Key bắt đầu bằng `sk-ant-` và **chỉ hiện một lần**. Chép ngay sang mục 4. Lỡ đóng mất thì tạo key mới.

## 4. Ghi key vào `.env`

```bat
notepad .env
```

Sửa 2 dòng sau, thay `sk-ant-...` bằng nguyên key vừa chép. Không thêm dấu cách hay dấu ngoặc kép:

```ini
LLM_PROVIDER=anthropic
LLM_API_KEY=sk-ant-...
```

- Để `LLM_PROVIDER=auto` như file mẫu cũng được: key bắt đầu bằng `sk-ant-` được tự nhận là Claude.
- `LLM_MODEL` để trống là dùng **Claude Opus 5.5** (`claude-opus-5-5`). Muốn rẻ hơn 40 lần và thường nhanh hơn thì ghi `LLM_MODEL=claude-haiku-5-5` (Claude Haiku 5.5). So sánh giá ở mục 7.
- `LLM_BASE_URL` để trống, `LLM_TIMEOUT_SECONDS` giữ 12.
- Lưu file (Ctrl+S) rồi đóng Notepad.

## 5. Khởi động lại AI service

```bat
docker compose up -d --build ai-service
```

- Bản code này có thêm thư viện `anthropic`, nên lần đầu phải có `--build` để cài vào image. Những lần sau, khi chỉ sửa `.env`, chạy lại đúng lệnh này cũng được: build lại rất nhanh.
- **Không** dùng `docker compose restart ai-service`: lệnh đó giữ cấu hình cũ, không đọc lại `.env`.
- Không cần tắt backend hay web.

## 6. Kiểm tra

1. Mở http://localhost:8000/chat/status. Cấu hình đúng thì thấy:

   ```json
   {"mode":"LLM","provider":"anthropic","model":"claude-opus-5-5","apiKeyConfigured":true}
   ```

   Trang này không bao giờ hiện key. Còn `"mode":"MOCK"` nghĩa là AI service chưa nhận key: kiểm tra lại `.env` (đã lưu chưa, có đúng thư mục gốc không) rồi chạy lại mục 5.
2. Đăng nhập web bằng tài khoản khách, mở chatbot và hỏi thử, ví dụ "Gợi ý món cơm dưới 50k". Câu trả lời không còn dòng *(Chế độ Mock ...)*. Mỗi câu có thể mất vài giây.
3. Tiền đã dùng xem ở trang Usage: https://platform.claude.com/spending/api-usage.

## 7. Chi phí (ước tính)

Mỗi câu hỏi gửi kèm tối đa 40 món trong thực đơn và 8 tin nhắn gần nhất. Tính ra khoảng 4.000–5.000 token đầu vào và vài trăm token đầu ra, gồm cả phần Claude suy nghĩ trước khi trả lời. Đây là ước tính; số thật xem ở trang Usage.

| `LLM_MODEL` | Giá mỗi 1 triệu token (vào / ra) | Mỗi câu hỏi | 5 USD hỏi được khoảng |
|---|---|---|---|
| để trống (`claude-opus-5-5`) | 4 USD / 20 USD | 0,02–0,04 USD | 150 câu |
| `claude-haiku-5-5` | 0,10 USD / 0,50 USD | dưới 0,001 USD | vài nghìn câu |

Một buổi demo hỏi khoảng 20–30 câu: dùng Opus 5.5 hết khoảng 1 USD, dùng Haiku 5.5 chưa tới 0,05 USD.

## 8. Chatbot báo lỗi

Khi gọi Claude lỗi, chatbot trên web hiện *"Nhà cung cấp AI tạm thời không phản hồi hợp lệ, vui lòng thử lại sau."* hoặc báo quá thời gian chờ. Lý do thật nằm trong log của AI service:

```bat
docker compose logs --tail 30 ai-service
```

| Log có | Nguyên nhân | Cách xử lý |
|---|---|---|
| `status=401`, `authentication_error` | Key sai, thiếu ký tự, đã bị xóa hoặc hết hạn | Chép lại key, hoặc tạo key mới (mục 3), rồi chạy lại mục 5 |
| `credit balance is too low` | Chưa nạp hoặc đã hết credit | Nạp thêm (mục 2) |
| `You have reached your specified API usage limits` | Chạm hạn mức tự đặt ở mục 2 | Tăng hạn mức ở trang Spend limits |
| `status=404`, `not_found_error` | Tên model trong `LLM_MODEL` sai | Để trống `LLM_MODEL`, hoặc ghi đúng `claude-haiku-5-5` |
| `status=429` | Gọi quá dồn dập. Nếu thông báo có chữ `usage limits` thì tài khoản đã chạm hạn mức chi tiêu tháng | Chờ một lúc rồi hỏi lại. Chạm hạn mức tháng thì xem trang Limits: https://platform.claude.com/spending/rate-limits |
| `status=529`, `overloaded_error` | Claude đang quá tải | Hỏi lại sau ít phút |
| `LLM timeout` | Claude trả lời chậm hơn `LLM_TIMEOUT_SECONDS` | Tăng `LLM_TIMEOUT_SECONDS`, tối đa 15 (backend chỉ chờ 16 giây), rồi chạy lại mục 5. Hoặc dùng `claude-haiku-5-5` |
| `stop_reason=refusal` | Claude từ chối trả lời câu này | Hỏi theo cách khác |
| `LLM network error` | Máy không ra được Internet, hoặc mạng chặn `api.anthropic.com` | Kiểm tra mạng. Wi-Fi trường chặn thì phát Wi-Fi từ điện thoại |

## 9. Giữ key an toàn

- Ai có key là dùng được credit của bạn. Key chỉ nằm trong file `.env` của máy chạy AI service. File `.env` đã có trong `.gitignore` nên không bị commit.
- Không gửi key lên nhóm chat chung hay GitHub, không chụp màn hình có key. Không ghi key vào code web hay app Android (xem [api/ai-chatbot-integration.md](api/ai-chatbot-integration.md)).
- Bạn khác cầm máy đi demo: nhắn riêng key, hoặc tạo cho máy đó một key riêng để thu hồi riêng.
- Sau buổi demo, hoặc khi nghi bị lộ: vô hiệu hóa hoặc xóa key ở https://platform.claude.com/keys/api-keys. Cần dùng tiếp thì tạo key mới.
