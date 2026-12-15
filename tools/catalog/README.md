# Catalog Goal 3 trên Windows

## Hai môi trường thử độc lập

Chạy từ Git root với Java 21+, Python 3.10+, Docker Desktop context `desktop-linux`, image `mysql:8.4` đã có và Spring Boot JAR của Team V2. Chỉ dùng trên Docker Desktop cục bộ với dữ liệu mô phỏng. Không đưa công cụ, tài khoản, thư mục riêng, fixture hoặc DB lên VPS.

| Cấu hình | Checkpoint 1 mặc định | Checkpoint 2 với `--cp2` |
|---|---|---|
| Dữ liệu | [Bản gốc](catalog.cp1.json) | [Mô tả và nhóm mới](catalog.json) |
| Container | foodexpress-goal3-catalog | foodexpress-goal3-cp2 |
| Volume | foodexpress-goal3-catalog-data | foodexpress-goal3-cp2-data |
| MySQL | 127.0.0.1:13327 | 127.0.0.1:13328 |
| Thư mục cấu hình riêng | D:\FoodExpress_Private\deployment\goal3 | D:\FoodExpress_Private\deployment\goal3\cp2 |

Dùng đúng cờ cho **từng lệnh**. Ví dụ dưới đây dành cho lần tạo Checkpoint 2 đầu tiên.

```powershell
python -B tools/catalog/check_assets.py
python -B tools/catalog/test_catalog.py
python -B tools/catalog/local.py init --cp2
python -B tools/catalog/local.py plan --cp2
python -B tools/catalog/local.py apply --cp2
python -B tools/catalog/local.py verify --cp2
```

Khi đã có dữ liệu, dùng `verify --cp2` cho Checkpoint 2 hoặc `verify` cho Checkpoint 1. Khi cần kiểm tra lần hai, `apply` chỉ xác minh bộ đã nạp, dừng nếu lệch. Không xóa volume hoặc ghi đè dữ liệu cũ để chạy lại.

Mặc định dùng `backend/target/food-delivery-backend-0.0.1-SNAPSHOT.jar`. Có thể chỉ định `--jar` với bản Team V2 tin cậy khác. Dùng thư viện trong JAR cho Flyway, JDBC, Jackson và BCrypt. Các file migration gốc phải khớp danh sách hash trong `tools/handover/prepare_migrations.py`.

- **init** tạo container và volume riêng khi chưa có. Cả hai dùng múi giờ +07:00, Event Scheduler OFF. Chỉ migrate schema trống.
- **plan** kiểm tra trạng thái và in số lượng, không nạp dữ liệu.
- **apply** kiểm tra trạng thái vừa chạy Flyway, container ID, nhãn, hostname, volume và cổng. Trong lần đầu, công cụ tạo tài khoản riêng, kiểm tra xung đột, khóa 7 tài khoản seed đang active và ẩn 15 quán seed trước khi nạp catalog trong một giao dịch. Không dùng trên DB có người đang chỉnh menu.
- **verify** đối chiếu tài khoản, chủ sở hữu, giá, tên, mô tả, nhóm và thứ tự nhóm, ảnh, thành phần, số lượng và topping. `catalog-map.local.json` ghi ID local cùng ID tham chiếu. Không dùng ID local để sửa VPS.

Giữ `db.env`, `accounts.private.json` và file mapping trong thư mục riêng. Backend chỉ cần MYSQL_USER và MYSQL_PASSWORD tương ứng. Không dùng tài khoản quản trị, không chia sẻ thông tin đăng nhập. Giữ SMS, email, FCM, thanh toán và provider OFF. Dùng địa chỉ và tọa độ mô phỏng.

## Nhận và kiểm tra ảnh

[Danh sách bàn giao theo filename](ARTWORK.md) và [manifest](assets.json) có 65 mục. An chuẩn bị ảnh, Khang hỗ trợ kiểm tra và tích hợp, Dưỡng đối chiếu menu. Giữ nguyên 32 ảnh có sẵn và đường dẫn cũ. Giữ `/demo-placeholder.svg` cho các trường còn thiếu. Không dùng ảnh món khác để lấp chỗ trống.

1. Đặt từng đợt ảnh trong thư mục **riêng ngoài Web**. Không lưu giấy tờ quyền sử dụng, thông tin cá nhân, URL chứa token hoặc ảnh gốc có EXIF trong Web hay Git. Chạy bằng Python có Pillow hỗ trợ WebP. Lệnh `--incoming` chỉ đọc và in `pixels`, `bytes`, `sha256` chữ thường cho từng file đúng chuẩn, không chép file, đổi trạng thái hay kết nối DB. Có thể kiểm tra từng đợt nhỏ.
2. Kiểm tra đúng quán, đúng món, nội dung biển hiệu và chất lượng crop theo [checklist](ARTWORK.md). Đối chiếu nguồn và quyền sử dụng, lưu bằng chứng ngoài repo. Trong [manifest](assets.json), điền `source` và `rights` bằng tham chiếu công khai hoặc mã hồ sơ an toàn, bổ sung ba trường đo được. Đổi `PENDING_ART` sang `PENDING_REVIEW` khi có đủ dữ liệu. Chỉ đặt bản được phép xem thử vào `web/public/catalog/goal3/` trong bản local cách ly. File trong thư mục này có thể được Web phân phối công khai.
3. Chạy `--decode` và kiểm tra lại cả bộ. Dùng đúng URL `/catalog/goal3/<filename>` khi lập mapping. Đối chiếu bằng `slug`, `kind` và `name`, không ghép chỉ theo tên vì hai quán có thể có cùng món. Các dòng `front` dành riêng cho mặt tiền. Chưa có trường mặt tiền riêng trong fixture, không thay thế `cover` hay thêm cột DB.
4. Sau khi An và người phụ trách duyệt, đổi các dòng đã duyệt thành `APPROVED`. Chạy `--require-approved` trước khi bàn giao bộ hoàn chỉnh. Kiểm tra lại Web, Merchant, Driver và phản hồi HTTP thực tế sau khi tích hợp. Không phát hành file đang chờ duyệt. Công cụ không tự thay mapping ảnh trong catalog hay DB và không thể xác nhận quyền pháp lý hoặc chất lượng bố cục.

```powershell
python -B tools/catalog/check_assets.py --incoming "D:\AnhChoDuyet\Dot01"
python -B tools/catalog/check_assets.py --decode
python -B tools/catalog/test_catalog.py -v
python -B tools/catalog/check_assets.py --decode --require-approved
```

Nếu chưa có ảnh mới, lệnh mặc định kiểm tra SHA-256 của 32 file cũ theo tiền tố thư mục và cấu trúc manifest, không cần Pillow. Kiểm tra pixel và giải mã yêu cầu Pillow. Thiếu Pillow sẽ bỏ qua 5 ca giải mã trong bộ test và dừng khi yêu cầu kiểm tra ảnh mới. Khi còn dòng chờ duyệt, `--require-approved` trả mã lỗi theo thiết kế.
