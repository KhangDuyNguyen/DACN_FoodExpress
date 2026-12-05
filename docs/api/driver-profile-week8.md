# Driver Profile và tài khoản · Tuần 8 / Prompt 31

Ngày 01/12/2026. Thực hiện trên `feature/an-tuan8-optimization`, nền `39c47bd`. Contract mới chờ An/ChatWeb nghiệm thu; không thay migration hoặc triển khai Assignment scoring.

## Điều kiện ghi và đồng thời

Mọi thay đổi họ tên/email, mật khẩu, avatar và phương tiện của DRIVER đều dùng `DriverProfileEditGuard` trong transaction `READ_COMMITTED`. Tài xế phải Offline, không có order chưa kết thúc và không có assignment `OFFERED` chưa được giải quyết. Hết hạn trên đồng hồ client không đủ để bỏ qua một OFFERED còn tồn tại trong DB.

Khóa Driver là mutex chung với Online/Assignment/Accept/Admin; sau khi chờ khóa, kiểm tra lại tài khoản ACTIVE và các điều kiện trên từ dữ liệu đã commit. Thứ tự ghi hồ sơ: Driver → User; không lấy khóa Order sau Driver. Các truy vấn active order/offer là đọc predicate, không lấy khóa Order. Các writer của Assignment vẫn tuân thủ Order → Driver. Admin dùng update có điều kiện status/loại xe/biển số, trả 409 nếu dữ liệu đổi trong lúc quyết định được xử lý.

Android dùng session, `DriverOrderKnowledge`, current order và offer hiện có. Trạng thái chưa xác minh, accept chưa rõ kết quả hoặc mất mạng đều chỉ xem. Quyền đọc được lúc mở màn hình không thay thế kiểm tra lúc ghi. CUSTOMER/MERCHANT/ADMIN không bị áp quy tắc Offline của tài xế lên API User.

## API

Tất cả dùng JWT Bearer hiện có. Không nhận userId từ client để sửa tài khoản khác. Các lỗi dùng `ApiError` hiện có; 400 validation, 401 phiên/tài khoản không hợp lệ, 403 quyền/trạng thái quản trị, 409 xung đột nghiệp vụ, 413 vượt giới hạn multipart.

| Method và URL | Request | Thành công |
| --- | --- | --- |
| GET `/api/driver/profile` | — | Profile hiện có, gồm trạng thái xét duyệt và `isOnline` riêng |
| GET `/api/driver/profile/edit-permission` | — | `{"allowed":true}`; nếu không đủ điều kiện trả lỗi, không cấp quyền ghi lâu dài |
| PUT `/api/users/me` | `fullName`, `email` tùy chọn | 200 UserResponse hiện có |
| PUT `/api/users/me/password` | `currentPassword`, `newPassword` | 204, không body |
| PUT `/api/driver/profile` | `vehicleType`, `licensePlate` | 200 Profile mới |
| GET `/api/driver/profile/performance` | — | Performance bên dưới |
| GET `/api/driver/profile/avatar` | — | `{"avatarUrl":"/api/driver/profile/avatar/<id>.jpg"}` hoặc `{}` |
| POST `/api/driver/profile/avatar` | multipart `file` | 200 cùng dạng avatarUrl |
| DELETE `/api/driver/profile/avatar` | — | 204 |
| GET `/api/driver/profile/avatar/{id}` | — | JPEG của chính user đang đăng nhập; sai chủ hoặc URL hiện tại không khớp: 404 |

API User được tích hợp có chọn lọc từ branch Khang `feature/khang-tuan07-hoan-thien` tại `84b46644fbe4ab4431f6354d994a5806b97a6fd3`: controller/service, hai request DTO và hai hàm repository. Không merge branch; không mang theo thay đổi Admin/payment/Customer Auth khác.

Họ tên trim, bắt buộc và tối đa 100 ký tự theo contract Khang; email không bắt buộc, trim/lowercase, tối đa 150 ký tự, kiểm tra định dạng và UNIQUE. Số điện thoại không nằm trong request cập nhật. Android tải lại Profile và user hiển thị sau lưu, không bắt đăng nhập lại vì đổi tên/email.

Mật khẩu mới: 8–72 ký tự theo DTO Khang và tối đa 72 byte UTF-8 để phù hợp BCrypt. Không thêm luật chữ hoa/ký tự đặc biệt. Kiểm tra mật khẩu hiện tại và mật khẩu mới khác cũ bằng PasswordEncoder hiện có; confirm chỉ có trên UI. Sau 204, app thông báo thành công và dùng logout/session cleanup; Back không khôi phục màn authenticated. Logout hủy request xác minh đang chạy; nếu xóa phiên thất bại, thao tác thử lại tiếp tục logout thay vì khôi phục token. Backend chưa thu hồi JWT đã cấp trên thiết bị khác. Mất kết nối khi đổi mật khẩu: báo chưa xác nhận kết quả và yêu cầu đăng nhập lại, không tự gửi lại.

## Phương tiện và xét duyệt

Chỉ nhận MOTORBIKE/CAR; biển số bắt buộc, tối đa 20 ký tự theo DTO hiện có. BICYCLE bị chặn ở request/UI; giữ nguyên dữ liệu lịch sử trong DB.

| Trạng thái trước | Kết quả sửa thực sự |
| --- | --- |
| PENDING | Vẫn PENDING, Offline |
| APPROVED | PENDING, Offline; xác nhận trên UI trước khi gửi |
| REJECTED | PENDING, Offline; được gửi lại khi đủ điều kiện |
| SUSPENDED/trạng thái khác | Không cho đổi phương tiện để mở khóa |

Request đúng dữ liệu cũ không chuyển APPROVED về PENDING. Không reset order, offer, rating hoặc thu nhập. Admin dùng danh sách và API hiện có để xem xe/biển mới, Approve/Reject; API không lưu lý do nên Web/Driver không tạo lý do giả. Sau duyệt lại vẫn Offline, tài xế tự bật Online.

## Thống kê dùng chung

`DriverPerformanceRepository.load(Collection<Long>)` nhận tập driverId, hai truy vấn aggregate cho cả tập; không truy vấn riêng mỗi tài xế. Service Profile thêm một truy vấn xác định driver của user. Snapshot đọc `REPEATABLE_READ`.

```json
{
  "deliveredCount": 0,
  "acceptedCount": 0,
  "rejectedCount": 0,
  "ratingCount": 0,
  "averageRating": null,
  "acceptanceRate": null
}
```

- Toàn bộ lịch sử DELIVERED của đúng `orders.driver_id`.
- Rating từ reviews.driver_rating 1..5, join đúng order DELIVERED. Không dùng `drivers.avg_rating` chưa có writer tin cậy.
- Acceptance = ACCEPTED/(ACCEPTED+REJECTED), chỉ hàng có `responded_at` để loại dữ liệu lịch sử chưa xác minh; EXPIRED/CANCELLED không là từ chối.
- Không có mẫu: null; có mẫu bằng 0: số 0. UI không hiển thị điểm trung lập Assignment thành tỷ lệ thật.
- Index sẵn có: `idx_orders_driver(driver_id,status)`, `idx_oa_driver(driver_id,status)`, `uq_reviews_order(order_id)`; không thêm schema/index/migration trong Prompt 31.

## Cấu hình avatar bền vững

Trước khi cho upload, đặt biến môi trường `AVATAR_STORAGE_ROOT` thành đường dẫn tuyệt đối của thư mục riêng ngoài repo, thư mục build và temp. Tài khoản chạy Backend cần quyền đọc/ghi/xóa tại đây. Ví dụ đường dẫn vận hành: `D:/FoodExpressData/avatars`. Không đưa ảnh người dùng vào Git. Không cấu hình root: upload thất bại an toàn, không ghi vào cwd tùy ý.

`users.avatar_url` lưu URL tương đối; app tải bằng cùng Retrofit/BASE_URL và JWT, không hardcode domain. Endpoint đọc chỉ trả avatar hiện tại của chính tài khoản, không public thư mục hoặc nhận đường dẫn file tùy ý. Khi sao lưu cần sao lưu MySQL và thư mục avatar cùng nhau; khi đổi máy chủ phải mang theo cả hai.

Upload tối đa 5 MiB; multipart request tối đa 6 MiB. Tomcat đọc bỏ tối đa 6 MiB để có thể trả 413 khi vượt giới hạn file, không dùng giới hạn vô hạn. Decoder kiểm tra nội dung JPEG/PNG/WebP bằng ImageIO, không tin tên file hay Content-Type; kiểm tra kích thước tối đa 40 triệu pixel trước decode và subsample theo cạnh lớn. Cắt vuông, thu nhỏ tối đa 512×512, ghi lại JPEG và bỏ metadata. WebP dùng dependency nhỏ `com.twelvemonkeys.imageio:imageio-webp:3.15.0`, không cloud storage/framework mới.

Tên file UUID do server sinh, CREATE_NEW, kiểm tra định dạng ID và root chuẩn hóa. Không ghi đè file cũ. Ghi file mới trước transaction; rollback dọn file mới, commit mới dọn file cũ. Thất bại dọn file giữ orphan thay vì làm mất avatar đã commit; nếu tiến trình bị dừng đột ngột giữa hai bước có thể có orphan. Không tự dọn thư mục hàng loạt: chỉ đối soát các tên UUID không còn được DB tham chiếu khi vận hành có backup. Avatar cũ không mất nếu upload/ghi DB thất bại.

Android dùng Photo Picker và camera intent, FileProvider giới hạn cache/avatars. Preview vuông kéo/chụm để crop, xử lý EXIF, đọc file có giới hạn và upload JPEG tối đa 512; không xin quyền truy cập toàn bộ thư viện. Xóa có xác nhận. Không hiển thị phần trăm giả; file upload cache được xóa sau yêu cầu. Camera intent có thể bị hủy/không khả dụng, không xây camera/gallery riêng.

## Giới hạn nghiệm thu

Các ca HTTP/MySQL, UI emulator và fixture được ghi riêng trong evidence Prompt 31. GPS emulator/REST fixture không phải GPS di chuyển thật. Chưa triển khai tunnel/4G, FCM thật hoặc scoring; Customer Android authenticated E2E vẫn thuộc phạm vi thành viên khác.
