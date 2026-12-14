# Catalog thử nghiệm Goal 3 trên Windows

Dùng **riêng** cho Docker Desktop local. Không dùng với database, ứng dụng hoặc tài khoản thật. Không đưa công cụ, file private hoặc fixture vào image phát hành. Dùng Java 21+, Python 3.10+, Docker Desktop context desktop-linux, image mysql:8.4 đã có và JAR Spring Boot đóng gói từ Team V2. Không cần pip hoặc CLI Flyway. Chạy từ Git root.

```powershell
python -B tools/catalog/check_assets.py
python -B tools/catalog/test_catalog.py
python -B tools/catalog/local.py init
python -B tools/catalog/local.py plan
python -B tools/catalog/local.py apply
python -B tools/catalog/local.py verify
```

Mặc định dùng backend/target/food-delivery-backend-0.0.1-SNAPSHOT.jar. Có thể chỉ định --jar với bản Team V2 tin cậy khác. Chỉ sử dụng thư viện đóng gói cho Flyway, JDBC, Jackson và BCrypt. Các file migration lấy từ source và phải khớp danh sách hash trong tools/handover/prepare_migrations.py.

- **init** chỉ tạo volume foodexpress-goal3-catalog-data và container foodexpress-goal3-catalog khi chưa có. Cổng 127.0.0.1:13327, múi giờ +07:00, Event Scheduler OFF. Chỉ migrate schema trống. Không chạy lại init với DB đã migrate.
- **plan** kiểm tra trạng thái và in kế hoạch số lượng, không seed. Khi dữ liệu đã có, chạy verify để kiểm tra chi tiết.
- **apply** chỉ seed khi đúng trạng thái DB vừa Flyway, đúng container id, label, hostname, volume và cổng. Lần đầu sinh tài khoản private, kiểm tra xung đột, khóa 7 tài khoản seed đang active và ẩn 15 quán seed trước khi tạo catalog. Một transaction. Khi đã seed, chỉ kiểm tra theo tên, vai trò, giá, danh mục, mapping và thành phần. Nếu lệch, dừng để review. Không xóa hoặc đặt lại dữ liệu. Không dùng trên DB người khác đang chỉnh menu.
- **verify** đối chiếu trạng thái catalog đã provision. Không sửa dữ liệu. File catalog-map.local.json chứa ID thực tế ở máy thử nghiệm cùng ID tham chiếu từ hồ sơ Team Preview. Không coi ID này là ID trên VPS.

Cấu hình riêng nằm tại D:\FoodExpress_Private\deployment\goal3 ngoài repository. db.env dành cho container local. Backend chỉ cần MYSQL_USER và MYSQL_PASSWORD tương ứng, không dùng tài khoản quản trị. Xem thông tin đăng nhập trên máy trong accounts.private.json. Không chia sẻ file qua Git hoặc chat. Không bật SMS, email, FCM, thanh toán hay provider trong môi trường này. Dùng địa chỉ và tọa độ mô phỏng riêng cho kiểm thử.

## Bàn giao ảnh cho Khang

catalog.json giữ dữ liệu và mapping hiện hành. assets.json có 65 dòng công việc. Dùng trường slug và name để xác nhận đúng quán, món và filename. 42 ảnh món, 7 logo, 7 cover và 9 mặt tiền. Ưu tiên ba món mỗi quán mới, logo và cover. Dùng ảnh có quyền sử dụng, không gắn badge hoặc watermark, loại EXIF. Giữ 32 ảnh ban đầu, không đổi tên hoặc đường dẫn. Dùng /demo-placeholder.svg cho ảnh mới chưa có và cover nếu chưa có mặt tiền.

| Loại | Quy cách |
|---|---|
| item | WebP 1200x900 dưới 200 KB, vùng chính phù hợp crop 16:10 |
| logo | PNG trong suốt 512x512 hoặc 1024x1024 |
| cover | WebP 1600x600 dưới 400 KB |
| front | WebP 1200x800 dưới 250 KB, tên đúng biển hiệu |

Đặt asset đã có tại web/public/catalog/goal3 theo filename. Điền source, rights, pixels (ví dụ 1200x900), bytes, sha256 chữ thường rồi chuyển PENDING_ART sang PENDING_REVIEW. Chạy check_assets.py và kiểm tra crop, nội dung, quyền sử dụng thủ công. Chỉ chuyển APPROVED sau khi An và owner duyệt. Tool hiện xác thực file, không tự gắn ảnh hoặc thay mô tả cho DB đã seed. Thay ảnh, thay tên, mapping production và rollback cần duyệt riêng.
