-- =====================================================================
-- V20261202_02__seed_ho_so_tai_xe_demo.sql  (tuan 8)
-- Ho so tai xe cho tai khoan demo 0933000001 (DU LIEU GIA, mat khau Demo@12345).
-- File seed tuan 3 chi tao dong users role DRIVER, khong tao dong drivers, nen dang nhap app tai xe
-- bang tai khoan nay thi bat Online, gui vi tri, nhan don deu bi 404 "Khong tim thay ho so tai xe".
-- Tao san ho so DA DUYET (APPROVED) de demo ngay luong giao hang, khong can admin duyet truoc.
-- Chua Online, chua co toa do: tai xe tu bat Online va gui vi tri tu app.
-- Bo qua neu tai khoan khong ton tai hoac da co ho so (vd da dang ky lai tren may minh).
-- =====================================================================

INSERT INTO drivers (user_id, vehicle_type, license_plate, status, is_online)
SELECT u.id, 'MOTORBIKE', '59X1-999.99', 'APPROVED', 0
FROM users u
WHERE u.phone = '0933000001'
  AND u.role = 'DRIVER'
  AND NOT EXISTS (SELECT 1 FROM drivers d WHERE d.user_id = u.id);
