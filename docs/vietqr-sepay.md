# Thanh toán VietQR qua SePay

Cách trả tiền thứ tư trên web: khách quét mã VietQR bằng ứng dụng ngân hàng, SePay báo tiền vào qua webhook, máy chủ tự xác nhận đơn.
Người phụ trách: Khang (package `payment`).

## Luồng chạy

1. Khách chọn VietQR, bấm Đặt hàng. Đơn ở `PENDING_PAYMENT`, giao dịch `PENDING`. Quán chưa thấy đơn, chưa mời tài xế.
2. Trang `/orders/{id}/vietqr` hiện mã QR, số tài khoản, số tiền, nội dung chuyển khoản (= mã đơn) và đồng hồ 15 phút.
3. Tiền vào tài khoản, SePay gọi `POST /api/payments/vietqr/ipn`. Đúng hết thì đơn sang `PLACED`, báo quán và mời tài xế như đơn COD.
4. Trang của khách hỏi máy chủ 3 giây một lần, thấy đơn đã xác nhận thì chuyển sang trang đặt hàng thành công.

## Xử lý webhook

| Trường hợp | Kết quả |
|---|---|
| Thiếu hoặc sai chữ ký, chưa cấu hình khóa | 401, không ghi gì |
| Tiền ra, tài khoản khác, bản gửi thử của SePay (`id` = 0) | 200, bỏ qua |
| SePay gửi lại giao dịch đã nhận (trùng `id`) | 200, không xử lý lần hai |
| Đúng mã đơn, đúng số tiền, đơn còn chờ | Xác nhận đơn |
| Sai số tiền | Đơn vẫn chờ, khoản tiền vào danh sách của admin |
| Đơn đã hủy vì quá hạn, đơn đã trả rồi, không thấy mã đơn | Đơn giữ nguyên, khoản tiền vào danh sách của admin |

- Chữ ký: HMAC-SHA256 của `{X-SePay-Timestamp}.{thân yêu cầu nguyên văn}`, so với `X-SePay-Signature: sha256=<hex>`.
- Mã đơn tìm trong nội dung chuyển khoản bằng mẫu `FD` + 12 chữ số, vì ngân hàng hay chèn thêm chữ.
- Tài khoản nhận so với cả `accountNumber` và `subAccount` (tài khoản ảo).
- Dòng giao dịch bị khóa (`FOR UPDATE`) trước khi xử lý, nên hai webhook hoặc webhook và tác vụ hết hạn không chen vào nhau.

## Hết hạn và trả lại tiền

- Quá 16 phút chưa có tiền thì tác vụ mỗi phút hủy đơn (15 phút cho khách, thêm 1 phút cho webhook tới chậm).
- SePay không có API hoàn tiền và không cho biết số tài khoản người chuyển. Admin gọi khách, tự chuyển trả, rồi bấm **Đã trả lại tiền**.
- Trang admin **Đơn toàn sàn**, tab **Chuyển khoản cần xử lý** gộp hai loại: tiền không khớp đơn, và đơn đã trả tiền rồi bị hủy.
- Yêu cầu hoàn tiền VietQR không đi qua tác vụ gửi VNPay, MoMo. Để chung thì 50 yêu cầu VietQR chờ lâu sẽ chiếm hết lượt gửi.

## API

| API | Ai gọi | Kết quả |
|---|---|---|
| `POST /api/orders` với `paymentMethod: "VIETQR"` | Khách | 201, `paymentUrl` null; chưa cấu hình thì 409, giỏ giữ nguyên |
| `GET /api/orders/{id}/vietqr` | Chủ đơn | `orderId, orderCode, orderStatus, cancelReason, amount, bank, accountNumber, accountName, content, qrUrl, remainingSeconds, heldAmount`; đơn không dùng VietQR thì 404 |
| `POST /api/payments/vietqr/ipn` | SePay | `{"success": true}` |
| `GET /api/admin/vietqr/transfers?page&size` | Admin | Trang các khoản cần trả lại, cũ nhất trước |
| `POST /api/admin/vietqr/transfers/{id}/returned` | Admin | 204; đã xử lý rồi thì 409 |

`heldAmount` là tổng tiền khách đã chuyển cho đơn này nhưng không khớp và chưa được trả lại (không có thì null).

Database (`V20261227_01__thanh_toan_vietqr.sql`): thêm `VIETQR` vào `orders.payment_method`, `payments.method`; bảng `vietqr_transfers` lưu mỗi lần tiền vào, `sepay_id` là duy nhất.

## Điểm yếu đã biết

- Trả lại tiền phải làm bằng tay.
- SePay khuyên từ chối thông báo cũ hơn 5 phút. Hệ thống không làm vậy vì tài liệu không nói lần gửi lại có được ký lại hay không, từ chối thì có thể mất thông báo tiền thật. Gửi lại y nguyên một thông báo cũ thì bị chặn nhờ `sepay_id`.
- Mọi khoản tiền vào tài khoản này đều được ghi lại, nên cần dùng tài khoản riêng để nhận tiền đơn hàng.
- Ảnh mã QR lấy từ `vietqr.app`. Không tải được ảnh thì khách vẫn chuyển được theo số tài khoản, số tiền, nội dung ghi trên trang.
