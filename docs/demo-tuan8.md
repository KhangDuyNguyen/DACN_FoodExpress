# Demo tuần 8 — luồng đặt món, giao hàng đầy đủ

Kịch bản demo dưới đây đã được chạy thử thật trên nhánh tuần 8 (đã gộp `main`): backend + MySQL + web + AI service, gọi API thật và mở 34 trang web bằng trình duyệt tự động. Phần nào chưa chạy thử được thì ghi rõ ở mục 6.

Hướng dẫn cài đặt chi tiết: [README.md](../README.md). Chạy trên laptop Windows mới (ví dụ mang máy khác đi demo): [chay-tren-windows.md](chay-tren-windows.md). Tài khoản và luồng tuần 3: [week3-demo.md](week3-demo.md).

## 1. Thứ tự khởi động

```bash
cp .env.example .env              # lần đầu (Windows cmd: copy .env.example .env); JWT_SECRET >= 32 ký tự
docker compose up -d mysql ai-service
```

```bash
cd backend
./mvnw spring-boot:run            # Windows cmd: mvnw.cmd spring-boot:run
```

```bash
cd web
npm install
npm run dev                       # http://localhost:5173
```

Android: mở thư mục `android/` bằng Android Studio, chạy `driver-app` trên Emulator (xem [android/README.md](../android/README.md)).

**Dữ liệu đơn mẫu (nên nạp trước khi demo, sau khi backend đã khởi động ít nhất một lần).** Khoảng 2.700–3.000 đơn trong 6 tuần gần nhất, dùng cho thống kê doanh thu, dự báo doanh thu và mô hình dự đoán thời gian giao. Không nạp thì các trang này vẫn chạy nhưng ít số liệu, và dự đoán thời gian giao dùng công thức thay cho mô hình. Lệnh dùng mật khẩu có sẵn trong container MySQL, không phải gõ mật khẩu:

```bat
:: Windows (cmd)
docker compose exec -T mysql sh -c "mysql --default-character-set=utf8mb4 -uroot -p$MYSQL_ROOT_PASSWORD fooddelivery" < backend\scripts\seed_mock_orders.sql
```

```bash
# macOS / Linux / Git Bash
docker compose exec -T mysql sh -c 'mysql --default-character-set=utf8mb4 -uroot -p"$MYSQL_ROOT_PASSWORD" fooddelivery' < backend/scripts/seed_mock_orders.sql
```

- Script tự dời ngày theo hôm chạy: ngày cuối là hôm qua, dời theo bội số 7 ngày để giữ đúng thứ trong tuần (cuối tuần đông đơn hơn), bỏ các đơn rơi vào hôm nay hoặc tương lai. Vì vậy nên **nạp lại vào hôm trước buổi demo** để biểu đồ "7 ngày gần nhất" có đủ số liệu.
- Không đơn mẫu nào còn đang xử lý: đơn quán chưa nhận được ghi là khách hủy, đơn quán đã nhận được ghi là đã giao. Nhờ vậy tài xế demo không bị mời nhận đơn mẫu.
- Chạy lại bao nhiêu lần cũng được. Script xóa đơn `MOCK-%` cũ trước khi thêm, kể cả đánh giá hoặc thanh toán lỡ tạo trên đơn mẫu lúc tập demo, rồi tính lại điểm đánh giá của quán.
- Phải có `--default-character-set=utf8mb4`, thiếu thì tên khách tiếng Việt bị lỗi font. Dòng `Warning: Using a password on the command line` là bình thường. PowerShell không dùng được dấu `<`, hãy chạy lệnh trong cmd hoặc Git Bash.

Kiểm tra nhanh: http://localhost:8080/api/health trả `{"status":"ok"}`, http://localhost:8080/api/ai/health trả `"status":"UP"`.

- Chatbot không có `LLM_API_KEY` thì tự chạy chế độ **mock** (vẫn trả lời từ thực đơn thật), đủ để demo. Muốn chatbot trả lời bằng Claude: [chatbot-claude.md](chatbot-claude.md).
- Bản đồ theo dõi đơn trên web cần `VITE_VIETMAP_TILEMAP_KEY` trong `web/.env.local` (xem `web/.env.example`). Thiếu key thì trang vẫn chạy, chỉ hiện dòng "Bản đồ chưa được cấu hình".
- Mở web bằng **`http://localhost:5173`**, không dùng `http://127.0.0.1:5173`: backend chỉ cho phép (CORS) địa chỉ `localhost:5173`, mở bằng 127.0.0.1 thì các lệnh gửi dữ liệu (đặt hàng, tính phí) bị chặn.

## 2. Tài khoản demo

Mật khẩu chung: **`Demo@12345`**. Dữ liệu giả, không phải người thật.

| Vai trò | Đăng nhập | Dùng ở | Ghi chú |
|---|---|---|---|
| Khách | `0911000001` | Web | Có sẵn 3 địa chỉ giao |
| Chủ quán | `0922000001` | Web `/merchant` | "Cơm Nhà Demo", 2 chi nhánh (Quận 1, Quận 3) |
| Tài xế | `0933000001` | App `driver-app` | Hồ sơ đã duyệt, tự tạo khi backend khởi động (`DemoDriverProfileInitializer`, tắt bằng `DEMO_DRIVER_PROFILE=false`), xe máy 59X1-999.99 |
| Admin | `0900000001` | Web `/admin` | |

> Chủ quán `0922000001` chỉ quản lý được quán **Cơm Nhà Demo**. Khách phải đặt ở quán này thì chủ quán demo mới thấy đơn. 12 quán seed khác (Phở 24, KFC...) thuộc tài khoản `0901234567`.

## 3. Kịch bản demo chính (khoảng 5 phút)

Chuẩn bị 3 cửa sổ: web khách, web chủ quán (cửa sổ ẩn danh khác), Emulator chạy app tài xế.

1. **Tài xế sẵn sàng.** Trên Emulator: Extended Controls (`...`) → **Location**, đặt vị trí gần quán (ví dụ `10.7790, 106.7000`, Quận 1). Mở app tài xế, đăng nhập `0933000001`, bật **nhận đơn** trên Dashboard.
2. **Khách đặt món.** Web khách đăng nhập `0911000001` → mở **Cơm Nhà Demo - Chi nhánh Quận 1** → thêm món → Giỏ hàng → Thanh toán → chọn địa chỉ, chọn **COD** → Đặt hàng. Dưới "Tổng cộng" có ô **Dự kiến giao** (ví dụ "26–38 phút") kèm cách tính. Sau khi đặt, trang theo dõi đơn có thẻ **Thời gian giao dự kiến** ("Dự kiến giao lúc 17:34 · Còn khoảng 32 phút").
3. **Tài xế nhận đơn.** App tài xế hiện lời mời kèm khoảng cách và đồng hồ đếm ngược **30 giây** → bấm **Nhận đơn**.
4. **Quán làm món.** Web chủ quán `0922000001` → **Đơn hàng** (đơn mới tự hiện, không cần tải lại trang) → **Nhận đơn** → **Món đã xong**.
5. **Giao hàng.** App tài xế: **Đã lấy món** → **Đã giao**. Trong lúc giao, trang theo dõi đơn của khách cập nhật vị trí tài xế và các bước.
6. **Sau khi giao.** Khách đánh giá quán và tài xế (trang Đơn hàng). Chủ quán trả lời đánh giá, xem **Thống kê doanh thu** (có dự báo 7 ngày Holt-Winters), **Tổng quan quán**. Tài xế xem **Thu nhập**. Admin xem **Tổng quan**, **Đơn toàn sàn**.
7. **AI.** Web khách: nút **Trợ lý chọn món** (chatbot), mục món gợi ý ở danh sách quán và trang quán. **Dự đoán thời gian giao**: mô hình hồi quy Ridge (scikit-learn) học từ các đơn đã giao (khoảng cách, giờ cao điểm, thời gian chuẩn bị của quán, số đơn quán đang làm...); chỉ dùng mô hình khi sai số đo bằng kiểm tra chéo 5 phần nhỏ hơn công thức, dưới 30 đơn đã giao thì dùng công thức. Đơn giao xong, thẻ đổi thành "Đã giao sau 30 phút · Đúng dự kiến (27–39 phút)".
8. **Combo.** Chủ quán: **Quản lý Menu** → mục **Combo** → **+ Thêm combo** → nhập tên, giá, chọn món và số phần → **Lưu combo**. Khách mở trang quán thấy combo ở đầu thực đơn, thêm vào giỏ và đặt như món thường; chủ quán thấy các món trong combo ở chi tiết đơn.

**Biến thể: khách đặt bằng app Android.** Chạy thêm `customer-app` trên một Emulator khác (hoặc cùng Emulator), đăng nhập `0911000001` → mở **Cơm Nhà Demo - Chi nhánh Quận 1** → **+ Thêm** (món có tùy chọn sẽ mở bảng chọn size/topping) → **Xem giỏ hàng** → **Đặt hàng** → chọn địa chỉ, COD → **Đặt hàng**. App mở luôn màn theo dõi đơn (có thẻ **Thời gian giao dự kiến**, màn thanh toán có dòng **Dự kiến giao**); các bước 3–6 giữ nguyên. Khu **Gợi ý cho bạn** và nút **Trợ lý chọn món** nằm ở màn danh sách quán, **👤** là tài khoản.

## 4. Vì sao tài xế không thấy đơn? (đọc trước khi demo)

Backend chỉ mời một tài xế khi **đủ tất cả** điều kiện sau (xem `assignment/AssignmentRepository.java`):

| Điều kiện | Cách kiểm tra / khắc phục |
|---|---|
| Hồ sơ tài xế **đã duyệt** | Tài khoản demo đã duyệt sẵn. Tài xế đăng ký mới phải được admin duyệt ở `/admin/drivers-approval` |
| Tài xế đang **bật nhận đơn** | Dashboard app tài xế. Phải có vị trí trước thì mới bật được (backend trả 409 nếu chưa gửi vị trí) |
| App gửi **GPS trong 60 giây gần nhất** | Để app mở, Emulator có vị trí. App ở nền lâu hoặc tắt GPS là bị bỏ qua |
| Tài xế **không đang giữ lời mời khác** và **không có đơn đang giao** | Mỗi lúc chỉ 1 lời mời. Lời mời hết hạn sau 30 giây thì bộ quét tự kết thúc (khoảng 5 giây/lần) |
| Đơn còn **Chờ xác nhận** (`PLACED`) và chưa có tài xế | **Tài xế phải nhận trước khi quán bấm "Nhận đơn".** Quán nhận trước thì đơn không còn mời tài xế nữa, quán tự bấm giao (thiết kế trong `order/OrderStatusFlow.java`) |
| Đơn **đã thanh toán** | Đơn VNPay/MoMo ở trạng thái `PENDING_PAYMENT` cho tới khi thanh toán xong mới mời tài xế. Demo nhanh thì chọn **COD** |

Đơn đặt lúc chưa có tài xế phù hợp sẽ được bộ quét **mời lại khoảng 30 giây/lần**, nên chỉ cần bật app tài xế rồi chờ. Bộ quét bật mặc định từ tuần 8 (`app.assignment.scheduling.enabled`, tắt bằng `ASSIGNMENT_SCHEDULING_ENABLED=false`).

**Tài xế được mời nhận đơn mã `MOCK-ORD-...`?** DB đang có đơn mẫu nạp bằng script cũ (trước ngày 10/12/2026). Bản cũ để lại 6 đơn mẫu chờ tài xế, nên bộ quét mời tài xế demo nhận các đơn này, và trong lúc đó tài xế không nhận được đơn thật. Nạp lại đơn mẫu bằng lệnh ở mục 1 để dọn.

## 5. Chạy trên điện thoại thật

`10.0.2.2` chỉ dùng được trong Emulator. Với điện thoại thật:

1. Điện thoại và máy tính cùng Wi-Fi. Lấy IP LAN của máy tính (`ipconfig` trên Windows), ví dụ `192.168.1.10`.
2. Sửa `LOCAL_EMULATOR_BASE_URL` trong `android/core/src/main/java/vn/hutech/foodexpress/core/network/ApiConfig.kt` thành `http://192.168.1.10:8080/api/` rồi build lại. Không commit thay đổi này.
3. Mở cổng 8080 trên Windows Firewall nếu điện thoại không gọi được.

## 6. Kiểm thử tự động và phạm vi đã thử

| Phần | Lệnh | Ghi chú |
|---|---|---|
| Backend | `cd backend && ./mvnw verify` | Integration test dùng Testcontainers, cần Docker đang chạy. 2 test mạng của tracking chạy riêng, xem bước "profile mang gioi han" trong `.github/workflows/ci.yml` |
| Web | `cd web && npm run lint && npm test && npm run build` | 142 test `node:test` (file `*.spec.ts`) |
| AI service | `cd ai-service && python -m pytest -q` | 27 test (chatbot, dự báo doanh thu, dự đoán thời gian giao, gợi ý món) |
| Android | `cd android && ./gradlew :customer-app:assembleDebug :driver-app:assembleDebug testDebugUnitTest` | Thêm `-Pscreenshots` để chụp ảnh màn hình (Robolectric, không cần Emulator) vào `customer-app/build/screenshots/`. `--tests '*LiveApiFlowTest' -PliveApi=http://localhost:8080/api/` gọi backend thật (đặt vài đơn COD) |

GitHub Actions (`.github/workflows/ci.yml`) chạy cả 4 phần mỗi lần push và mở PR vào `main`.

Đã chạy thử thật: luồng ở mục 3 qua API (23 bước, từ đăng nhập tới thu nhập tài xế và dự báo doanh thu), đơn mới hiện realtime trên trang chủ quán, công tắc "Nhận đơn" đổi trạng thái quán trong DB, chatbot và gợi ý món, 34 trang web của 4 vai trò (không lỗi JavaScript, không lỗi API). Dự đoán thời gian giao chạy thật từ lúc tính phí tới lúc giao xong (web và các API của app khách); dự báo doanh thu của quán trả về dự báo Holt-Winters (trước đây luôn lỗi 503, đã sửa). Script đơn mẫu (10/12/2026) đã thử trên MySQL thật: nạp 2 lần liền không lỗi, kể cả khi khách demo đã đánh giá một đơn mẫu. Sau khi nạp, tài xế bật nhận đơn 40 giây không bị mời đơn mẫu, còn đơn COD thật vẫn được mời ngay. Doanh thu 7 ngày gần nhất của quán demo có số liệu ở cả 7 ngày, dự báo trả `HOLT_WINTERS_SEASONAL`. Giả lập chạy vào ngày khác (`SET TIMESTAMP`) thì đủ 3000 đơn, phân bố theo thứ trong tuần giữ nguyên.

Chưa chạy thử được: giao diện app Android trên Emulator (mới kiểm tra bằng ảnh chụp Robolectric và gọi API thật), thanh toán VNPay/MoMo sandbox thật, thông báo đẩy FCM, bản đồ VietMap (cần key).

## 7. Hạn chế đã biết

- **App khách Android** đã có đủ chức năng của khách như web (đặt món, thanh toán, theo dõi, đánh giá, trợ lý AI, tài khoản, sổ địa chỉ, hỗ trợ); riêng sửa nội dung một địa chỉ đã lưu thì xóa rồi thêm lại.
- Tài xế chỉ nhận được đơn khi đơn còn "Chờ xác nhận" (mục 4).
- Thời gian giao dự kiến được tính một lần lúc đặt đơn, không tính lại theo vị trí tài xế; quá giờ dự kiến mà chưa giao thì thẻ chuyển sang "Đơn đang trễ hơn dự kiến".
- Token đăng nhập sống 24 giờ, chưa có refresh token.
