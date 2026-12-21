# Checklist nhóm • Chỉ dùng DB thử nghiệm

Ghi commit, thời gian, môi trường, vai trò, thao tác, mong đợi, kết quả thực tế, mã lỗi và bằng chứng đã che thông tin nhạy cảm. Đây là checklist kiểm tra của từng người trên clone riêng. Không dùng kết quả CI thay cho kiểm thử vai trò. Không dùng tài khoản thật. Không tạo đơn trên VPS. Không dùng định danh hoặc GPS cá nhân, không mở khóa provider. Dùng dữ liệu giả lập có nhãn rõ.

## Chuẩn bị

- [ ] Đúng SHA được nhóm duyệt, 17 migration thành công, 48 bảng trên schema mới gồm history, có chat_daily_quota và cod_checkout_receipts. Không có địa chỉ DB production hoặc credential thật.
- [ ] Tạo tài khoản thử nghiệm riêng theo quy trình nghiệp vụ. Với fixture V1 cần 9 quán, 9 Merchant riêng, một Admin nội bộ, ba Driver được duyệt và một Customer. Nếu thiếu fixture, ghi BLOCKED kèm phần thiếu. Catalog seed khác catalog website.
- [ ] Đăng nhập đúng vai trò và thử đường dẫn role khác. API phải từ chối truy cập trái quyền. Không lưu token vào ảnh hoặc báo cáo.
- [ ] Đối chiếu kết quả nghiệp vụ từ UI qua API tới DB thử nghiệm. Ghi SIMULATED cho mock GPS hoặc provider stub.

## Android Retrofit • Chuẩn bị 5 ca tích hợp tùy chọn

Dùng đúng MySQL mới từ 17 migration, Backend profile local và AI local mock theo TEAM_SETUP. Không đặt biến cho provider thật. Đây là các ca có ghi dữ liệu. Không dùng URL công khai.

Dùng một DB khác dành riêng cho LiveApiFlowTest. Quán seed 13 đã ẩn trên fixture V1. Không mở lại quán để chạy test.

1. Sau Flyway, mở chi tiết quán số 13 và đối chiếu tên Cơm Nhà Demo - Chi nhánh Quận 1. Nếu không đúng, dừng kiểm tra fixture. Test LiveApiFlowTest dùng cố định ID này.
2. Dùng tài khoản Merchant thử của quán theo fixture trong ComboIntegrationTest. Trong quản lý combo, tạo một combo đang bán gồm hai món khác nhau, còn bán, không cần tùy chọn, mỗi món một phần. Giá đề xuất bằng 90% tổng giá hai món. Có thể dùng API Merchant POST /api/merchant/restaurants/13/combos với cùng dữ liệu. Không chèn SQL hoặc sửa migration.
3. Kiểm tra GET /api/restaurants/13/menu có ít nhất một phần tử combos với isAvailable=true. DB mới chưa có combo, khi đó customerCanOrderACombo thiếu dữ liệu đầu vào.
4. Từ thư mục android chạy ` .\gradlew.bat --no-daemon -PliveApi=http://127.0.0.1:8080/api/ :customer-app:testDebugUnitTest `. Khi PowerShell tách tham số, đặt nguyên đối số -PliveApi trong dấu nháy đơn. Không thêm tùy chọn này khi chạy unit test thiếu Backend.
5. Xem customer-app/build/test-results/testDebugUnitTest. Cần đủ 5 ca LiveApiFlowTest chạy, không skip. Kiểm tra đăng nhập và COD, mua combo, ETA, địa chỉ và hỗ trợ, recommendation và chat mô phỏng. Dữ liệu thay đổi sau mỗi lần nên khởi tạo DB test mới cho lượt độc lập.

## Customer • Web và app

- [ ] Đăng ký, đăng nhập, đăng xuất, refresh liên kết sâu. Không còn quyền sau đăng xuất.
- [ ] Tìm quán, xem menu, combo và tùy chọn. Kiểm tra ảnh và fallback, giá đúng nguồn. Kiểm tra nút Chatbot ở 320, 390 và 1440 px tại nhiều vị trí cuộn.
- [ ] Sửa số lượng, kiểm tra phí và tổng, đặt một đơn COD thử. Merchant tương ứng nhận đúng món. Thử mất kết nối khi xác nhận và kiểm tra không tạo đơn trùng.
- [ ] Theo dõi chính đơn vừa tạo, kiểm tra trạng thái sau khi kết nối lại. Provider tắt phải báo lỗi phù hợp, không hiển thị MOCK như phản hồi thật.

## Merchant

- [ ] Đăng nhập hai tài khoản, không thấy đơn riêng của quán còn lại. Kiểm tra quyền sửa menu, giá, combo và trạng thái quán.
- [ ] Xác nhận đơn COD, chuẩn bị và bàn giao. Customer nhận trạng thái đúng. Tải lại trang để kiểm tra dữ liệu còn nguyên.
- [ ] Xem doanh thu theo ngày. Phân biệt thiếu lịch sử hoặc fallback forecast với dự báo thật.

## Admin

- [ ] Xét duyệt Merchant và Driver bằng tài khoản thử. Không cho phép đăng ký public quyền Admin.
- [ ] Kiểm tra dashboard, đơn, voucher và support. Không ghi lịch sử cá nhân vào bằng chứng.
- [ ] Driver Monitoring khi danh sách trống và khi có ba tài xế mô phỏng. Kiểm tra stale >60 giây, không tạo tọa độ giả, polling không chồng lấn. Bản đồ thật ngoài phạm vi.
- [ ] Đối chiếu điểm, thứ hạng và lịch sử offer theo quyết định thật trong DB test. Snapshot mất sau restart phải thể hiện thiếu dữ liệu. Không tính lại để giả làm quyết định cũ.

## Driver

- [ ] Offline → online với GPS mô phỏng hợp lệ. Tài khoản chưa được duyệt hoặc bận không được nhận thêm đơn.
- [ ] Trên DB riêng và scheduler thử nghiệm đã bật, ba Driver lần lượt từ chối, hết hạn và nhận. Đảm bảo chỉ một người giữ đơn khi xử lý đồng thời.
- [ ] Nhận món, cập nhật vị trí, mất mạng và kết nối lại. Đối chiếu STOMP với Customer và Admin. Không gọi Routing hoặc FCM thật.
- [ ] Hoàn tất COD, đối chiếu tổng tiền, lịch sử và trạng thái rảnh. Ghi rõ hạn chế khi chưa có điện thoại thật.

## API cần đối chiếu

| Luồng | Yêu cầu | Kết quả cần thấy |
|---|---|---|
| Giám sát | GET /api/admin/driver-monitoring với ADMIN | now, drivers, decisions và outcomes. Tối đa 20 vòng gần nhất. Tọa độ có thể null. Driver offline rảnh bị loại. Không lưu response vào log. |
| Gán đơn | Đọc decisions và outcomes trong cùng phản hồi | Vòng quyết định có orderId, at, offerId, winner, entries. Mỗi entry nêu reason, rank, km, points và total khi có. Sau restart không có snapshot cũ. |
| Driver | GET /api/driver/orders/current và GET /api/driver/orders/{orderId}/details | Hiển thị đúng đơn của Driver, tiền, món và số lượng. Kiểm tra từ chối khi sai chủ sở hữu. |
| Tracking | GET /api/orders/{id}/tracking/route | Chỉ Customer sở hữu đơn đang giao. Dùng stub hoặc tắt route ở local. Không thử hàng loạt với provider thật. |
| Trợ lý | POST /api/ai/chat, GET /api/ai/chat/history | Không lưu phản hồi không hợp lệ. Trong production tắt live phải báo lỗi. Chỉ chấp nhận LLM Anthropic khi đủ cấu hình. |

## Kết thúc

- [ ] Dừng đúng dịch vụ test của cá nhân, giữ nguyên hệ thống khác. Không đưa DB, ảnh chứa thông tin cá nhân, .env hay log thô lên GitHub.
- [ ] Mỗi lỗi có người phụ trách, mức ưu tiên và thao tác tái hiện. Chỉ lên kế hoạch POST-RELEASE FIX & UX POLISH sau khi nhóm duyệt.

## Master Goal 2 • Bổ sung nghiệm thu candidate

- [ ] Customer mở ảnh hoặc tên món đề xuất. Kiểm tra đúng quán, tùy chọn, số lượng và ghi chú. Sau khi thêm phải ở nguyên trang. Từ chối thay giỏ khác quán phải giữ giỏ. Bấm tên quán để vào thực đơn.
- [ ] Merchant cấu hình Thêm phần cho món thử 40.000đ, nhóm tùy chọn 0–2, rau 5.000đ và trứng 7.000đ. Đối chiếu 40/45/47/52 nghìn, hai phần 104 nghìn ở cart và preview. Thử nhóm một lựa chọn, món hết, quán đóng, đổi trạng thái giữa lúc đặt và combo thiếu món.
- [ ] Tìm theo tên món và tên quán, kết hợp loại ẩm thực, vị trí giả lập và phân trang. Khoảng cách là đường chim bay. Thử từ chối quyền và xóa vị trí. Không có request Routing cho card.
- [ ] POST /api/users/me/addresses/reverse-geocode chỉ dùng cho Customer, JSON gồm lat, lng. Với stub bật, nhận addressLine. Thử 400, 429, 503, timeout, chuyển điểm và gõ thủ công khi đang đợi. Không cho response cũ ghi đè. Mặc định tắt và Backend cũ vẫn dùng nhập tay.
- [ ] Admin giám sát với API thử. Đổi tọa độ, offline có đơn, thiếu GPS, mất mạng và phục hồi. Đối chiếu quyết định gốc và trạng thái lời mời. API chỉ trả 20 vòng gần nhất từ bộ nhớ 100 vòng, mất khi restart.
- [ ] Dispatch Lab chỉ mô phỏng. Thử kéo điểm, đổi trạng thái, chỉnh sai tổng trọng số, reset, đồng điểm và cooldown. Không tạo đơn hay gọi provider. Chạy DispatchParityTest và web/src/pages/admin/dispatchSimulation.spec.ts với cùng fixture.
- [ ] Driver nhận/từ chối/hết hạn, GPS giả lập mới/cũ, reconnect. Đo riêng điện thoại thật, FCM, chạy nền và chuyển 4G trong Goal 3.
- [ ] Dùng 320, 360, 390, 414, 768 và 1440 px. Kiểm tra cuộn, popup, focus, giảm chuyển động, header và bàn phím. Không tính stub là kết quả provider thật.

## Master Goal 3 • Nghiệm thu candidate cách ly

1. Customer thử đăng nhập riêng từ cả hai host local cổng 5173. Đối chiếu session, ngày, giờ đặt và ETA qua 00:00 theo Việt Nam. Thử cả trình duyệt khác múi giờ. Banner giữ nguyên khi lọc, reduced motion dừng tự chuyển. Kiểm tra 9 quán, 8 cuisine, 66 món và 4 combo khi dùng fixture Goal 3. Khám phá tải theo yêu cầu. Số gợi ý có thể dưới 8 và phải khớp API.
2. Merchant kiểm tra chỉ quán mình quản lý, ảnh, trạng thái, topping, lịch sử và doanh thu. Cơm thịt kho + rau + trứng = 52.000đ, hai phần 104.000đ chưa phí. Khác quán cần xác nhận. Đóng quán hoặc hết hàng phải chặn đặt.
3. Driver dùng ba tài khoản thử riêng. Kiểm tra quyền, offline, GPS cũ, lời mời từ chối, chờ hết hạn, nhận, lấy món, giao COD, trở về sẵn sàng và thu nhập 80% phí gốc. Đối chiếu ảnh trong chi tiết. Trước giao lấy vị trí 5s/gửi 20s, DELIVERING 2s/2s. Không chỉnh tần suất.
4. Admin xem ba tab Giám sát. Kiểm tra GPS thiếu, cũ, camera, polling, dữ liệu quyết định và kết quả mời. Lab không ghi đơn hoặc gọi provider. So sánh MESSAGE trên topic vị trí với đơn và bản tin Driver thật hoặc mô phỏng có nhãn.
5. Chạy regression và profile mạng như CI, giữ lý do skip. Ghi riêng emulator, thiết bị thật, API staging và production. Chưa có duyệt thiết bị, provider, cutover hoặc signing thì đánh dấu BLOCKED/NOT RUN cho phần tương ứng. Bảo toàn Customer Android.

## Gate V1 bổ sung

- [ ] Đủ 25 nhóm, 66 món, 4 combo, 9 logo, 9 mặt tiền và 9 cover, giữ hai logo cũ. So sánh giá với cart và chi tiết đơn. Dùng ảnh gốc khi đối chiếu SHA, không suy ra thành phần từ ảnh.
- [ ] Kiểm thử staging ba tài xế, đủ ba tab, phân biệt lời mời và người nhận. Đo GPS theo trạng thái, không tăng tần suất. Ghi số mẫu, số mất, median và p95 với đồng hồ đã đồng bộ.
- [ ] Kiểm tra quota Routing bằng MySQL cách ly, mặc định chặn khi chưa đối soát. Thử mất DB, song song, restart, qua ngày và cache. Không gọi thật để kiểm tra hạn mức. Kiểm tra công cụ bằng python -B -m unittest discover -s tools/routing.
- [ ] Chatbot phải từ chối nội dung chưa xác minh ở Backend và AI. Khi tắt, kiểm tra lỗi 503, không thêm lịch sử sai. Dùng stub riêng trong test. Không dùng kết quả stub để nghiệm thu model thật.
- [ ] Tách staging, thiết bị thật và production thành ba cột kết quả. Thiếu quyền, quota, khóa ký hoặc review thì giữ BLOCKED hạng mục tương ứng.
