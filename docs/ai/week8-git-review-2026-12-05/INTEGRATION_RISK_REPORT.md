# Integration risk report

05/12/2026 13:18. So sánh đúng origin/main `d2cb6928678f503f2ef9fb7a25896be27e09001a` sau fetch. Đây là phân tích source; chưa thực hiện merge/rebase hoặc thử compile bản tích hợp.

## Quan hệ lịch sử

HEAD/merge-base `39c47bd5aed531dc6cbad3d5466994d90e82aa09`. HEAD là ancestor của main;0 ahead/33 behind. PR #31 đã merge qua commit `0569602`; PR #32 Khang qua `a35cf94`; PR #33 Điệp qua `d2cb692`. Vì toàn bộ Tuần 8 của An còn working tree, Git ahead0 không có nghĩa là không có code Tuần 8.

## 8 đường dẫn giao nhau

| File | Loại | Nhận định |
|---|---|---|
| `backend/src/main/java/vn/hutech/fooddelivery/common/GlobalExceptionHandler.java` | M/M | Khác main; cần hòa giải |
| `backend/src/main/java/vn/hutech/fooddelivery/user/UserController.java` | M/M | Giống main (chuẩn LF) |
| `backend/src/main/java/vn/hutech/fooddelivery/user/UserRepository.java` | M/M | Khác main; cần hòa giải |
| `backend/src/main/java/vn/hutech/fooddelivery/user/UserService.java` | M/M | Khác main; cần hòa giải |
| `backend/src/main/resources/application.yml` | M/M | Khác main; cần hòa giải |
| `web/src/pages/customer/OrderTracking.tsx` | M/M | Khác main; cần hòa giải |
| `backend/src/main/java/vn/hutech/fooddelivery/user/dto/ChangePasswordRequest.java` | U/add-add | Khác main; cần hòa giải |
| `backend/src/main/java/vn/hutech/fooddelivery/user/dto/UpdateProfileRequest.java` | U/add-add | Giống main (chuẩn LF) |

### Những phần phải bảo toàn khi tích hợp
- UserController.java và UpdateProfileRequest.java giống main theo LF: phần tái sử dụng đã lên main, không tạo API mới/không nhân đôi endpoint. DTO UpdateProfileRequest là local untracked nhưng upstream đã add; Git add/add identical có thể giải tự động, vẫn phải review.
- UserService.java: upstream có API họ tên/email/password của Khang; local thêm DriverProfileEditGuard và READ_COMMITTED. Giữ kiểm tra Driver-only, bcrypt/same-password/email behavior; không đưa điều kiện Driver sang Customer/Merchant. Hòa giải constructor dependency và mock/test context liên quan. Chưa có bằng chứng build trên main mới.
- UserRepository.java: main có thêm các hàm Admin list/filter/count/status ngoài profile/password. Không chọn nguyên file local kiểu “ours”, nếu không sẽ mất các hàm Admin upstream và có nguy cơ lỗi compile/chức năng.
- ChangePasswordRequest.java: add/add khác nhau; local bổ sung ràng buộc72 byte UTF-8/Jackson/Swagger bên cạnh8–72 ký tự. Giữ bảo vệBCrypt đã nghiệm thu, phối hợp Khang về contract dùng chung; không sửa validation trong preflight.
- GlobalExceptionHandler.java: upstream thêm handler429/503 của Điệp, local thêm thông báo413 avatar. Các hunk khác vùng nên có thể tự merge, vẫn phải giữ cả hai; không khẳng định conflict chắc chắn chỉ vì cùng file.
- application.yml: upstream có cấu hình MoMo/cleanup mới; local multipart5MB, storage-root và Route enabled. Giữ hai phía, không copy nguyên YAML local đè main. Các giá trị thực qua env, không đưa Services Key vào file. Avatar cần thư mục bền vững do người chạy cấu hình, không dùng thư mục build/Git.
- OrderTracking.tsx: upstream thêm optionText/paymentStatus/MoMo, pollingREFUNDING30 giây và terminal logic; local chỉ refetchIntervalInBackground:true. Dự kiến patch nhỏ ghép được nhưng phải test REFUNDING/CANCELLED/access-error/session/DELIVERING sau tích hợp. Không thay block query mới bằng query cũ. Chưa có bug regression được tái hiện ở working tree được nghiệm thu.

## API/DTO và module không giao nhau vẫn cần smoke
- Main OrderDetailResponse thêm paymentStatus, OrderItemResponse/options và CreateOrderRequest hỗ trợMoMo. Local Android Driver/current-order DTO riêng chưa bị đổi trong task này, nhưng cần compile/parse/checkout COD smoke với backend đã tích hợp. Không giả mạo Customer session để ép E2E.
- Main SecurityConfig/JwtAuthFilter/AdminUsers/OrderManagement/Payment thay đổi: guard/profile/logouts và account disabled cần hồi quy trực tiếp. Main pom.xml không phải đường dẫn giao nhau; WebP dependency phải được Maven resolve trong bản tích hợp.
- Branch Dưỡng `origin/feature/duong-tuan08-demo-preparation` có commit2265e72 mới nhất, review-analysis/review writer và WebCustomer mới chưa nằm hết trong main. Không tích hợp branch này. Phối hợp Dưỡng về reviews.driver_rating/data contract mà DriverPerformanceRepository đọc; Customer auth/items-data và FCM vẫn limitation, không thuộc patch Tuần 8 của An.

## Flyway
- HEAD có11 migration, working có11 và giống nội dung HEAD sau chuẩn hóa LF (11 file khác byte do CRLF/LF; không chỉnh line endings). Main có12. Không migration Tuần 8 của An thêm/sửa, không version/name collision sau chuẩn hóa dấu chấm/underscore.
- Main thêm `backend/src/main/resources/db/migration/V20261202_01__enhance_demand_forecasts.sql`: ALTER demand_forecasts, thêm metadata/Holt-Winters bằng ADD COLUMN có default. Đây là migration của Điệp, sẽ ảnh hưởng DB thành viên khi chạy main mới; chưa apply/không kiểm tra DB thực tế.
- Source Flyway out-of-order:true đã có trong HEAD/main, không phải thay đổi Tuần 8. Không bật thêm, sửa migration đã áp dụng, reset DB hoặc sửa checksum để ép runtime. Trước tích hợp database, cần kiểm tra lịch sử/checksum môi trường đích riêng theo phê duyệt.

## Những quyết định còn chờ An
1. Duyệt6 commit và107 file candidate; duyệt partial-hunk application.yml. Không mặc định cho phép stage sau báo cáo này.
2. Duyệt việc giữ16 file HOLD local (journal/kế hoạch nguyên bản,3QA harness,5legacy,6reference). Nếu muốn đưa tài liệu lịch sử lên Git, tạo bản chia sẻ đã làm sạch ở bước riêng, giữ bản gốc.
3. Sau commit an toàn, chọn phương thức cập nhật main trong checkout/worktree tích hợp riêng, phối hợp Khang/Điệp/Dưỡng. Không tự merge/rebase ở phiên này.
4. Duyệt phạm vi test bản tích hợp sau khi giải các điểm giao nhau; kết quả316/49/97 trước đó không đủ để tuyên bố main mới PASS.
