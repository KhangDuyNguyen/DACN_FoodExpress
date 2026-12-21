# Chạy dự án trên laptop Windows (máy mới, mang đi demo)

Hướng dẫn cho máy Windows chưa từng chạy dự án, ví dụ laptop của một thành viên khác mang lên lớp demo. Mọi lệnh gõ trong **Command Prompt (cmd)**, không dùng PowerShell. Kịch bản demo từng bước: [demo-tuan8.md](demo-tuan8.md).

> Làm hết các bước dưới đây **ở nhà, có Internet, ít nhất 1 ngày trước buổi demo**. Lần chạy đầu phải tải vài GB (Docker image, thư viện Maven, npm, Gradle, Android SDK), đừng để tới lớp mới chạy lần đầu.

## 1. Cài phần mềm

| Phần mềm | Dùng cho | Kiểm tra trong cmd |
|---|---|---|
| [Docker Desktop](https://www.docker.com/products/docker-desktop/) | MySQL và AI service | `docker version`. Mở Docker Desktop, chờ dòng **Engine running**. Nếu báo lỗi WSL hoặc ảo hóa: bật Virtualization trong BIOS, chạy `wsl --update` |
| JDK 21, ví dụ [Eclipse Temurin 21](https://adoptium.net/) | Backend | `java -version` ra `21`. Lúc cài, chọn thêm **Set JAVA_HOME variable** |
| [Node.js](https://nodejs.org/) 22 LTS | Web | `node -v` ra `v22...` |
| [Git](https://git-scm.com/) (không bắt buộc) | Lấy code | `git --version` |
| [Android Studio](https://developer.android.com/studio) bản mới nhất | App Android, chỉ cần khi demo app | Dự án dùng Android Gradle Plugin 8.11, compileSdk 36, bản Android Studio cũ không mở được |

Không cần cài Maven, Python hay MySQL: backend có sẵn `mvnw.cmd`, còn MySQL và AI service chạy trong Docker.

Chạy cùng lúc Docker, backend, web, Android Studio và Emulator nên có **16 GB RAM**. Máy 8 GB vẫn chạy được nhưng chậm, nên đóng bớt ứng dụng khác.

## 2. Lấy code

**Cách 1: dùng Git** (nên dùng, sau này chỉ cần `git pull` là có bản mới):

```bat
cd /d %USERPROFILE%\Documents
git clone https://github.com/KhangDuyNguyen/DACN_FoodExpress.git
cd DACN_FoodExpress
```

**Cách 2: nhận file zip.** Giải nén vào `Documents`, không giải nén vào `C:\Windows\System32` hay `Program Files`. Mở thư mục có file `docker-compose.yml` bằng File Explorer, bấm vào thanh địa chỉ, gõ `cmd` rồi Enter: cửa sổ cmd mở sẵn ở đúng thư mục.

> Từ đây, **thư mục gốc** là thư mục có file `docker-compose.yml`. Lệnh nào không ghi gì thêm thì chạy ở thư mục gốc.

## 3. Tạo file `.env`

```bat
copy .env.example .env
notepad .env
```

- Giá trị mẫu trong `.env.example` chạy được ngay. Nên đổi 2 dòng sau **trước khi bật MySQL lần đầu**:
  - `DB_PASSWORD`: mật khẩu MySQL, chỉ dùng chữ và số, không có dấu cách.
  - `JWT_SECRET`: chuỗi bất kỳ, dài ít nhất 32 ký tự.
- **MySQL chỉ nhận mật khẩu ở lần tạo đầu tiên.** Đổi `DB_PASSWORD` sau khi MySQL đã chạy thì phải xóa DB rồi tạo lại (mục 11, lỗi `Access denied`).
- Các key sau không bắt buộc, không có vẫn demo được:
  - `LLM_API_KEY` trong `.env`: chatbot trả lời bằng Claude. Cách lấy key, chi phí và cách xử lý lỗi: [chatbot-claude.md](chatbot-claude.md). Để trống thì chatbot chạy chế độ mock, vẫn gợi ý từ thực đơn thật.
  - `VITE_VIETMAP_TILEMAP_KEY` trong `web\.env.local` (chép từ `web\.env.example`): bản đồ theo dõi đơn trên web.
  - `VIETMAP_TILEMAP_KEY` trong `android\local.properties`: bản đồ trong app.
  - VNPay/MoMo sandbox: thanh toán online. Demo bằng COD thì không cần.
- Không gửi file `.env` hay key lên nhóm chat chung hoặc GitHub. Cần key thì nhắn riêng.

## 4. Bật MySQL và AI service

```bat
docker compose up -d mysql ai-service
docker compose ps
```

Lần đầu mất vài phút để tải image MySQL và build AI service. Chạy lại `docker compose ps` tới khi cả `fooddelivery-mysql` và `fooddelivery-ai` đều ở trạng thái `Up ... (healthy)`.

## 5. Chạy backend (cửa sổ cmd thứ 1, để nguyên)

```bat
cd backend
mvnw.cmd spring-boot:run
```

Lần đầu mất vài phút để tải thư viện Maven. Backend chạy xong khi hiện dòng `Started FoodDeliveryApplication`; lúc này bảng và tài khoản demo đã được tạo. Kiểm tra: mở http://localhost:8080/api/health.

Không cần chạy `mvnw.cmd test` hay `mvnw.cmd verify` để demo. Bộ test bật nhiều MySQL tạm (trong Docker Desktop là các container `mysql:8.4` tên ngẫu nhiên) và mất 15–20 phút.

## 6. Nạp đơn mẫu (cửa sổ cmd thứ 2, ở thư mục gốc)

Chỉ chạy sau khi backend đã khởi động xong ít nhất một lần, vì cần có bảng. Lệnh dùng mật khẩu có sẵn trong container MySQL nên không phải gõ mật khẩu:

```bat
docker compose exec -T mysql sh -c "mysql --default-character-set=utf8mb4 -uroot -p$MYSQL_ROOT_PASSWORD fooddelivery" < backend\scripts\seed_mock_orders.sql
```

Dòng `Warning: Using a password on the command line interface can be insecure` là bình thường.

Script nạp khoảng 2.700–3.000 đơn trong 6 tuần gần nhất, ngày cuối là hôm qua, dùng cho biểu đồ doanh thu, dự báo doanh thu và mô hình dự đoán thời gian giao. Ngày của đơn mẫu tính theo hôm chạy script, nên **chạy lại vào hôm trước buổi demo** để biểu đồ "7 ngày gần nhất" có đủ số liệu. Chạy lại bao nhiêu lần cũng được.

## 7. Chạy web (cửa sổ cmd thứ 3)

```bat
cd web
npm install
npm run dev
```

Mở **http://localhost:5173**. Không mở bằng `127.0.0.1` hay cổng khác: backend chỉ cho phép `http://localhost:5173`, mở bằng địa chỉ khác thì đặt hàng, tính phí bị chặn.

## 8. App Android (nếu demo app)

1. Android Studio → **File → Open** → chọn thư mục **`android`** bên trong thư mục gốc, không chọn thư mục gốc. Chờ Gradle Sync xong; lần đầu khá lâu.
2. **Device Manager** → tạo Emulator từ Android 8 trở lên, ví dụ Pixel 7 với Android 14.
3. Chọn `driver-app` → bấm ▶. Muốn demo khách đặt món bằng app thì chạy thêm `customer-app`.
4. App gọi backend qua `http://10.0.2.2:8080/api/`, tức là `localhost` của laptop, nên backend phải đang chạy.
5. Đặt vị trí cho Emulator: **⋯ (Extended Controls) → Location** → nhập `10.7790, 106.7000` → **Set location**. Đăng nhập tài xế `0933000001`, cho phép quyền vị trí, bật **nhận đơn**.

Chạy trên điện thoại thật: xem mục 5 của [demo-tuan8.md](demo-tuan8.md).

## 9. Tài khoản demo

Mật khẩu chung `Demo@12345`:

| Vai trò | Tài khoản | Dùng ở |
|---|---|---|
| Khách | `0911000001` | Web hoặc `customer-app` |
| Chủ quán (Cơm Nhà Demo) | `0922000001` | Web `/merchant` |
| Tài xế | `0933000001` | `driver-app` |
| Admin | `0900000001` | Web `/admin` |

Kịch bản demo nằm ở mục 3 của [demo-tuan8.md](demo-tuan8.md). Đọc kỹ mục 4 của file đó ("Vì sao tài xế không thấy đơn?"). Hai điểm hay sai nhất: chọn thanh toán **COD**, và **tài xế phải nhận đơn trước khi quán bấm "Nhận đơn"**.

## 10. Hôm demo

1. Mở Docker Desktop, chờ **Engine running**, rồi chạy `docker compose up -d mysql ai-service` ở thư mục gốc. Dữ liệu từ lần trước vẫn còn.
2. Cửa sổ cmd 1: `cd backend`, rồi `mvnw.cmd spring-boot:run`.
3. Cửa sổ cmd 2: `cd web`, rồi `npm run dev`.
4. Android Studio: chạy `driver-app` (và `customer-app` nếu cần), đặt vị trí Emulator, bật nhận đơn.
5. Chạy thử trọn một vòng: đặt món → tài xế nhận → quán làm → giao, trước khi bắt đầu trình bày.

Hôm demo vẫn cần Internet: ảnh món ăn lấy từ `placehold.co`, bản đồ VietMap và chatbot LLM đều chạy qua mạng. Wi-Fi trường yếu thì phát Wi-Fi từ điện thoại.

## 11. Gặp lỗi

| Thông báo | Cách xử lý |
|---|---|
| `'cp' is not recognized ...` | cmd dùng lệnh `copy`, không có `cp` |
| `The system cannot find the file specified` | Đang đứng sai thư mục. Dùng `cd /d` để vào thư mục gốc (có `docker-compose.yml`) |
| Lệnh có dấu `<...>` báo lỗi lạ | Trong cmd, `<` và `>` dùng để đọc và ghi file. Không gõ dấu ngoặc nhọn quanh giá trị |
| `service "mysql" is not running` | Chưa làm mục 4, hoặc MySQL chưa khởi động xong |
| `Conflict. The container name "/fooddelivery-mysql" is already in use` | Máy còn container cùng tên từ một bản dự án khác. Chạy `docker stop fooddelivery-mysql`, rồi `docker rm fooddelivery-mysql` (dữ liệu của bản kia nằm trong volume riêng, không mất), sau đó làm lại mục 4 |
| `Bind for 0.0.0.0:3306 failed: port is already allocated` | MySQL khác đang chiếm cổng 3306: XAMPP, MySQL cài sẵn trên máy, hoặc container khác. Với XAMPP, bấm Stop ở dòng MySQL. Tìm container đang chiếm cổng: `docker ps --filter "publish=3306"` |
| Backend báo `Access denied for user 'root'` | Backend đang kết nối tới một MySQL có mật khẩu khác `DB_PASSWORD`. Nếu `docker compose ps` không có `fooddelivery-mysql` thì đó là MySQL khác đang chiếm cổng 3306 (xem dòng trên). Nếu có thì MySQL của dự án đã được tạo trước đó với mật khẩu cũ: chạy `docker compose down -v`, rồi làm lại mục 4 đến 6. Cách này mất dữ liệu trên máy; backend tự tạo lại bảng và tài khoản demo |
| Backend báo `JWT_SECRET phai co it nhat 32 ky tu` | Sửa `JWT_SECRET` trong `.env` |
| `Port 8080 was already in use` | Có chương trình khác đang dùng cổng 8080, thường là một backend đang chạy ở cửa sổ khác. Bấm `Ctrl+C` ở cửa sổ đó |
| `npm run dev` báo `Port 5173 is in use, trying another one...` | Đang có một web khác chạy. Tắt nó rồi chạy lại, vì backend chỉ cho phép cổng 5173 |
| Web báo lỗi khi đặt hàng hoặc tính phí | Mở bằng `http://localhost:5173`. Kiểm tra cửa sổ backend còn chạy |
| Tài xế không thấy đơn, hoặc được mời nhận đơn mã `MOCK-ORD-...` | Mục 4 của [demo-tuan8.md](demo-tuan8.md) |
| Đã điền `LLM_API_KEY` mà chatbot vẫn ghi *(Chế độ Mock ...)* | Chạy `docker compose up -d --build ai-service` (không dùng `restart`), rồi xem mục 6 của [chatbot-claude.md](chatbot-claude.md) |
| Chatbot báo `Nhà cung cấp AI tạm thời không phản hồi hợp lệ` | Xem log bằng `docker compose logs --tail 30 ai-service`, tra bảng ở mục 8 của [chatbot-claude.md](chatbot-claude.md) |

## 12. Tắt sau khi demo

Bấm `Ctrl+C` ở cửa sổ backend và cửa sổ web, rồi tắt MySQL và AI service (dữ liệu vẫn được giữ):

```bat
docker compose stop
```

## Gửi code cho máy khác

Không nén nguyên thư mục đang làm việc: trong đó có `web\node_modules` (hàng trăm MB), `backend\target`, các thư mục `build` của Android và file `.env` chứa mật khẩu, key. Repo đang để công khai, nên người nhận có thể làm theo cách 1 ở mục 2. Muốn gửi file zip thì tạo từ Git; file chỉ gồm code trong repo, khoảng 6 MB:

```bat
git archive --format=zip --prefix=DACN_FoodExpress/ -o ..\DACN_FoodExpress.zip HEAD
```

File `DACN_FoodExpress.zip` nằm ở thư mục cha, ví dụ `Documents`. Lệnh chỉ lấy những gì đã commit, nên chạy `git pull` trước để có bản mới nhất. Người nhận tự tạo `.env` theo mục 3.
