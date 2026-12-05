# Routing budget — Tuần 8, cập nhật 04/12/2026

An đã duyệt tăng từ **5 lên 10 lượt/đơn** sau chuyến thực tế. Web `REQUEST_BUDGET` trong `trackingRoutePlanner.ts` và Backend `MAX_PER_ORDER` trong `TrackingRouteQuota.java` cùng bằng 10. Đây là hằng số implementation hiện tại, không phải biến môi trường mới.

Giữ nguyên 50 lượt/ngày toàn Backend, 15 lượt/tài khoản/ngày, cooldown 15 giây, lệch tuyến 45m/3 fix distinct, retry, trim, ownership/terminal guards và fallback. Lượt thứ 11 bị chặn; GPS realtime độc lập tiếp tục hoạt động. Counter Backend nằm trong bộ nhớ; không restart/reload để vượt ngân sách. Quota nhà cung cấp vẫn là số liệu Console riêng: An đã xác nhận Trial 200/phút, 150/ngày. Không đồng nhất quota này với counter nội bộ.

`TRACKING_ROUTE_ENABLED=false` ở Backend và `VITE_TRACKING_ROUTE_ENABLED=false` ở Web vẫn là công tắc tắt. Backend cần khởi động lại binary mới để dùng policy 10; không tự restart Backend demo 8080. Không thay Services Key, API contract hoặc schema.

Chuyến thật 04/12 được kiểm dưới policy **5**, đã chạm giới hạn và mất tuyến/ETA ở cuối chặng. Giữ nguyên evidence/giới hạn đó. Policy **10** mới chỉ được xác minh bằng fixture/mock và build; không gọi VIETMAP thật, không yêu cầu chuyến thực tế bổ sung.
