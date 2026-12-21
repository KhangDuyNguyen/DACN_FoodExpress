# Bàn giao 67 ảnh Goal 3

Dùng tên file bên dưới, khớp từng ký tự với [assets.json](assets.json). Mỗi hàng quản lý một ảnh riêng. [Các bước nhận, kiểm tra và tích hợp](README.md#nhận-và-kiểm-tra-ảnh). Thư mục đích sau khi được phép xem thử là `web/public/catalog/goal3/`.

| Loại | Số lượng | MIME | Kích thước | Dung lượng | Kiểm tra trực quan |
|---|---:|---|---|---|---|
| item | 42 | image/webp | 1200×900 | < 200.000 byte | Đúng món cả món phụ và đồ uống. Đặt chủ thể đủ xa mép để cắt khung 16:10 |
| logo | 9 | image/png | 512×512 hoặc 1024×1024 | Chưa quy định | Nền trong suốt, rõ tên quán khi thu nhỏ |
| cover | 7 | image/webp | 1600×600 | < 400.000 byte | Giữ vùng chính trong khung desktop và mobile, không chèn ưu đãi |
| front | 9 | image/webp | 1200×800 | < 250.000 byte | Đúng tên biển hiệu, minh họa rõ ràng, không giả mạo địa chỉ thật |

## Hai logo thay thế đã được An cho phép tích hợp

Bản thay thế dùng đường dẫn mới và nền trong suốt. Giữ nguyên hai file cũ có chữ Demo cùng URL có hash để hoàn nguyên. Không đổi hai ảnh cover hiện có.

- Bếp Việt dùng [bản mới](../../web/public/catalog/goal3/bepviet-logo.png), giữ [bản cũ](../../web/public/catalog/da06496d92821828/restaurant-16-demo-bep-viet-logo.png).
- Mì & Cơm dùng [bản mới](../../web/public/catalog/goal3/micom-logo.png), giữ [bản cũ](../../web/public/catalog/b8f5dee9c8e01f9a/restaurant-17-demo-mi-com-logo.png).

## Kiểm tra từng đợt

- [ ] An đối chiếu quán, món, chữ, phong cách, độ nét, crop, không watermark hoặc nhãn khuyến mãi.
- [ ] Lưu bằng chứng nguồn và quyền sử dụng riêng, tham chiếu an toàn trong manifest.
- [ ] Kiểm tra tên file, giải mã, MIME, kích thước, byte, SHA-256, EXIF, ảnh lặp và độ trong suốt logo bằng công cụ ngoại tuyến.
- [ ] Khang và Dưỡng rà lại mapping, URL, HTTP 200, MIME và nội dung file. Đối chiếu Web desktop/mobile, Merchant đúng chi nhánh, Driver trên đơn có món tương ứng. Ảnh nào không có chỗ hiển thị cần ghi rõ giới hạn.
- [ ] An và người phụ trách duyệt từng dòng và xác nhận mapping cùng cách hoàn nguyên. Trạng thái thực tế do [manifest](assets.json) quản lý.

## Danh sách tên file

### Bếp Việt

| Loại | Chủ thể | Filename |
|---|---|---|
| front | Bếp Việt | `bepviet-front.webp` |
| logo | Bếp Việt | `bepviet-logo.png` |

### Mì & Cơm

| Loại | Chủ thể | Filename |
|---|---|---|
| front | Mì & Cơm | `micom-front.webp` |
| logo | Mì & Cơm | `micom-logo.png` |

### Bếp Nướng

| Loại | Chủ thể | Filename |
|---|---|---|
| item | Ba chỉ heo nướng | `bepnuong-ba-chi-heo-nuong.webp` |
| item | Bò nướng sa tế | `bepnuong-bo-nuong-sa-te.webp` |
| item | Gà nướng mật ong | `bepnuong-ga-nuong-mat-ong.webp` |
| item | Sườn nướng | `bepnuong-suon-nuong.webp` |
| item | Nấm nướng | `bepnuong-nam-nuong.webp` |
| item | Bắp nướng | `bepnuong-bap-nuong.webp` |
| logo | Bếp Nướng | `bepnuong-logo.png` |
| cover | Bếp Nướng | `bepnuong-cover.webp` |
| front | Bếp Nướng | `bepnuong-front.webp` |

### Nhà Lẩu

| Loại | Chủ thể | Filename |
|---|---|---|
| item | Lẩu Thái phần một người | `nhalau-lau-thai.webp` |
| item | Lẩu bò phần một người | `nhalau-lau-bo.webp` |
| item | Lẩu gà phần một người | `nhalau-lau-ga.webp` |
| item | Lẩu nấm phần một người | `nhalau-lau-nam.webp` |
| item | Mì thêm | `nhalau-mi-them.webp` |
| item | Rau thêm | `nhalau-rau-them.webp` |
| logo | Nhà Lẩu | `nhalau-logo.png` |
| cover | Nhà Lẩu | `nhalau-cover.webp` |
| front | Nhà Lẩu | `nhalau-front.webp` |

### Burger House

| Loại | Chủ thể | Filename |
|---|---|---|
| item | Burger bò | `burger-burger-bo.webp` |
| item | Burger gà | `burger-burger-ga.webp` |
| item | Gà rán | `burger-ga-ran.webp` |
| item | Khoai tây chiên | `burger-khoai-tay-chien.webp` |
| item | Hot dog | `burger-hot-dog.webp` |
| item | Nước ngọt | `burger-nuoc-ngot.webp` |
| logo | Burger House | `burger-logo.png` |
| cover | Burger House | `burger-cover.webp` |
| front | Burger House | `burger-front.webp` |

### Bếp Hàn

| Loại | Chủ thể | Filename |
|---|---|---|
| item | Cơm trộn Hàn Quốc | `bephan-com-tron.webp` |
| item | Bánh gạo cay | `bephan-banh-gao-cay.webp` |
| item | Kimbap | `bephan-kimbap.webp` |
| item | Gà sốt cay Hàn Quốc | `bephan-ga-sot-cay.webp` |
| item | Mì tương đen | `bephan-mi-tuong-den.webp` |
| item | Kim chi | `bephan-kim-chi.webp` |
| logo | Bếp Hàn | `bephan-logo.png` |
| cover | Bếp Hàn | `bephan-cover.webp` |
| front | Bếp Hàn | `bephan-front.webp` |

### Sushi House

| Loại | Chủ thể | Filename |
|---|---|---|
| item | Sushi cá hồi | `sushi-sushi-ca-hoi.webp` |
| item | Sushi trứng | `sushi-sushi-trung.webp` |
| item | Maki dưa leo | `sushi-maki-dua-leo.webp` |
| item | Cơm cà ri Nhật | `sushi-com-ca-ri.webp` |
| item | Mì udon | `sushi-mi-udon.webp` |
| item | Súp miso | `sushi-sup-miso.webp` |
| logo | Sushi House | `sushi-logo.png` |
| cover | Sushi House | `sushi-cover.webp` |
| front | Sushi House | `sushi-front.webp` |

### Tiệm Ngọt

| Loại | Chủ thể | Filename |
|---|---|---|
| item | Bánh flan | `tiemngot-banh-flan.webp` |
| item | Bánh tiramisu | `tiemngot-tiramisu.webp` |
| item | Bánh cheesecake | `tiemngot-cheesecake.webp` |
| item | Kem vani | `tiemngot-kem-vani.webp` |
| item | Chè khúc bạch | `tiemngot-che-khuc-bach.webp` |
| item | Sữa chua trái cây | `tiemngot-sua-chua-trai-cay.webp` |
| logo | Tiệm Ngọt | `tiemngot-logo.png` |
| cover | Tiệm Ngọt | `tiemngot-cover.webp` |
| front | Tiệm Ngọt | `tiemngot-front.webp` |

### Trà & Cà Phê

| Loại | Chủ thể | Filename |
|---|---|---|
| item | Cà phê sữa đá | `tracaphe-ca-phe-sua-da.webp` |
| item | Bạc xỉu | `tracaphe-bac-xiu.webp` |
| item | Trà đào | `tracaphe-tra-dao.webp` |
| item | Trà tắc | `tracaphe-tra-tac.webp` |
| item | Trà sữa trân châu | `tracaphe-tra-sua-tran-chau.webp` |
| item | Matcha latte | `tracaphe-matcha-latte.webp` |
| logo | Trà & Cà Phê | `tracaphe-logo.png` |
| cover | Trà & Cà Phê | `tracaphe-cover.webp` |
| front | Trà & Cà Phê | `tracaphe-front.webp` |
