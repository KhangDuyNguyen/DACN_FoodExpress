# Food Express • Master Goal 2

Candidate `feature/an-product-completion` so với `feature/an-production-v2` tại `189444a082f2faf320ea4f6eaf10f23b8960ea99`. Dùng [TEAM_SETUP](TEAM_SETUP.md) và [TEAM_TEST](TEAM_TEST.md) để chạy lại. Chưa merge hoặc phát hành. Kết quả CI phải khớp HEAD của nhánh. Hồ sơ bằng chứng kèm SHA sau push được đóng gói riêng.

## Phạm vi review

| Phụ trách review | Nội dung cần đối chiếu |
|---|---|
| An | Hai app, GPS, STOMP, vòng đời offer, Admin Monitoring, Explain và Lab, TLS |
| Dưỡng | Quản lý giới hạn tùy chọn, món và combo, giá cart, COD, trạng thái bán, dữ liệu đề xuất bên dưới |
| Khang | Hồ sơ, xác thực và địa chỉ, tìm nhà hàng theo tên món, contract Customer và Android |
| Điệp | Khuyến nghị và sự kiện chọn món, tương tác widget chat, Admin và lớp hiển thị quyết định |
| Cả nhóm | Kiểm thử theo vai trò, xác nhận các phần giao nhau trước khi tích hợp |

### Khách hàng và Merchant

- Header dùng dữ liệu giỏ và thông báo. Carousel tự đổi khoảng 5 giây, có dừng, bàn phím và vuốt. Chỉ hiện CTA khi xác định đích. Card quán dùng logo gốc, tạm dùng cover vì chưa xác minh điều kiện tạo ảnh mới miễn phí. Có thể thêm front WebP riêng trong catalogArt.ts theo tên file logo. Không cắt mockup.
- Tìm theo tên món hoặc quán, lọc theo loại ẩm thực và vị trí. Khoảng cách là đường chim bay. Không dùng Routing cho từng card. Giữ nguyên nguồn gợi ý. Từ ảnh, tên món hoặc nút thêm mở modal chung, từ quán mới điều hướng. Tính giá hiển thị theo lựa chọn, Server xác nhận giá thật.
- Merchant có thể cấu hình nhóm tùy chọn, giữ nhóm loại trừ chỉ chọn một. Chưa chỉnh dữ liệu bán hàng. Xem ca configurableToppingsThroughMerchantCartCodAndDelivery trong DriverFlowIntegrationTest.
- Web và Android Customer hỗ trợ gợi ý địa chỉ. Chỉ profile local hoặc test mới được bật stub loopback. Mặc định tắt, timeout 4 giây, 10 lượt mỗi người và 50 lượt toàn tiến trình mỗi ngày, không retry. Không coi đây là cơ chế quota bền vững để dùng thật. Giữ nhập tay nếu Backend cũ hoặc lỗi. Chưa có dịch vụ tra cứu thật được duyệt.
- Không sửa luồng thanh toán, thuật toán gán đơn, chính sách GPS, 15 migration, khóa HMAC, model, quota Chatbot hay cơ chế fail-closed.

### Điều phối

Dùng ba tab trên cùng trang giám sát. Đối chiếu timeline lời mời với snapshot quyết định, phân biệt đề xuất và người thực nhận. Tối đa 100 vòng trong bộ nhớ, trả tối đa 20 vòng, restart mất snapshot. Không dựng lại lịch sử dựa trên hiện trạng. Lab dùng điểm mô phỏng, trọng số mặc định 50/20/20/10 cho khoảng cách, hoàn tất, chấp nhận và đánh giá. Kết quả Lab không điều khiển đơn. Chạy DispatchParityTest và npm test với cùng 11 tình huống trong backend/src/test/resources/dispatch-parity.json.

### Quy trình vận hành TLS đề xuất cho Goal 3

1. Cần phê duyệt vận hành trước. Sao lưu script, cron, manifest và ghi nhận chứng chỉ, thời điểm hết hạn, SAN và phiên bản thực tế. Không chạy ai_control.py. Không sửa guard chung của các tác vụ khác.
2. Đối chiếu v2-images.json đã nghiệm thu với manifest tin cậy và image thật. Mốc tham chiếu Web final-review-v2 là `sha256:e53fca4ff31ccb0fa3db1ea3a0694828dbcd735b571eaf0e98c37e50b2a0e80a`. Nếu release thay đổi phải duyệt manifest tương ứng. Đặt bản đã xác minh tại reports/v2-images.json của deployment, kiểm tra cả PUBLIC_SECURITY_GATE_04.json. Không sinh manifest tin cậy từ chính container đang cần xác minh.
3. Thử trên bản sao renew_certificate_04.py, chỉ đổi nguồn guard của Web sang tools/renewal/v2_guard.py, giữ host_guard, khóa chạy, kiểm tra domain, mount, cổng và Nginx. Gọi verify_renewal với mã thoát Certbot, kết quả so sánh chứng chỉ trước/sau và cờ dry-run. Lỗi thì dừng. Không reload khi chứng chỉ không đổi. Không dùng Python tối ưu hóa bỏ assertion.
4. Kiểm tra offline, sau đó xin quyền Certbot dry-run, xác nhận không thay cert. Chỉ cập nhật script mà cron sử dụng sau khi kiểm tra đạt. Khi gia hạn thật chỉ reload nếu cert mới hợp lệ và nginx -t đạt. Đối chiếu HTTPS sau thao tác. Khi sai lệch, khôi phục script và cron đã lưu, không tự thay cert hay nới guard. Adapter chưa lắp vào VPS.

## Nghiệm thu trước khi push

| ID | Kết quả và mức chứng minh |
|---|---|
| P0-01/11 | DB thử 43 bảng, 15 checksum Flyway khớp. Không có diff migration, catalog hay cấu hình riêng. Quét mẫu secret trên đường dẫn và nội dung trước push. |
| P0-02–09 | Spring MockMvc + MySQL Testcontainers. Đăng nhập và RBAC, phiên giỏ, kiểm tra giá và khả dụng, Merchant cấu hình topping, COD, nhận và giao hàng, DriverStatus, tranh chấp, vị trí và STOMP. 110 lớp, tổng 1.496 ca ở profile mặc định, 1.493 PASS, 3 SKIPPED. |
| P0-10 | AI pytest 114 PASS, 1 cảnh báo. Provider mô phỏng, kiểm tra quota MySQL và HMAC. Backend thiếu profile local đã từ chối MOCK bằng 503 trong một lượt chạy sai cấu hình. |
| P1-01–05, P2-02 | Web lint, build và 172/172 test. Chrome với API mô phỏng, 320/360/390/414/768/1440 px, 90 lượt kiểm tra đầu/giữa/cuối trang chủ, hồ sơ, menu, giỏ, checkout. Modal ở 6 chiều rộng. Giá, giữ trang, 429, nhập tay, phản hồi cũ, vuốt banner, phím Escape, hủy đổi quán và trạng thái không bán. Đã sửa tràn trang ở 320 px. |
| P1-06–08 | Gradle Debug và Release chưa ký. Customer 114/114 gồm 5 LiveApiFlowTest, Driver 39/39 và 8 nhóm host. JAR local + MySQL tạm + AI local, 3 đơn COD. Luồng giao hoàn chỉnh kiểm tra bằng API trong DriverFlowIntegrationTest. Không ghép các lớp này thành tuyên bố hai điện thoại đã giao dịch thật. |
| P1-09–11 | Chrome với SDK và API giả lập, 18 tổ hợp tab và kích thước, polling tối đa một request đồng thời, có ca mất mạng và phục hồi, gỡ 6/6 bản đồ. Java và TypeScript dùng 11 kịch bản chung. Trong kiểm thử tích hợp, Admin khớp dữ liệu OFFERED và ACCEPTED của MySQL, điểm và thứ hạng giữ nguyên sau khi nhận. |
| P1-12 | 6 test guard TLS offline. Chưa vận hành trên VPS. |
| P1-13 | Chỉ dùng run CI của đúng SHA candidate sau khi push. Xem kết quả kèm hồ sơ bàn giao, không kế thừa CI Goal 1. |

Backend local chạy hai đợt vì phiên Maven bị gián đoạn. Giữ XML 80 lớp, bổ sung 30 lớp còn lại, chạy lại DriverFlowIntegrationTest có assertion mới và chỉ tính một lần. Profile mạng TrackingStompFollowUpTest đạt 56/57, bỏ qua defaultAcquisitionTimeoutCharacterization đã chạy ở mặc định. Hai ca timeout và phục hồi MySQL được bật ở profile này. Còn một ca riêng previewMapBridge yêu cầu FE_MAP_BRIDGE cho phiên preview chủ động, không bật trong regression. Không cộng trùng hai profile. Các bộ ảnh Roborazzi bị loại khỏi task test mặc định theo cấu hình cũ, chưa nghiệm thu bằng các bộ đó.

### P2-01 • Hiệu năng

- AVD x86_64 720×1280, 4 vCPU, 2 GB, chờ ổn định, Debug qua ADB reverse đến HTTP stub. Năm lần COLD là 5448, 4823, 4530, 4611, 4790 ms. Năm lần WARM giữ PID là 449, 400, 389, 354, 1328 ms. Trung vị 4790 và 400 ms, 10/10 có focus và một lần tải danh sách mỗi lần, không ghi nhận ANR của app. Driver mở màn hình giới thiệu trong 2212 ms ở đợt kiểm tra đầu. Ảnh emulator và dữ liệu mô phỏng tách khỏi test Retrofit trên JVM.
- Trước đó AVD khởi động cùng build nặng có System UI hoặc Launcher ANR và timeout. Một lượt đo dùng cờ Activity Manager không hỗ trợ nên bị loại. Đợt AVD ổn định khi chưa phục vụ dữ liệu đạt trung vị 2900/372 ms, không dùng làm đối chứng tốc độ tải catalog. Chưa quy được độ trễ lịch sử 31 giây cho Hilt, Firebase hay session. Đo bổ sung sau push bằng ba lượt Debug có gắn mốc tạm, trung vị khôi phục phiên 60 ms, tải danh sách 1.082 ms, không có cấu hình Firebase thật. Xem hồ sơ ZIP để phân biệt phép đo này với APK candidate. Không tăng timeout.
- Đếm tại HTTP stub cùng cấu hình cho thấy mở danh sách gọi 2 lần trước sửa vì khởi tạo và phát lại từ khóa rỗng. Sau sửa còn 1. Hủy tác vụ tìm cũ, báo lỗi tiếng Việt, có thể thử lại. Trên AVD không mạng, chỉ tải ảnh qua loopback với Debug cấu hình rõ ràng. Không thay đường HTTPS Release. Hai app vẫn 1.0 (1), package không đổi, Release không debug, không cleartext, không có QA activity.
- Chrome desktop cùng catalog mô phỏng, tổng JS build từ 3.311.975 lên 3.357.581 byte, catalog 3.668.139 byte giữ nguyên. Trang chủ tải 10 lên 16 ảnh, 28 lên 43 tài nguyên, không ảnh lỗi. API 6 lên 8 do lấy menu cho hai đích carousel, không gọi Routing. Đây là số đếm trong một phiên, không phải đo tốc độ Internet.

## Còn lại khi chuyển giai đoạn

- Chủ module review và kiểm thử vai trò trên cùng candidate. Chưa merge. Khi gặp lỗi, giữ nhánh V2 và không đưa candidate vào release.
- Thiết bị thật, GPS nền và độ trễ, FCM, Wi-Fi/4G, mất mạng, tải Vietmap, tra địa chỉ thật, LLM và thanh toán chưa chạy. Cần cấu hình Firebase riêng, duyệt điều kiện sử dụng, chi phí và hạn mức trước khi bật dịch vụ.
- Chưa có căn cứ ký chính thức, alias, fingerprint hoặc khả năng cập nhật APK đã cài. Kiểm tra trước khi tăng phiên bản và ký. Không chia sẻ khóa trong Git.
- Chờ duyệt ảnh mặt tiền, nội dung catalog, kiểm tra TLS trên VPS, backup, restore cách ly, kế hoạch cutover và rollback. Không tự chuyển giai đoạn.

## Danh sách dữ liệu chờ duyệt cho Goal 3

Nguồn là bản kiểm kê catalog cũ, chưa đọc lại production. 24 món có mô tả “Món demo mô phỏng; ảnh placeholder tự tạo.” và 4 combo ghi “Combo mô phỏng phục vụ đồ án” trong bản kiểm kê. Dưỡng cần kiểm tra lại trước khi cập nhật. So khớp loại, ID, quán, tên, mô tả cũ và thành phần, bỏ qua dòng đã thay đổi. Giữ giá, ảnh, thành phần, ID và trạng thái. Lưu giá trị trước đổi để khôi phục từng dòng.

| Loại và ID | Quán | Tên | Mô tả đề xuất |
|---|---|---|---|
| item 137 | Demo Bếp Việt | Cơm gà nướng | Cơm dùng cùng gà nướng. |
| item 138 | Demo Bếp Việt | Cơm thịt kho | Cơm với thịt kho, có thể chọn thêm món kèm theo thực đơn. |
| item 139 | Demo Bếp Việt | Cơm đậu hũ | Cơm ăn kèm đậu hũ. |
| item 140 | Demo Bếp Việt | Bún gà | Bún dùng cùng thịt gà. |
| item 141 | Demo Bếp Việt | Bún chay | Bún chay theo thực đơn của quán. |
| item 142 | Demo Bếp Việt | Bún thịt nướng | Bún ăn kèm thịt nướng. |
| item 143 | Demo Bếp Việt | Canh rau | Canh rau dùng kèm bữa chính. |
| item 144 | Demo Bếp Việt | Salad xanh | Salad rau xanh ăn kèm. |
| item 145 | Demo Bếp Việt | Rau xào | Rau xào dùng kèm cơm hoặc bún. |
| item 146 | Demo Bếp Việt | Trà chanh | Trà pha cùng chanh. |
| item 147 | Demo Bếp Việt | Nước cam | Nước cam dùng kèm bữa ăn. |
| item 148 | Demo Bếp Việt | Nước suối | Nước suối. |
| item 149 | Demo Mì & Cơm | Mì gà | Mì dùng cùng thịt gà. |
| item 150 | Demo Mì & Cơm | Mì bò | Mì ăn kèm thịt bò. |
| item 151 | Demo Mì & Cơm | Mì nấm | Mì với nấm. |
| item 152 | Demo Mì & Cơm | Cơm trứng | Cơm ăn kèm trứng. |
| item 153 | Demo Mì & Cơm | Cơm cá | Cơm dùng cùng cá. |
| item 154 | Demo Mì & Cơm | Cơm nấm | Cơm ăn kèm nấm. |
| item 155 | Demo Mì & Cơm | Súp rau | Súp rau dùng kèm bữa chính. |
| item 156 | Demo Mì & Cơm | Đậu hũ sốt | Đậu hũ kèm sốt của quán. |
| item 157 | Demo Mì & Cơm | Salad bắp | Salad với bắp. |
| item 158 | Demo Mì & Cơm | Trà đào | Trà hương đào. |
| item 159 | Demo Mì & Cơm | Trà tắc | Trà pha cùng tắc. |
| item 160 | Demo Mì & Cơm | Nước suối | Nước suối. |
| combo 1 | Demo Bếp Việt | Combo demo 1 | Gồm 1 × Cơm gà nướng và 1 × Trà chanh. |
| combo 2 | Demo Bếp Việt | Combo demo 2 | Gồm 1 × Cơm thịt kho và 1 × Nước cam. |
| combo 3 | Demo Mì & Cơm | Combo demo 1 | Gồm 1 × Mì gà và 1 × Trà đào. |
| combo 4 | Demo Mì & Cơm | Combo demo 2 | Gồm 1 × Mì bò và 1 × Trà tắc. |

Tách riêng cấu hình topping. Với món 138 chỉ sau khi Merchant xác minh đúng nhóm chứa rau và trứng, cho phép hai lựa chọn bằng maxSelect 2, giữ minSelect phù hợp. Không áp cho nhóm loại trừ. Đối chứng 40.000 + 5.000 + 7.000 = 52.000 một phần, 104.000 hai phần. Không dùng SQL cập nhật hàng loạt.


## Đối chứng CI và cấu hình thử mạng

Hai lần trên e3f90c0, verify thành công nhưng bước tạm dừng MySQL hết thời gian chờ thu hồi phiên ở giây thứ tư. Lần hai driver JDBC ghi khoảng 4.115 ms kể từ gói tin trước khi báo lỗi đọc TLS lúc setReadOnly. Socket timeout giới hạn từng lần đọc, không giới hạn cả quá trình lấy connection và mở transaction. Chưa khẳng định chính xác thời gian nằm ở từng bước. Cùng cấu hình 2.000 ms có ba lượt local đạt và hai lượt GitHub thất bại. Chưa chứng minh cấu hình cũ ổn định trên Linux.

Profile mạng trong CI và TEAM_SETUP dùng 1.250 ms cho từng lần đọc, dành phần còn lại cho lấy kết nối và dọn phiên. Giữ nguyên các test, TLS, MySQL thật trong container, thời gian chờ thu hồi 4 giây, watchdog 5 giây, kiểm tra không nhận bản tin và phục hồi sau sự cố. Không thay đổi cấu hình runtime. Không ngoại suy thời hạn này cho production. Xem CI trên SHA mới và cả hai lần cũ trong gói bằng chứng.
