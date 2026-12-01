# Kế hoạch và API contract tuần 7 — phần của Khang

- Tuần 7 (23–28/11), thứ Bảy 28/11 là mốc MVP. Đóng băng code 09/12.
- Người dùng yêu cầu ngày 26/11: làm phần của Khang cho đến khi xong. Phần còn lại theo `CLAUDE.md` và phân công của Dưỡng ("giỏ hàng và đặt hàng dùng `menu_item_id` và `option_id`"):
  - **M.** Tùy chọn món (size, topping…) trong giỏ và đơn.
  - **N.** Hoàn tiền VNPay khi đơn đã trả tiền bị hủy.
  - **O.** Thanh toán MoMo sandbox.
- Cả tuần 7 làm trên **1 nhánh** `feature/khang-tuan07-hoan-thien`, đã gộp sẵn J, L, K (chưa có PR riêng). Người dùng chỉ cần mở 1 PR. Mỗi module vẫn là các commit riêng.

## Module M. Tùy chọn món trong giỏ và đơn

Bảng có sẵn từ V1: `option_groups` (`is_required`, `min_select`, `max_select`), `options` (`extra_price`, `is_available`), `cart_item_options`, `order_item_options` (lưu tên và giá tùy chọn lúc đặt). Bảng menu là của Dưỡng: chỉ **đọc**.

API đổi (chỉ thêm trường):

| Method | URL | Thay đổi |
|---|---|---|
| POST | `/api/cart/items` | Body thêm `optionIds` (không bắt buộc, mặc định rỗng) |
| GET | `/api/cart` (và mọi API trả giỏ) | Mỗi dòng thêm `options: [{ id, name, extraPrice }]`; `unitPrice` = giá món + tổng giá tùy chọn |
| GET | chi tiết đơn (khách, quán, admin) | Mỗi món thêm `options: [{ name, extraPrice }]` (lấy từ `order_item_options`) |

Luật khi thêm vào giỏ:
- Mỗi `optionId` phải thuộc đúng món đó, đang bán, không trùng → sai thì 400.
- Mỗi nhóm: số tùy chọn chọn phải nằm trong [tối thiểu, `max_select`], trong đó tối thiểu = `max(min_select, 1)` nếu nhóm **bắt buộc**, ngược lại là 0 → sai thì 400 kèm tên nhóm, ví dụ "Vui lòng chọn Size".
- Cùng món, cùng ghi chú **và cùng bộ tùy chọn** thì cộng dồn số lượng; khác thì thành dòng mới.
- **Không tin giá client:** giá tùy chọn đọc từ DB mỗi lần xem giỏ và khi đặt hàng.
- Tùy chọn ngừng bán sau khi đã nằm trong giỏ → dòng đó `isAvailable = false` (giỏ hiện "đã hết"), đặt hàng trả 409.
- Quán xóa hẳn tùy chọn (dòng `cart_item_options` tự xóa theo) hoặc đổi luật nhóm sau khi khách đã thêm → lúc đặt hàng kiểm tra lại bằng **đúng luật lúc thêm** (`OptionRules`), sai thì 409 kèm lý do, bảo khách xóa món và thêm lại.

Khi đặt hàng: `order_items.unit_price` = giá món + giá tùy chọn lúc đặt; từng tùy chọn ghi 1 dòng `order_item_options` (tên, giá lúc đặt), nên menu đổi sau này không làm đổi đơn cũ.

Web:
- Giỏ hàng, thanh toán, theo dõi đơn, admin xem đơn: hiện tùy chọn dưới tên món.
- Trang chi tiết quán (của Dưỡng): món có nhóm tùy chọn thì bấm "+ Thêm" mở hộp chọn tùy chọn rồi mới thêm. Hộp chọn là component riêng `components/cart/OptionPicker.tsx`; trong trang của Dưỡng chỉ sửa tối thiểu chỗ gọi thêm vào giỏ — nhắn Dưỡng biết.
- Trang đơn của quán (của Điệp): hiện tùy chọn dưới tên món (sửa tối thiểu, nhắn Điệp biết) — quán cần biết size/topping để làm món.

Test: thiếu nhóm bắt buộc → 400; chọn quá `max_select` → 400; tùy chọn của món khác → 400; giá dòng = giá món + tùy chọn; cùng bộ tùy chọn thì cộng dồn, khác thì tách dòng; đặt hàng lưu `order_item_options` và chi tiết đơn có tùy chọn; tùy chọn ngừng bán → đặt hàng 409.

### Kết quả Module M (27/11)

- Backend: `OptionRules` (luật chọn, unit test 8 ca), `CartOptionsIntegrationTest` (6 ca, viết trước và chạy đỏ trước khi code). Toàn bộ backend 1075/1075 test xanh.
- Web: `OptionPicker` (radio cho nhóm bắt buộc chọn 1, checkbox cho nhóm chọn nhiều, tùy chọn hết thì khóa, giá cộng dồn trên nút). `npm run build` không lỗi. Đã thử trên app thật: chọn "Thêm cơm" + "Trứng ốp la" → trang thanh toán hiện đúng tùy chọn và giá.
- Cần nhắn bạn khác:
  - **Dưỡng**: (1) `RestaurantDetail.tsx` sửa tối thiểu: món có nhóm tùy chọn thì mở hộp chọn. (2) **Lỗi có sẵn trên `main`**: `MerchantMenuRepository.isOwner` (dòng 33) dùng `m.user_id`, bảng `merchants` không có cột này (cột đúng là `owner_user_id`) → mọi API quản lý menu của chủ quán (`/api/merchant/restaurants/{id}/...`) trả 500, chủ quán không tạo được nhóm tùy chọn. (3) Seed chưa có tùy chọn nào: nên thêm dữ liệu mẫu tùy chọn cho demo.
  - **Điệp**: `MerchantOrdersPage.tsx` sửa tối thiểu: hiện tùy chọn dưới tên món, sửa `key` của danh sách món (1 món có thể nằm ở nhiều dòng). Nút "+ Thêm" ở khối "Gợi ý cho bạn" thêm món không kèm tùy chọn: món có nhóm bắt buộc sẽ báo lỗi "Vui lòng chọn…", nên chuyển khách sang trang quán (`highlightItem`) để chọn.

## Module N. Hoàn tiền VNPay

`TODO(khang)` từ tuần 5–6: đơn đã trả tiền VNPay mà bị hủy (khách hủy lúc chờ xác nhận, quán hủy, hoặc tiền về sau khi đơn đã hủy) thì phải trả lại tiền. Dùng bảng `refunds` có sẵn và API hoàn tiền của VNPay (`vnp_Command=refund`, cùng địa chỉ với `querydr`; thứ tự trường trong chuỗi ký theo tài liệu đã đọc ở tuần 5).

- Khi đơn sang `CANCELLED` mà có giao dịch VNPay `SUCCESS`: trong **cùng transaction** hủy đơn, ghi 1 dòng `refunds` (`PENDING`, số tiền = số tiền đã trả, lý do = lý do hủy). Tiền về sau khi đơn đã hủy (IPN đến muộn) cũng ghi 1 dòng như vậy.
- **Chỉ tác vụ định kỳ của L (mỗi phút) gửi yêu cầu hoàn tiền** sang VNPay: hủy đơn không phải chờ gọi mạng, lỗi mạng thì phút sau tự gửi lại. Hoàn toàn phần (`vnp_TransactionType=02`), gửi kèm `vnp_TransactionNo` lấy từ dữ liệu VNPay đã lưu lúc thanh toán thành công.
- Theo bảng mã của tài liệu refund: `00` (nhận yêu cầu) và `94` (đã gửi yêu cầu trước đó, VNPay đang xử lý) → `refunds.COMPLETED`, `payments.REFUNDED`; `91` (không thấy giao dịch), `95` (giao dịch không thành công bên VNPay) → `REJECTED`, ghi log để admin xử lý tay; còn lại (lỗi mạng, sai chữ ký phản hồi, `99`...) → giữ `PENDING`, lần sau gửi lại.
- Chi tiết đơn thêm `paymentStatus`: `PENDING` / `SUCCESS` / `FAILED` / `REFUNDING` (đang chờ hoàn) / `REFUNDED` / `REFUND_FAILED` (VNPay từ chối hoàn); COD = `null`. Web hiện "đã thanh toán", "đang hoàn tiền", "đã hoàn tiền".

### Kết quả Module N (27/11)

- `RefundService` (ghi yêu cầu khi hủy, gửi định kỳ), `RefundRepository`, `VnPayClient.refund`, chuỗi ký refund trong `VnPaySigner`. Test: chữ ký refund tính độc lập bằng openssl, nội dung yêu cầu refund (`VnPayClientTest`), 6 ca tích hợp (khách hủy, quán hủy, VNPay từ chối, lỗi mạng giữ PENDING, mã 94, tiền về sau khi đơn đã hủy, COD không hoàn).
- Sửa tối thiểu 2 test có sẵn vì `OrderManagementService` / `OrderDetailResponse` có thêm tham số: `MerchantOrderControllerWebMvcTest`, `OrderEventListenerTest` (của Điệp, nhắn Điệp biết).

## Module O. Thanh toán MoMo sandbox

Nguồn: tài liệu MoMo API v2. Trang developers.momo.vn chặn truy cập từ máy này (403) nên đọc bản lưu trên web.archive.org: One-Time Payments (05/12/2025), Payment Notification (23/03/2025), Check Transaction Status (14/03/2026), Reverse & Refund (14/12/2025), List Result Codes (24/05/2026); đối chiếu thêm mã mẫu chính thức github.com/momo-wallet/payment (`python/MoMo.py`, `php/PayMoMo/ipn_momo.php`). Mọi chuỗi ký đều HMAC-SHA256, dạng `accessKey=..&amount=..&...` theo đúng danh sách trường của từng API (xếp theo tên a-z).

| Bước | API MoMo | Cách làm |
|---|---|---|
| Tạo giao dịch | `POST {api}/create`, `requestType=captureWallet` | `orderId` = mã đơn, `amount` = tổng đơn (đồng, kiểu số). Gọi **trong** transaction đặt hàng: MoMo từ chối (`resultCode ≠ 0`) hoặc chưa cấu hình → 409, cả đơn rollback, giỏ còn nguyên. Thành công → trả `payUrl` để web chuyển khách sang MoMo. |
| IPN | MoMo `POST` JSON tới `ipnUrl` | Kiểm tra chữ ký → mã đối tác → giao dịch → số tiền → đã xử lý chưa, rồi **trả 204** (tài liệu yêu cầu). Sai thì chỉ ghi log. |
| Trang quay về | `GET /payment/momo-return?...` (cùng chữ ký với IPN) | Sai chữ ký → 400. Giao dịch còn chờ thì hỏi MoMo (`POST {api}/query`) rồi cập nhật — chạy localhost MoMo không gọi IPN tới được. |
| Đơn chờ quá lâu | `query` | Mỗi phút hỏi MoMo các giao dịch chờ quá 16 phút; chỉ hủy khi MoMo trả mã thất bại cuối cùng (vd `1005` hết hạn), còn `1000` (đang chờ khách) thì để nguyên. |
| Hoàn tiền | `POST {api}/refund` | Dùng chung `RefundService`. `orderId` mới `RF{id}-{mã đơn}`, `requestId` cố định (gửi lại vẫn là 1 yêu cầu), `transId` lấy từ IPN/query đã lưu. `0` → xong; `1081`, `1088` → từ chối; còn lại → gửi lại. |

Mã kết quả (bảng List Result Codes): `0` thành công, `9000` đã xác nhận (thanh toán 1 bước coi như thành công) → đã trả; `1001–1007`, `1017`, `1026`, `4001`, `4002`, `4100` (Final Status = Yes) → không trả, hủy đơn; còn lại (`1000`, `7000`, `7002`, lỗi hệ thống) → để nguyên, hỏi lại sau.

Cấu hình (`application.yml`, đọc từ `.env`): `MOMO_PARTNER_CODE`, `MOMO_ACCESS_KEY`, `MOMO_SECRET_KEY`; tùy chọn `MOMO_API_URL` (mặc định `https://test-payment.momo.vn/v2/gateway/api`), `MOMO_REDIRECT_URL`, `MOMO_IPN_URL` (phải là URL công khai, vd ngrok, thì MoMo mới gọi IPN được).

Web: thêm lựa chọn "Thanh toán qua ví MoMo" ở trang thanh toán; trang `PaymentReturn` dùng chung cho VNPay và MoMo (`/payment/vnpay-return`, `/payment/momo-return`).

### Kết quả Module O (27/11)

- Test viết trước và chạy đỏ trước khi code: `MomoSignerTest` (3, giá trị mong đợi tính bằng openssl), `MomoClientTest` (3), `MomoPaymentIntegrationTest` (9: tạo đơn, MoMo từ chối tạo → rollback, IPN thành công 1 lần, IPN sai chữ ký/sai tiền/không có đơn, IPN thất bại hủy đơn, trang quay về hỏi MoMo, URL bị sửa → 400, đơn quá hạn, hoàn tiền qua MoMo).
- Đã thử trên app: trang thanh toán có lựa chọn MoMo, nút "Đặt hàng và thanh toán MoMo"; chưa có khóa thì báo "Hệ thống chưa cấu hình MoMo…" và giữ giỏ; URL quay về bị giả → "Sai chữ ký MoMo…".
- **Chưa thử với sandbox thật** (chưa có khóa MoMo, VNPay trong `.env`).

## Thử với sandbox thật (01/12)

### VNPay

Khóa đăng ký ngày 01/12 tại https://pay.vnpaytest.vn/dev-registration (trang tài liệu chính thức dẫn tới), VNPay gửi `vnp_TmnCode`, `vnp_HashSecret` qua email.

- **Địa chỉ mới:** tài khoản đăng ký mới nằm ở môi trường `sandbox.vnpaytest.vn`. Email VNPay ghi URL thanh toán `https://sandbox.vnpaytest.vn/paymentv2/vpcpay.html`, trong khi tài liệu vẫn ghi `sandbox.vnpayment.vn`. Đã đổi mặc định của `VNPAY_PAY_URL` theo email.
- **Thanh toán chạy được:** đặt đơn 72.000đ, trả bằng thẻ test NCB (trang vnpay-demo). Trang thanh toán mở đúng, tức mã website và chữ ký đúng. VNPay báo `00`, web quay về kiểm chữ ký đúng.
- **querydr hỏng:** API querydr của sandbox trả `{"vnp_ResponseCode":"99","vnp_Message":"Unexpected error"}` (không ký) cho mọi yêu cầu, ở cả `sandbox.vnpayment.vn` lẫn `sandbox.vnpaytest.vn`. Kể cả yêu cầu cố tình sai mã website hay sai chữ ký cũng nhận 99, trong khi bảng mã của tài liệu ghi phải là 02 / 97.
- **refund hỏng:** API refund trả HTTP 500 kèm trang HTML "trang không tồn tại". Đây là lỗi phía VNPay, code không sửa được.
- **Hệ quả:** chạy localhost thì VNPay không gọi IPN tới được, querydr cũng không trả lời, nên đơn đã trả tiền kẹt ở "Chờ thanh toán".
- **Cách sửa (Khang đồng ý):**
  - Trang quay về vẫn hỏi querydr trước. querydr trả `00` thì làm theo VNPay; ví dụ `01` (chưa xong) thì tiếp tục chờ.
  - VNPay không trả lời rõ (mã khác `00`: `91`, `99`, lỗi mạng, phản hồi không ký) thì xử lý tham số quay về **y như IPN** (`handleIpn`).
  - Cách này an toàn vì IPN và URL quay về mang cùng tham số, cùng chữ ký HMAC-SHA512, và chữ ký đã được kiểm ở bước đầu; không có khóa bí mật thì không giả được. Vẫn kiểm số tiền và trạng thái `PENDING` như IPN.
- **Thử lại sau khi sửa:**
  - Đơn chuyển sang "Chờ xác nhận · Đã thanh toán VNPay".
  - Hủy đơn thì tạo yêu cầu hoàn tiền, đơn hiện "đang hoàn tiền".
  - Tác vụ mỗi phút gửi refund nhưng VNPay trả 500, nên yêu cầu giữ `PENDING` và được gửi lại khi VNPay chạy lại (đúng thiết kế Module N).
- **Log:**
  - Phản hồi lỗi không ký giờ ghi `VNPay tra loi ... bang loi 99 (...)` thay vì "sai chu ky", vì log cũ dễ làm tưởng khóa sai.
  - Lỗi HTTP chỉ ghi mã; trước đây in cả trang HTML mỗi phút.
- **Test:**
  - `returnPageDoesNotTrustUrlWhenVnPayCannotConfirm` đổi thành `returnPageHandlesSignedUrlLikeIpnWhenVnPayCannotAnswer`: chữ ký đúng nhưng sai số tiền thì vẫn chờ; đúng hết thì xác nhận; URL bị sửa thì 400.
  - Thêm `returnPageKeepsWaitingWhenVnPaySaysTransactionNotFinished`.
