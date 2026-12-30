# Thanh toán VietQR qua SePay

Cách trả tiền thứ tư trên web: khách quét mã VietQR bằng ứng dụng ngân hàng, SePay báo tiền vào qua webhook, máy chủ tự xác nhận đơn.
Người phụ trách: Khang (package `payment`).

Muốn bật để chạy thử thì đọc mục [Bật VietQR từng bước](#bật-vietqr-từng-bước).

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
- App tài xế chưa nhận ra VietQR: màn hình đơn báo chưa xác định được số tiền cần thu, dù khách đã trả đủ. App khách trên Android chưa có lựa chọn VietQR.

## Bật VietQR từng bước

Đây là chế độ thử của SePay (Test mode): tài khoản và tiền đều là giả. Làm một lần, các lần sau chỉ cần bước 5 và 6. Các lệnh gõ trong Command Prompt (cmd).

1. **Mở Test mode.** Đăng ký, đăng nhập ở [my.sepay.vn](https://my.sepay.vn), rồi bật **Test mode** ở thanh bên trái (hình ống nghiệm). Có dải màu vàng là đang ở chế độ thử.
2. **Tạo tài khoản ngân hàng thử.** Test mode → **Bank Accounts** → **Add New**, chọn MBBank hoặc ACB. SePay cấp số tài khoản 10 chữ số, chép lại. Không chọn OCB, KienLongBank, MSB, BIDV vì bốn ngân hàng này bắt buộc dùng tài khoản ảo.
3. **Tạo webhook.** Test mode → **Tích hợp Webhook** → **Thêm webhook**:
   - **Cơ bản**: cách nhận sự kiện chọn **Nhận qua SePay CLI**, loại sự kiện **Tiền vào**, định dạng **JSON**, bật tự gửi lại khi máy chủ lỗi.
   - **Tài khoản**: chọn **Tất cả tài khoản**. Không bật **Chỉ gửi khi có mã thanh toán**, để tiền ghi sai nội dung vẫn tới được danh sách của admin.
   - **Bảo mật**: chọn **HMAC-SHA256**, bấm nút tạo khóa, chép **Secret Key**.
   - Bấm **Thêm**. SePay hiện lệnh `sepay webhook listen --webhook ...`, chép mã webhook trong lệnh đó.
4. **Điền cấu hình.** Trong file `.env` ở thư mục gốc (không commit, không gửi cho ai):

   ```
   VIETQR_BANK=MBBank
   VIETQR_ACCOUNT_NUMBER=số tài khoản ở bước 2
   VIETQR_ACCOUNT_NAME=TEN CHU TAI KHOAN VIET KHONG DAU
   SEPAY_WEBHOOK_SECRET=Secret Key ở bước 3
   ```

   Trong file `web/.env.local` (chưa có thì tạo mới):

   ```
   VITE_VIETQR_SANDBOX_ENABLED=true
   ```

   Tắt rồi chạy lại cả backend và web. Lần đầu chạy, backend tự thêm bảng `vietqr_transfers`.
5. **Nối SePay với máy mình.** Cài và đăng nhập một lần:

   ```bat
   npm install -g sepay-cli
   sepay login
   ```

   Trình duyệt mở ra thì nhập mã đang hiện trong cửa sổ lệnh, bấm **Tiếp tục**. Sau đó chạy lệnh dưới, thay `MA_WEBHOOK` bằng mã ở bước 3, và để cửa sổ này mở suốt lúc dùng:

   ```bat
   sepay webhook listen --webhook MA_WEBHOOK --forward localhost:8080/api/payments/vietqr/ipn
   ```
6. **Thử một đơn.** Đặt đơn, chọn VietQR, để nguyên trang quét mã. Trong SePay mở Test mode → **Mô phỏng giao dịch**: chọn tài khoản thử, **Tiền vào**, gõ đúng số tiền và nội dung ghi trên trang, rồi gửi. Trang của khách tự chuyển sang "Đặt hàng thành công".

Ở chế độ thử, ứng dụng ngân hàng thật quét mã sẽ báo không có tài khoản này. Lúc demo dùng **Mô phỏng giao dịch** thay cho việc quét.

| Gặp | Xử lý |
|---|---|
| Trang Thanh toán không có lựa chọn VietQR | `web/.env.local` chưa có dòng ở bước 4, hoặc chưa chạy lại web |
| "Hệ thống chưa cấu hình VietQR" | Thiếu một trong bốn dòng trong `.env`, hoặc chưa chạy lại backend |
| Cửa sổ `webhook listen` hiện `401` | `SEPAY_WEBHOOK_SECRET` khác Secret Key của webhook |
| Hiện `404` | Gõ sai đường dẫn sau `--forward` |
| Hiện `not responding` | Backend chưa chạy |
| Hiện `200` mà đơn vẫn chờ | Sai số tiền hoặc nội dung: xem tab **Chuyển khoản cần xử lý**. Tab đó không có gì thì số tài khoản trong `.env` khác tài khoản thử |

**Nhận tiền thật** cần thêm: tài khoản ngân hàng thật đã nối với SePay, và webhook gọi thẳng tới máy chủ như mục dưới. Lệnh `sepay webhook listen` chỉ chạy ở chế độ thử. Không dùng VietinBank cá nhân, vì ngân hàng này bắt buộc nội dung có chữ `SEVQR`.

## Bật trên foodexpress.cloud

Mặc định VietQR tắt ở bản deploy. Máy chủ có địa chỉ công khai nên SePay gọi thẳng tới, không cần `sepay webhook listen`. Số bước nhắc tới dưới đây là của mục [Bật VietQR từng bước](#bật-vietqr-từng-bước).

1. **Cập nhật database trước.** Flyway trên máy chủ mặc định tắt, nên phải chạy `V20261227_01__thanh_toan_vietqr.sql` theo cách nhóm vẫn chạy migration. Thiếu bước này thì đặt đơn VietQR và tab **Chuyển khoản cần xử lý** sẽ báo lỗi.
2. **Sửa webhook trên SePay.** Ở bước 3, cách nhận sự kiện chọn **Gửi tới URL của tôi**, điền `https://foodexpress.cloud/api/payments/vietqr/ipn`. Các mục khác giữ nguyên.
3. **Điền cấu hình.** Trong file env riêng của máy chủ, thêm bốn dòng `VIETQR_BANK`, `VIETQR_ACCOUNT_NUMBER`, `VIETQR_ACCOUNT_NAME`, `SEPAY_WEBHOOK_SECRET` như bước 4, và `VITE_VIETQR_SANDBOX_ENABLED=true`. File `deploy/v2/compose.base.yml` đọc các dòng này.
4. **Dựng lại image web.** Lựa chọn VietQR có hiện hay không được quyết định lúc dựng, không phải lúc chạy. Dựng bằng `web/Dockerfile` thì bước 3 là đủ. Dựng bằng `images/web/Dockerfile` (chép sẵn thư mục `dist`) thì phải đặt `VITE_VIETQR_SANDBOX_ENABLED=true` trước khi chạy `npm run build`.
5. Chạy lại backend và web, rồi thử một đơn như bước 6.

Muốn tắt thì đổi `VITE_VIETQR_SANDBOX_ENABLED` về `false` và dựng lại web. Giữ bốn dòng còn lại tới khi không còn đơn VietQR nào chờ tiền, vì thiếu khóa thì máy chủ từ chối mọi webhook.

Không tách phần này ra một file compose mới: `tools/renewal/v2_guard.py` chỉ nhận đúng danh sách file compose đã duyệt, thêm file thì việc gia hạn chứng chỉ HTTPS sẽ lỗi.
