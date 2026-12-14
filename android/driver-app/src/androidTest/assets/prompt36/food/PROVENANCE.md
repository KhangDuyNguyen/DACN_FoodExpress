# Prompt36 — Ảnh món test-only

Ngày kiểm tra nguồn:07/12/2026 (Asia/Ho_Chi_Minh). Đây là ảnh chụp công khai có quyền sử dụng trong QA fixture độc lập, **không phải ảnh Merchant hoặc món đã đặt của Food Express**. Không đưa vào main assets, Menu/database, request nghiệp vụ hoặc giao diện ngoài fixture. Không có ảnh cá nhân của An.

| Asset | Nguồn, tác giả và giấy phép | Kích thước / SHA-256 |
|---|---|---|
| photo-square.jpg | [Palitaw Filipino Delicacy](https://commons.wikimedia.org/wiki/File:Palitaw_Filipino_Delicacy.jpg), Jeewel,24/03/2021; [CC BY-SA4.0](https://creativecommons.org/licenses/by-sa/4.0/). Bản gốc không sửa, chỉ đổi tên file test. Ảnh này và mọi bản phái sinh của ảnh được cung cấp theo CC BY-SA4.0; giấy phép ảnh không đổi giấy phép code |800×800; bb28d61fa056fd27f3817cfa7d797414c17bb7b507651e025875356cdf13fa92|
| photo-landscape.jpg | [Pasta dish with rice on white ceramic plate](https://commons.wikimedia.org/wiki/File:Pasta_dish_with_rice_on_white_ceramic_plate.jpg), Tookapic,20/05/2015; [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). Commons ghi nhận kiểm license08/02/2025. Bản gốc không sửa, đổi tên file test |4233×2822; a73fc43faec04272e0e1b52e3a8318c8a089d7dcdfa2c5be140b4176bc5b44b3|
| photo-portrait.jpg | [Prato de Polenta com molho de tomate foto vertical](https://commons.wikimedia.org/wiki/File:Prato_de_Polenta_com_molho_de_tomate_foto_vertical.jpg), Alex Rio Brazil,06/01/2024; [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/). Thumbnail500px do Commons cung cấp, không chỉnh sửa local |500×750;1960e4d64873a9cbbcb42c0bbeb216786a9154ff259e8a9808a59ce672f3721d|

URL bytes đã tải:

- https://upload.wikimedia.org/wikipedia/commons/e/eb/Palitaw_Filipino_Delicacy.jpg
- https://upload.wikimedia.org/wikipedia/commons/0/04/Pasta_dish_with_rice_on_white_ceramic_plate.jpg
- https://upload.wikimedia.org/wikipedia/commons/thumb/e/e5/Prato_de_Polenta_com_molho_de_tomate_foto_vertical.jpg/500px-Prato_de_Polenta_com_molho_de_tomate_foto_vertical.jpg

Hai file vuông/ngang giữ nguyên bytes JPEG nguồn; file dọc lấy thumbnail sẵn sau khi original bị429/timeout, vẫn là nguồn công khai có giấy phép. Không dùng ảnh AI hoặc giả nguồn Merchant. Lúc runtime test Coil dùng ContentScale.Crop trong thumbnail; không crop/resize/re-encode asset local. Giữ attribution/provenance này khi chia sẻ test APK hoặc screenshot có ảnh; không gợi ý tác giả bảo trợ dự án. Screenshot QA chứa ảnh vuông phải mang credit/license tương ứng trong manifest/report đi kèm.

Runner chỉ phục vụ ảnh qua127.0.0.1 với route allowlist GET, mode normal/missing/invalid/corrupt/slow. Query fixture chỉ là case/line tổng hợp, không token. Metadata ghi path/status và boolean Authorization, không lưu giá trị header. Test khung ảnh/chuyển tải/ảnh lỗi không được đổi thành bằng chứng Menu production hoặc visual PASS trước khi xem screenshot.
