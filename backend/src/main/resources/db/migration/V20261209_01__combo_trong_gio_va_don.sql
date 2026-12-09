-- =====================================================================
-- V20261209_01__combo_trong_gio_va_don.sql  (tuan 8)
-- Combo (bang combos, combo_items co san tu V1) dat duoc nhu mon thuong:
--  - cart_items: 1 dong la 1 mon (menu_item_id) HOAC 1 combo (combo_id). Code dam bao co dung 1 trong 2
--    (MySQL khong cho CHECK tren cot co khoa ngoai ON DELETE CASCADE).
--  - order_items: them combo_id de biet dong nao la combo; ten, gia van luu lai luc dat (item_name, unit_price).
-- Xoa combo: dong trong gio bi xoa theo, don cu giu ten combo (combo_id ve NULL).
-- =====================================================================

ALTER TABLE cart_items
  MODIFY menu_item_id BIGINT UNSIGNED NULL,
  ADD COLUMN combo_id BIGINT UNSIGNED NULL AFTER menu_item_id,
  ADD KEY idx_cart_items_combo (combo_id),
  ADD CONSTRAINT fk_cart_items_combo FOREIGN KEY (combo_id) REFERENCES combos (id) ON DELETE CASCADE;

ALTER TABLE order_items
  ADD COLUMN combo_id BIGINT UNSIGNED NULL AFTER menu_item_id,
  ADD KEY idx_order_items_combo (combo_id),
  ADD CONSTRAINT fk_order_items_combo FOREIGN KEY (combo_id) REFERENCES combos (id) ON DELETE SET NULL;
