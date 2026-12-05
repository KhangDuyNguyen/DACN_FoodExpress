# Driver Profile V2.1 và quản lý tài khoản · nghiệp vụ Prompt 31

Ngày 01/12/2026. Phạm vi do An duyệt trực tiếp trong Prompt 31; thay các đề xuất còn chờ duyệt của Prompt 30 khi có khác biệt. Chờ An/ChatWeb nghiệm thu implementation, chưa đánh dấu Prompt 31 DONE.

## Giao diện và quyền chỉnh sửa

Mẫu chính: `references/week8/01_Profile_V2.1_APPROVED.png`. Các ảnh 02–05 chỉ tham chiếu luồng phụ; giá trị mockup không phải dữ liệu thật. Profile có header đỏ, camera trên avatar, tên/vai trò, trạng thái duyệt tách khỏi Online, hiệu suất thật, thông tin tài khoản, phương tiện, đổi mật khẩu và đăng xuất. Không có mục chức năng giả, mục đổi avatar trùng lặp hoặc thu nhập trên Profile.

**Phương án B về UI:** thông tin cá nhân và phương tiện là hai form riêng. Họ tên/email được sửa, số điện thoại chỉ đọc. Avatar mở Bottom Sheet với camera, Photo Picker, xóa và hủy; preview crop vuông trước upload, xóa có xác nhận.

**Phương án A về điều kiện ghi:** chỉ khi Offline đã xác minh, không có active order, offer chờ hoặc accept chưa rõ kết quả; session/current order phải đã xác minh. Mất mạng hoặc state chưa rõ: chỉ xem, có lý do tiếng Việt. UI dùng các state hiện có; Backend kiểm tra lại trong transaction và khóa chung với các writer liên quan. Không mở khóa vì một snapshot cũ còn hợp lệ.

## Các thay đổi tài khoản

- Personal: fullname/email theo contract Khang, email không bắt buộc, kiểm tra trùng; tải lại dữ liệu và đồng bộ user hiển thị sau lưu. Lỗi thông thường giữ dữ liệu nhập.
- Password: current/new gửi API, confirm chỉ trên UI. 8–72 ký tự và tối đa 72 byte UTF-8, không luật chữ hoa/ký tự đặc biệt mới. Thành công 204 → thông báo → cleanup phiên → đăng nhập lại; không tiếp tục dùng token cục bộ cũ. Không tuyên bố thu hồi JWT thiết bị khác. Chưa rõ kết quả khi mất mạng: không tự gửi lại.
- Avatar: JPEG/PNG/WebP ≤5 MiB, nội dung thật được kiểm tra, giải mã có giới hạn, ảnh lưu JPEG vuông ≤512px; root bền vững ngoài repo/build/temp, URL tương đối, không dịch vụ cloud mới. Không mất ảnh cũ khi ghi thất bại; xóa về mặc định.

## Thay phương tiện và xét duyệt lại

MOTORBIKE/CAR, bắt buộc biển số cho cả hai. Không khôi phục BICYCLE, không sửa dữ liệu lịch sử để ép kiểu mới.

PENDING giữ quyền sửa đã có và vẫn PENDING. APPROVED thay đổi thật → xác nhận → PENDING/Offline. REJECTED được sửa và gửi lại → PENDING/Offline. SUSPENDED/trạng thái quản trị khác không được dùng chức năng này để mở khóa. Dữ liệu không đổi không tự chuyển APPROVED về PENDING.

Admin thấy thông tin phương tiện mới trong danh sách hiện có, dùng Approve/Reject hiện có; không có ticket mới, lý do giả hoặc hủy yêu cầu. Sau duyệt lại vẫn Offline. Không reset lịch sử đơn, rating, offer, thu nhập hoặc hiệu suất. Driver/Online/Assignment cùng được bảo vệ bằng khóa Driver; Admin update có điều kiện để phát hiện thay đổi xe/trạng thái trong lúc xử lý.

## Nguồn dữ liệu hiệu suất

Toàn bộ lịch sử; DELIVERED đúng tài xế; rating hợp lệ 1..5 của chính đơn đã giao; acceptance chỉ ACCEPTED/(ACCEPTED+REJECTED) có responded_at. EXPIRED/CANCELLED không là từ chối. Thiếu mẫu hiển thị dấu gạch ngang/chưa có dữ liệu, không phạt rating mặc định 0. Giá trị thực bằng 0 vẫn hiển thị 0. Repository aggregate nhận tập driverId để dùng tiếp ở Prompt 32; chưa triển khai scoring.

## Onboarding và giới hạn

Giữ nội dung Compose, bố cục và điều hướng. Chỉ sửa asset Income có lỗi nhầm số đơn với tiền: ảnh mới ghi **Thu nhập minh họa 520.000đ**, **12 đơn hoàn thành**, **43.333đ thu nhập/đơn**. Đã xem trực tiếp Orders, Navigation, Income, Permissions; giữ ba asset không có lỗi nghiệp vụ đã xác nhận. Các con số trong tranh là minh họa, không đọc thay thống kê thật.

Không làm Prompt 32, Customer Auth, gom đơn, tunnel/4G, redesign toàn app hoặc thêm schema. Demo 04/12/2026 là demo tiến độ. API/cấu hình/giới hạn lưu trữ: [driver-profile-week8.md](../api/driver-profile-week8.md). Kết quả nghiệm thu và evidence: `android/build/week8-prompt31/` tại Git root.
