# Food Express • Chạy candidate Goal 3 với V17

Chỉ dùng nhánh An-DeloyFoodExpressVPS-V1 sau khi đã nhận đúng commit có V17. HEAD a019c033 riêng lẻ chưa có V17. Đối chiếu SHA trong thông báo review trước khi chạy. Các hướng dẫn tuần trước và docker-compose.yml ở root vẫn được giữ để đối chiếu. Không dùng cấu hình VPS cho môi trường cá nhân.

## 1. Kiểm tra nguồn

Dùng PowerShell 5.1 trở lên, Git, Docker Desktop Linux containers, JDK 21 với JAVA_HOME, Python 3.12, Node 22.14+ hoặc 24 và npm. Android cần SDK 36 và emulator API 26 trở lên. Dùng máy cá nhân, terminal mới, không nạp ENV dự án khác. Các lệnh tải thư viện từ registry cần Internet trong lần đầu. Khi đã có cache dùng Maven và Gradle offline, npm ci --offline.

```powershell
git clone --branch An-DeloyFoodExpressVPS-V1 --single-branch https://github.com/KhangDuyNguyen/DACN_FoodExpress.git FoodExpress-Team
Set-Location FoodExpress-Team
git config core.hooksPath .githooks
git rev-parse HEAD
git status --short
python -B tools/handover/prepare_migrations.py backend/src/main/resources/db/migration
if ($LASTEXITCODE -ne 0) { throw 'Dừng vì migration không khớp' }
```

So HEAD với commit An thông báo. Cần 17/17, gồm 15 migration lịch sử, V20261215_01__routing_quota.sql và V20261216_01__cod_checkout_receipts.sql. Bảng guard mặc định chặn Routing cho tới khi đối soát. Công cụ kiểm tra nội dung với SHA-256 đã nghiệm thu, chấp nhận khác biệt CRLF/LF nếu dựng lại được đúng bytes. Tùy chọn --export chỉ dành cho thư mục riêng ngoài repo. Backend tự đọc đủ SQL từ classpath. Không cần copy từ máy An. Không sửa SQL đã áp dụng, không chạy repair hoặc tắt kiểm tra checksum.

## 2. MySQL mới và Backend

Các lệnh từ root. Giữ nguyên cửa sổ này để không mất biến tạm. Phải còn trống 13326, 8080, 8000 và 5173. Không có .env thật trong repo hoặc thư mục Backend. Không bật provider. File .env.example chỉ mô tả tên biến và giá trị local an toàn. Dùng PowerShell bên dưới để tạo biến tạm thay vì chép mật khẩu.

```powershell
if ((Test-Path .env) -or (Test-Path backend/.env)) { throw 'Dùng clone sạch' }
function New-FoodExpressTestSecret { python -c "import secrets;print(secrets.token_hex(32))" }
$testDb = 'foodexpress-team-' + [guid]::NewGuid().ToString('N')
$env:MYSQL_DATABASE='fooddelivery'
$env:MYSQL_USER='team_app'
$env:MYSQL_ROOT_PASSWORD=New-FoodExpressTestSecret
$env:MYSQL_PASSWORD=New-FoodExpressTestSecret
docker run --rm -d --name $testDb --tmpfs /var/lib/mysql:rw,size=600m -p 127.0.0.1:13326:3306 -e MYSQL_DATABASE -e MYSQL_USER -e MYSQL_ROOT_PASSWORD -e MYSQL_PASSWORD mysql:8.4 --event-scheduler=OFF --default-time-zone=+07:00
if ($LASTEXITCODE -ne 0) { throw 'Không mở Backend nếu DB test chưa chạy' }
$ready=$false
for ($i=0; $i -lt 90; $i++) {
    docker exec $testDb sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -h127.0.0.1 -uteam_app fooddelivery -e status' 2>$null | Out-Null
    if ($LASTEXITCODE -eq 0) { $ready=$true; break }
    Start-Sleep -Seconds 2
}
if (-not $ready) { throw 'Kiểm tra container tạm' }
$env:DB_URL='jdbc:mysql://127.0.0.1:13326/fooddelivery?serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8&allowPublicKeyRetrieval=true&useSSL=false'
$env:DB_USERNAME=$env:MYSQL_USER
$env:DB_PASSWORD=$env:MYSQL_PASSWORD
$env:JWT_SECRET=New-FoodExpressTestSecret
$env:SPRING_PROFILES_ACTIVE='local'
$env:SERVER_ADDRESS='127.0.0.1'
$env:AI_SERVICE_URL='http://127.0.0.1:8000'
$env:SPRING_FLYWAY_ENABLED='true'
$env:APP_ASSIGNMENT_SCHEDULING_ENABLED='false'
$env:TRACKING_ROUTE_ENABLED='false'
$env:VNPAY_CLEANUP_ENABLED='false'
$env:MOMO_CLEANUP_ENABLED='false'
$env:DEMO_DRIVER_PROFILE='false'
Push-Location backend
try { .\mvnw.cmd spring-boot:run } finally { Pop-Location }
```

DB tạm dùng tmpfs. Dừng container sẽ mất mọi dữ liệu thử nghiệm. Không dùng cho dữ liệu cần giữ. Seed cũ có tài khoản demo và hash mặc định, chỉ dùng với DB loopback riêng. Không công khai hoặc tái sử dụng credential. Tạo tài khoản giả lập theo quy trình nghiệp vụ. Chỉ profile local hoặc test không có production.lock mới cho phép phản hồi MOCK. Nếu cần Admin nội bộ, xem AdminInitializer, cấp biến ADMIN_PHONE và ADMIN_PASSWORD riêng trước startup nếu chưa có tài khoản tương ứng. Không tự đăng ký quyền Admin.

Để thử recovery, dừng Backend bằng Ctrl+C, bật APP_ASSIGNMENT_SCHEDULING_ENABLED=true rồi chạy lại Backend trong cùng terminal. Tên mới ưu tiên hơn ASSIGNMENT_SCHEDULING_ENABLED. Khi thiếu cả hai, local mặc định bật, prod mặc định tắt. Surefire mặc định tắt để bảo vệ fixture. Chỉ bật DEMO_DRIVER_PROFILE=true trên DB test nếu cần cơ chế tạo hồ sơ demo cũ và tài khoản phù hợp.

## 3. AI Service

Terminal riêng ở root. Python venv nằm ngoài checkout. Trên Windows dùng requirements.txt giống CI. File lock của image Linux có uvloop chỉ hỗ trợ Unix. Nếu dùng Linux, thay đường dẫn Scripts/python.exe bằng bin/python. Không dùng API key thật. Local mock chỉ kiểm tra UI, không chứng minh LLM hoạt động.

```powershell
Set-Location ai-service
$venv=Join-Path $env:LOCALAPPDATA ('fe-ai-' + [guid]::NewGuid().ToString('N'))
py -3.12 -m venv $venv
$py=Join-Path $venv 'Scripts\python.exe'
& $py -m pip install -r requirements.txt pytest
if ($LASTEXITCODE -ne 0) { throw 'Kiểm tra dependency Python' }
$env:CHAT_LIVE_ENABLED='false'
$env:LLM_PROVIDER='mock'
$env:CHAT_POLICY='local'
& $py -m pytest -q
& $py -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

Bài kiểm thử quota chỉ chạy khi có MySQL bỏ được với tên host quota-test-mysql và DB fooddelivery_quota_test. Áp dụng riêng SQL quota vào DB test đó. User foodchat chỉ có SELECT, INSERT, UPDATE, DELETE trên chat_daily_quota. Cấp CHAT_DB_HOST, CHAT_DB_NAME, CHAT_DB_USER, CHAT_DB_PASSWORD và CHAT_IDENTITY_HMAC_SECRET ngẫu nhiên riêng qua environment test. Đặt AI test cùng network internal và không publish MySQL. Không dùng production làm fixture. Với CHAT_POLICY=production và live tắt, chat phải báo không khả dụng. Không được giả thành LLM.

## 4. Web và Android

```powershell
Set-Location web
npm ci --ignore-scripts --no-audit --no-fund
if ($LASTEXITCODE -ne 0) { throw 'Kiểm tra Node và package lock' }
npm run lint
npm test
npm run build
$env:NODE_OPTIONS='--dns-result-order=ipv4first'
npm run dev -- --host 127.0.0.1 --strictPort
```

Mở http://127.0.0.1:5173 hoặc http://localhost:5173. Chọn một origin cho cả phiên vì bộ nhớ đăng nhập của hai origin tách biệt. Nếu máy có APP_CORS_ALLOWED_ORIGINS, cấu hình local cần có cả hai giá trị phân tách bằng dấu phẩy. Production vẫn chỉ cho phép domain đã duyệt. Vite chuyển /api và /ws tới localhost:8080. Kiểm tra /health tại 8000, /api/health tại 8080 và 5173, rồi /api/restaurants. Không bật thanh toán hay bản đồ thật. Bộ ảnh nằm tại web/public/catalog. Seed mặc định không chứa mapping catalog của DB website. Không restore DB website để lấy mapping.

```powershell
# Terminal mới tại root
Set-Location android
.\gradlew.bat --no-daemon :customer-app:assembleDebug :driver-app:assembleDebug testDebugUnitTest
```

Debug mặc định dùng http://10.0.2.2:8080/api/ của emulator. Dùng AVD test riêng, chọn đúng thiết bị, cài các file *-debug.apk trong customer-app/build/outputs/apk/debug và driver-app/build/outputs/apk/debug. Không cần google-services.json hay keystore phát hành cho smoke offline. Không trỏ vào production. Build Release yêu cầu foodexpressApiBaseUrl HTTPS chỉ định rõ và thuộc quy trình riêng.

## 5. Kiểm thử và kết thúc

Ở backend, chạy .\mvnw.cmd -B -ntp verify với Docker bật. Chạy thêm profile sau theo CI. Hai ca mạng và ca timeout mặc định được chọn theo profile.

```powershell
.\mvnw.cmd -B -ntp surefire:test -Dtest=TrackingStompFollowUpTest '-Dfollowup.network=true' '-Dspring.datasource.hikari.connection-timeout=1000' '-Dspring.datasource.hikari.validation-timeout=500' '-Dspring.datasource.hikari.data-source-properties.connectTimeout=1000' '-Dspring.datasource.hikari.data-source-properties.socketTimeout=1250'
```

Sau smoke, Ctrl+C các terminal dịch vụ, rồi trong terminal DB ban đầu chạy `docker stop $testDb` khi đã xác nhận không cần dữ liệu thử nữa. Đóng các terminal. Không dừng container của người khác.

## 6. Phân biệt cấu hình

docker-compose.yml tại root là cấu hình local cũ có port host cố định. Ưu tiên quy trình loopback riêng bên trên. Cấu hình triển khai V2 tách tại deploy/v2, không dùng để chạy local. Overlay được đọc theo thứ tự base, vps-private, vps-fcm, production, vietmap, haiku, full04g và review với project-directory là root. Các image release yêu cầu base và artifact ngoài Git. Không đưa khóa, file private hay image đã build vào repo. Không dùng ai_control.py cũ. Xem TEAM_TEST.md để nghiệm thu riêng từng vai trò.

## 7. Tra địa chỉ trên candidate

Mặc định tắt, nhập địa chỉ thủ công sau khi chọn vị trí. Chỉ profile local/test, không dùng chung prod hoặc production. Để kiểm thử, mở HTTP stub do nhóm kiểm soát trên 127.0.0.1, ví dụ cổng 18091. Trong terminal Backend trước khi chạy ứng dụng, đặt hai biến sau.

```powershell
$env:REVERSE_GEOCODING_ENABLED='true'
$env:REVERSE_GEOCODING_STUB_PORT='18091'
```

Stub nhận POST /reverse gồm lat, lng và trả JSON có addressLine từ dữ liệu mô phỏng. Chỉ dùng tọa độ giả lập. Không điền khóa dịch vụ. Kiểm thử tự động ReverseGeocodeServiceTest tự quản lý máy chủ HTTP thử nghiệm. Đóng terminal hoặc bỏ hai biến và khởi động lại Backend local để tắt. Không bật cờ này trên VPS.

## 8. Giao diện và dữ liệu

Banner phụ thuộc menu và quán hiện có. Ánh xạ 9 ảnh mặt tiền theo logo, dự phòng bằng cover. Có 97 ảnh hoạt động và 2 logo cũ để rollback. Ảnh chỉ là minh họa cho đồ án. Tuy nhiên dữ liệu seed không tương đương catalog trên VPS. Không nhập dump để tạo dữ liệu minh họa. Không đặt khóa client thật khi kiểm thử offline. Khi thử màn hình chọn điểm bằng trình duyệt, chặn request đi ngoài loopback hoặc dùng tài nguyên bản đồ nội bộ.

Kiểm thử guard TLS offline từ root bằng `python -B -m unittest discover -s tools/renewal`. Đây là bản adapter dành cho đợt vận hành đã duyệt riêng, chưa nối cron. Không chạy Certbot khi dựng môi trường nhóm.

## 9. Candidate Goal 3

- Không dùng MySQL 13326 đang phục vụ test thủ công để seed. Làm theo [hướng dẫn catalog](../../tools/catalog/README.md) với cờ --v1 cho DB mới 13329, volume foodexpress-goal3-v1-data, chỉ trên Docker Desktop của máy phát triển. Các cổng 13327, 13328 thuộc phiên bản lịch sử. Cần JAR Backend tương ứng, JDK 21 và Docker Desktop. Chạy backend riêng trên 18083 nếu dùng trực tiếp, hoặc proxy /api và /ws qua cùng origin Web. Không để Vite của candidate trỏ nhầm 8080 nếu đang dùng hai bộ cùng lúc.
- DB mới dùng +07:00. Không đổi múi giờ trên DB cũ có DATETIME hoặc cộng thêm giờ bằng SQL. Timestamp đơn hàng và ETA không offset trong JSON mang giờ Việt Nam. Giá trị có offset được chuyển đúng một lần tại client.
- Driver Debug có thể dùng -PfoodexpressApiBaseUrl=http://10.0.2.2:15175/api/ nếu staging Web 15175 đã proxy cả API và ảnh. Với cặp port 8080 và 5173 trên emulator, riêng ảnh /catalog/ tải từ 5173. Không dùng HTTP cho Release.
- Không đưa tài khoản test, private ENV, APK, báo cáo chứa dữ liệu cá nhân hoặc DB vào Git. Không gửi provider thật. Giữ Reverse OFF. Khởi tạo 9 quán chỉ là fixture local, không phải gói thay đổi dữ liệu production.

## 10. Kiểm tra và review

Fixture lịch sử --v1 ở dưới chỉ tạo V16. CP1/CP2 chỉ dùng 15 migration. Công cụ xác minh cả 17 file trước khi lấy tập lịch sử. Để thử checkout V17, dùng MySQL local độc lập, để Flyway của Backend hiện hành chạy đủ 17 file và xác nhận bảng cod_checkout_receipts trước khi thử COD. Không chạy lại fixture cũ trên DB đã nâng cấp hoặc trên staging đang phục vụ.

- Sau khi clone và kiểm tra đúng commit, tạo nhánh làm việc riêng từ SHA được review. Đưa thay đổi lên nhánh cá nhân và gửi PR so với nhánh tích hợp đã thống nhất. Không dùng force push, không đẩy trực tiếp lên main.
- Với fixture V1, dùng môi trường Python có Pillow, JDK 21, JAR mới và chạy lần lượt từ root. Chỉ áp dụng trên schema mới sau khi plan khớp. Không dùng lệnh init cho database đang chạy.

~~~powershell
python -B tools/catalog/check_assets.py --decode --require-approved
python -B tools/catalog/local.py init --v1
python -B tools/catalog/local.py plan --v1
python -B tools/catalog/local.py apply --v1
python -B tools/catalog/local.py verify --v1
~~~

- Đọc file tài khoản sinh riêng trên máy theo hướng dẫn catalog. Không chuyển cả file cho người thử. Kiểm tra role và URL đúng môi trường. Bật scheduler gán đơn riêng khi thử COD. Đặt TRACKING_ROUTE_ENABLED=false, CHAT_LIVE_ENABLED=false và giữ credential provider trống. Production lock yêu cầu trả lỗi khi AI tắt. Mặc định không gọi dịch vụ thật.
- Phân biệt ứng dụng test với bản ký chính thức. Khi proxy staging 15175 có sẵn, dùng android/driver-app/build-staging-debug.bat cho emulator. Cổng này không tự khởi động cùng Vite. Không cài đè nếu chữ ký khác.
- Trong đợt vận hành sau, chỉ dùng manifest đã ghim SHA và overlay cuối đúng phiên bản. Adapter renewal không sửa cron trên máy phát triển.
