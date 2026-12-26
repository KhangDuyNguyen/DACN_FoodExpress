-- =====================================================================
-- V20261227_01__thanh_toan_vietqr.sql  (Khang, tuan 11)
-- Cach thanh toan thu 4: khach chuyen khoan bang ma VietQR, SePay bao tien vao qua webhook (docs/vietqr-sepay.md).
--  - orders.payment_method, payments.method: them VIETQR vao cuoi danh sach.
--  - vietqr_transfers: moi dong la 1 lan tien vao tai khoan nhan tien don hang.
--      MATCHED  = khop don, don da duoc xac nhan
--      REVIEW   = khong khop don nao dang cho (ly do o cot reason), admin phai tra lai
--      RETURNED = admin da chuyen tra (returned_by, returned_at)
--    sepay_id UNIQUE: SePay gui lai cung giao dich thi khong xu ly lan 2.
-- =====================================================================

ALTER TABLE orders
  MODIFY payment_method ENUM('COD','VNPAY','MOMO','VIETQR') NOT NULL DEFAULT 'COD';

ALTER TABLE payments
  MODIFY method ENUM('COD','VNPAY','MOMO','VIETQR') NOT NULL;

CREATE TABLE vietqr_transfers (
  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  sepay_id       BIGINT UNSIGNED NOT NULL,
  payment_id     BIGINT UNSIGNED NULL,
  amount         DECIMAL(12,0) NOT NULL,
  content        TEXT NULL,
  reference_code VARCHAR(255) NULL,
  transferred_at DATETIME NULL,
  status         ENUM('MATCHED','REVIEW','RETURNED') NOT NULL,
  reason         VARCHAR(255) NULL,
  returned_by    BIGINT UNSIGNED NULL,
  returned_at    DATETIME NULL,
  created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_vietqr_transfers_sepay (sepay_id),
  KEY idx_vietqr_transfers_status (status),
  CONSTRAINT fk_vietqr_transfers_payment FOREIGN KEY (payment_id) REFERENCES payments (id),
  CONSTRAINT fk_vietqr_transfers_admin FOREIGN KEY (returned_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
