# AgentLeAn • Food Express Team V2

## Trạng thái hiện tại

Master Goal 2 • Candidate feature/an-product-completion, từ 189444a. Đã kiểm thử local và đối chứng lỗi CI ở bước thử mất DB, xem [báo cáo và giới hạn](docs/handover/MASTER_GOAL_2_REVIEW.md). Xác minh CI đúng SHA sau khi push, chờ review của nhóm. Chưa phát hành.

Nhánh feature/an-production-v2 tích hợp snapshot Production V2 với main tại c7b573acd9a211d90343606ceb7de8ca1a197654. Đây là baseline của candidate. Trạng thái public và SHA cuối cùng cần đối chiếu trực tiếp trên GitHub. Không coi nhánh tích hợp là main. Xem [hướng dẫn cài đặt](docs/handover/TEAM_SETUP.md) và [checklist từng vai trò](docs/handover/TEAM_TEST.md).

- Web Vite và Nginx proxy /api cùng /ws đến Spring Boot Java 21. MySQL 8.4 và Flyway giữ 14 migration cũ, thêm chat_daily_quota. AI FastAPI có quota HMAC và chính sách fail-closed. Mock chỉ dùng khi cấu hình local hoặc test được cho phép.
- Android Customer và Driver 1.0, versionCode 1. Debug dùng emulator, Release cần truyền endpoint HTTPS rõ ràng. Không dùng bản ký phát hành để thử.
- Không tự thay đổi workspace. Trước khi chuyển cần thông báo nguồn cũ và mới, lý do, phiên bản, nội dung bảo toàn và nơi cần mở trong IDE rồi chờ An xác nhận.
- Các nâng cấp chỉ có trên candidate, chưa thay đổi production. Mọi thay đổi liên module cần review theo CONVENTIONS và GIT-WORKFLOW.

## Kế hoạch hiện hành

- [x] Đối chiếu 242 đường dẫn, 29 vị trí có nguy cơ xung đột và 83 đường dẫn chồng lấn công việc local. Giữ 59 file chỉ có trên main, không khôi phục màn hình đăng nhập Driver placeholder.
- [x] Xác minh migration, scheduler, phản hồi Chatbot khi lỗi, build, kiểm thử, chuẩn bị clone độc lập.
- [ ] Nhóm test theo từng vai trò trên commit được công bố, ghi nhận lỗi tái hiện và owner. Review PR trước khi merge.
- [x] Goal 2 • UI Customer và Merchant, Android, COD, tra địa chỉ local, Smart Dispatch ba tab và test parity, guard TLS mô phỏng.
- [ ] Kiểm tra CI đúng SHA, chủ module review, nghiệm thu thiết bị và vận hành ở giai đoạn sau.

## Nhật ký phiên làm việc

### 2026-12-14 17:15 • Giờ Việt Nam • Master Goal 1

Tích hợp các module Backend, AI, Web, Android, 32 ảnh minh họa đã xác nhận quyền chia sẻ, cấu hình mẫu và tài liệu nhóm. Tách overlay triển khai vào deploy/v2. Không sửa các migration cũ. Giữ test migration và profile STOMP trên main, đồng bộ hook khóa dòng DriverStatus. Scheduler chấp nhận cả hai biến, tên APP ưu tiên. Tách riêng context kiểm tra default khỏi system property Surefire và kiểm thử 14 trường hợp cấu hình. Giữ ba fixture ảnh Android có giấy phép và hash kiểm chứng trong androidTest.

### Kết quả thực tế

- PASS • MySQL mới từ 0 lên 43 bảng, Flyway 15/15, SHA-256 và CRC theo Flyway. Nginx kiểm tra SPA, /api/health, /api/restaurants và 32/32 ảnh. Không dùng DB thật.
- PASS • Maven verify và kiểm tra các lớp còn lại sau gián đoạn. Tổng 108 lớp, 1477/1480 ca profile mặc định đạt, 3 bỏ qua. DriverStatus C01/C02 đạt. Chạy thêm surefire:test TrackingStompFollowUpTest theo đúng bộ tham số CI, 56/57 đạt, một ca dành riêng cho mặc định. Hai profile bao phủ chéo các ca mạng. previewMapBridge cần môi trường preview riêng, không bật trong regression.
- PASS • Web npm ci offline, lint, 149/149 test, production build. Chrome với menu mô phỏng ở 320, 360, 390, 414, 768 và 1440 px, ba vị trí cuộn, không có giao nhau giữa nút trợ lý đóng và nút thêm món. Không dùng kiểm thử mô phỏng để kết luận về VPS.
- PASS • pytest AI 114 ca, một cảnh báo, dùng mạng cách ly và quyền DB giới hạn. Không gọi nhà cung cấp thật.
- PASS • Gradle assembleDebug, testDebugUnitTest và Driver assembleDebugAndroidTest. Customer 110/110 gồm 5 LiveApiFlowTest dùng Backend thật trên DB thử, AI mock. Driver 39/39 và tám nhóm host. Khi DB trống chưa có combo, test mua combo thất bại. Chuẩn bị đúng một combo bằng API Merchant rồi chạy lại đạt, giữ nguyên assertion.
- PASS hiển thị trên emulator API 37 • Driver và Customer đều có UI và focus. FAIL riêng thời hạn chờ am start -W của Customer Debug trên AVD lạnh. Có lần khung hình đầu xuất hiện sau khoảng 31 giây. Mở lại hoạt động, đối chứng sau biên dịch trước trên AVD thử mất 6,451 giây. Ghi nhận độ trễ dựng khung hình và chi phí khởi động trên emulator. Chưa đủ bằng chứng để quy cho một nguyên nhân duy nhất. Không thay đổi logic để che timeout.
- NOT RUN • GPS thiết bị thật, bản đồ hoặc Routing thật, FCM từ xa, LLM thật, thanh toán thật, phát hành APK và triển khai VPS. Giữ các bước này ngoài đợt tích hợp.

### 2026-12-14 17:43 • Giờ Việt Nam • Xác minh clone và CI

- Nhánh feature/an-production-v2 đã push bốn commit 70b7b3c, c674538, c52a94d và e83dd48. Đối chiếu GitHub tại e83dd48 khớp local, main giữ c7b573a. Không merge. SHA sau chỉnh cấu hình CI xem trực tiếp trên nhánh.
- PASS • Clone tạm từ nhánh local, 1.064 file khớp sau chuẩn hóa xuống dòng, 15 migration, Maven package, npm ci và build, kiểm tra cú pháp Python, hai assembleDebug offline. Quét archive và git diff --check không phát hiện bí mật mới hoặc lỗi whitespace. Giữ 59 file riêng của main. Không đưa dữ liệu private vào repo.
- FAIL • Job AI lần push đầu thiếu CHAT_POLICY. Trong Docker không mạng chỉ có LLM_PROVIDER=mock, pytest tái hiện 39 lỗi do policy mặc định chặn. Chỉ thêm CHAT_POLICY=test vào job AI của .github/workflows/ci.yml. Không đổi policy ứng dụng, production lock hoặc assertion.
- PASS • Cùng lệnh python -m pytest -q với policy test đạt 98 ca, 16 ca cần DB cách ly bỏ qua, một cảnh báo. Bộ đầy đủ 114 ca có MySQL riêng đã đạt trước đó. Xem Actions trên đúng SHA cho kết quả CI. Nhóm review theo TEAM_TEST trước khi merge.

### 2026-12-14 19:00 • Giờ Việt Nam • Bắt đầu Master Goal 2

- PASS • Đối chiếu working tree sạch, remote V2 189444a và main c7b573a trước khi tạo nhánh.
- Bắt đầu đo startup AVD, tích hợp gợi ý địa chỉ với stub, nâng cấp Customer, Merchant và Dispatch. Kết quả Goal 1 chỉ là baseline. Chưa nghiệm thu provider hoặc thiết bị thật.

### 2026-12-14 19:21 • Giờ Việt Nam • Tích hợp candidate

- Nhánh feature/an-product-completion từ 189444a. Đã thêm giao diện Customer, Merchant options, tìm món, reverse stub, Android Customer, ba tab Admin, adapter TLS và test. Không sửa 15 migration hoặc thuật toán gán đơn.
- PASS • Maven targeted 29 ca, DispatchParityTest 11 kịch bản, pytest 114 ca với MySQL tmpfs, npm test 172 ca, lint và build Web, kiểm thử guard offline 6 ca. Chrome mô phỏng xác nhận 18 tổ hợp Admin và 90 lần kiểm tra Customer sau khi sửa tràn ngang ở 320 px. Hai app build Debug và Release chưa ký bằng Gradle offline.
- FAIL • AVD khởi động trong lúc máy bận có timeout và thông báo ANR của System UI hoặc Launcher. Tách phép đo khỏi build nặng. Đang chạy regression Backend, chưa công bố kết quả CI mới.
- NOT RUN • Thiết bị thật, dịch vụ bản đồ, LLM, FCM, thanh toán, phát hành, chỉnh cron và VPS.

### 2026-12-14 20:31 • Giờ Việt Nam • Kết quả kiểm thử Master Goal 2

- Nhánh feature/an-product-completion, HEAD sản phẩm 1c57a81. Bổ sung kiểm tra Admin trước/sau accept, xử lý request danh sách trùng và lỗi kết nối trên Customer, ảnh local qua ADB và nút trợ lý. Cập nhật TEAM_SETUP, TEAM_TEST, thêm MASTER_GOAL_2_REVIEW. Không xóa file, không đổi migration, workspace hay production.
- PASS • Maven verify chạy theo hai đợt và surefire:test profile mạng, đủ 110 lớp. Trong 1.496 ca, 1.493 đạt ở mặc định, hai ca bổ sung đạt ở profile mạng. SKIPPED • previewMapBridge cần phiên preview riêng. Không cộng hai lần các ca trùng.
- PASS • Gradle testDebugUnitTest với liveApi local đạt 114 Customer và 39 Driver, assembleDebug và assembleRelease chưa ký, CRC và manifest. AVD với HTTP stub trung vị cold 4,790 giây, warm 0,400 giây. 10 lần khởi động chỉ tải danh sách một lần mỗi lượt. Chrome bổ sung 6 ca đạt.
- FAIL đã xử lý • Fixture runner đọc sai trường gây 401 và thiếu profile local gây 503. Chạy lại đúng profile và fixture trên DB độc lập đạt. Không sửa policy Chatbot. Còn giới hạn trace khởi động, ảnh mặt tiền thay bằng cover, FCM và GPS thật chưa thử.
- NOT RUN • Chưa chạy dịch vụ trả phí, ký APK, Certbot hoặc thay đổi website. CI phải xem trên commit tài liệu cuối, không dùng kết quả lịch sử.

### 2026-12-14 21:11 • Giờ Việt Nam • CI và đối chứng sau push

- feature/an-product-completion, HEAD trước thay đổi e3f90c0. Sửa riêng profile thử mạng trong .github/workflows/ci.yml, đồng bộ TEAM_SETUP, bổ sung MASTER_GOAL_2_REVIEW và nhật ký. Không sửa test, source ứng dụng hoặc dữ liệu thật.
- FAIL • Cả hai lần GitHub 49298095001 dừng ở TrackingStompFollowUpTest:1020, transaction gặp timeout khi setReadOnly. Web, AI và Android đạt. Giữ nguyên bằng chứng, không bỏ ca hoặc tăng thời gian chờ.
- PASS • Maven surefire:test đối chứng local 3/3 với 2.000 ms. Profile mới 1.250 ms đạt 56, bỏ qua đúng ca đối chứng timeout mặc định đã chạy ở verify. Tách chi phí đọc socket TLS khỏi ngân sách toàn bước 4 giây. Cần đối chiếu CI sau push.
- PASS • Chrome kết nối JAR và MySQL thử, Merchant chỉnh maxSelect và Customer thêm hai phần 104.000đ. AVD Driver nhận vị trí mô phỏng từ Android test provider và báo online, Backend ghi nhận GPS. Chưa nghiệm thu GPS thiết bị thật. Dịch vụ thật và cutover NOT RUN.
