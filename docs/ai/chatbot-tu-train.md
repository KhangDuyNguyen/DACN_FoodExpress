# Chatbot tự train (Khang, tuần 11)

Chatbot trả lời bằng mô hình nhóm tự huấn luyện, chạy ngay trong `ai-service`: không gọi API bên ngoài, không cần API key, không tốn tiền.

> **Lưu ý trung thực:** đây là mô hình **phân loại ý định**, không phải mô hình ngôn ngữ như ChatGPT hay Claude.
> Nó không tự viết câu; câu trả lời ghép từ dữ liệu trong database và mẫu câu soạn sẵn.
> Câu huấn luyện do nhóm tự soạn (có dùng công cụ AI hỗ trợ), **không phải** câu hỏi của khách thật.

## 1. Bật và tắt

Trong file `.env` ở thư mục gốc:

```
LLM_PROVIDER=local
```

Backend và `ai-service` cùng đọc biến này. Sửa xong chạy `docker compose up -d --build ai-service` và khởi động lại backend.
Kiểm tra: mở `http://localhost:8000/chat/status`, thấy `"mode":"LOCAL"`. Trên web, hộp chat chỉ hiện nhãn khi chạy chế độ khác (`MOCK Dev` hoặc tên nhà cung cấp).

Muốn quay lại LLM có phí: `LLM_PROVIDER=auto` và điền `LLM_API_KEY` (xem [chatbot-claude.md](../chatbot-claude.md)).
Bản production (`CHAT_POLICY=production`) cần thêm `CHAT_LIVE_ENABLED=true`, không cần key hay hạn mức lượt hỏi.

## 2. Một câu hỏi đi qua đâu

```
Khách: "món cay dưới 50k"
  -> Backend ChatService: đọc thực đơn từ MySQL, gửi câu hỏi + thực đơn sang ai-service
  -> intent_model.py: đoán ý định = tim_mon (kèm độ tin cậy)
  -> local_chat.py: lọc giá <= 50.000đ, chấm điểm món, lấy tối đa 4 món
  -> Backend: kiểm tra lại từng món với database rồi trả về web
```

| Ý định | Ví dụ | Ai trả lời, từ đâu |
|---|---|---|
| `tim_mon` | món cay dưới 50k; có phở không | ai-service, từ thực đơn backend gửi |
| `don_hang` | đơn của tôi đâu | Backend, đơn chưa xong gần nhất **của chính khách đó** |
| `quan_mo` | quán nào đang mở | Backend, bảng `restaurants` |
| `phi_giao` | phí ship bao nhiêu | Backend, quy tắc đang bật trong `delivery_fee_rules` |
| `thanh_toan`, `huy_don`, `khuyen_mai`, `chao_hoi`, `cam_on`, `ngoai_le` | trả bằng MoMo được không | Mẫu câu trong `FIXED_REPLIES` |

ai-service chỉ đoán ý, không nhận dữ liệu đơn hàng của khách.
Độ tin cậy dưới 0,35 mà câu cũng không nhắc món nào thì bot nói chưa hiểu và gợi ý cách hỏi.

## 3. Mô hình học như thế nào

1. **Dữ liệu:** `ai-service/app/data/chat_intents_train.csv`, 648 câu, 10 ý định. Câu được bỏ dấu trước nên gõ có dấu hay không đều như nhau.
2. **TF-IDF:** đổi câu thành dãy số. Từ hay gặp ở mọi câu ("có", "không") điểm thấp, từ đặc trưng ("ship", "hủy") điểm cao.
   Dùng cả cụm 1–2 từ và cụm 2–4 ký tự; cụm ký tự giúp chịu được viết tắt và gõ sai.
3. **Hồi quy logistic** (`SGDClassifier(loss="log_loss")`): học trọng số của từng từ với từng ý định, cho ra xác suất mỗi ý định.

Huấn luyện mất chưa tới 1 giây, nên service tự học khi nhận câu hỏi đầu tiên sau khi khởi động, không cần lưu file mô hình.
**Dạy thêm câu mới:** thêm dòng `ý_định,câu hỏi` vào file CSV rồi khởi động lại `ai-service`.

## 4. Chấm điểm món

Mỗi từ khách nói: có trong **tên món** 3 điểm, trong **loại món** 2 điểm, trong **mô tả** 1 điểm. Bỏ các món có điểm từ một nửa món cao nhất trở xuống.

- `RELATED_WORDS`: khách nói theo nhu cầu, thực đơn ghi tên món. Nói "cay" thì tìm cả "kimchi", "bún bò Huế", "tom yum".
- Gõ có dấu thì so có dấu, để "cá" không lẫn với "cà phê".
- "không cay" thì bỏ các món cay.
- Khách chỉ nói giá ("dưới 60k thôi") thì dùng lại món ở câu hỏi trước.

## 5. Độ chính xác

Chạy lại trong thư mục `ai-service`: `python -m scripts.evaluate_chat_intent`

| Thuật toán (kiểm định chéo 5 phần trên tập train) | Accuracy | Macro-F1 |
|---|---:|---:|
| Naive Bayes | 0,787 | 0,790 |
| Linear SVM | 0,818 | 0,827 |
| **Hồi quy logistic (được chọn)** | **0,809** | **0,817** |

Linear SVM nhỉnh hơn khoảng 1 điểm phần trăm nhưng không cho xác suất. Bot cần xác suất để biết lúc nào mình không chắc, nên chọn hồi quy logistic.

Trên **tập kiểm tra 100 câu viết riêng** (`ai-service/tests/data/chat_intents_test.csv`, không trùng câu train): **93%**.

Đọc hai con số này thế nào cho đúng: 81% là mức thận trọng hơn. 93% có thể hơi lạc quan vì câu kiểm tra cũng do cùng người soạn.
Các ý nghiệp vụ (đơn hàng, quán mở, phí giao, thanh toán) nhận tốt hơn; câu lạc đề khó nhất vì có thể là bất cứ chuyện gì.

## 6. Hạn chế

1. Không trò chuyện tự do, mỗi câu chỉ hiểu **một** ý. "Hủy đơn rồi gợi ý món khác" thì chỉ trả lời một phần.
2. Chỉ nhớ câu hỏi ngay trước, và chỉ khi khách nói thêm mức giá.
3. `RELATED_WORDS` do người viết tay. Thực đơn có món mới lạ thì phải bổ sung.
4. Hướng phát triển: lưu câu bot không hiểu để gán nhãn và train lại bằng câu của khách thật, hoặc fine-tune một mô hình ngôn ngữ nhỏ.
