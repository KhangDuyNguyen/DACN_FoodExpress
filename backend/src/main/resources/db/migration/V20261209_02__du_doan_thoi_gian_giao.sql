-- Du doan thoi gian giao (tuan 8). Bang delivery_time_predictions co tu V1 nhung chua dung.
-- Luu them khoang dao dong va cach du doan de trang theo doi don hien lai dung nhu luc dat.
ALTER TABLE delivery_time_predictions
  ADD COLUMN low_minutes  SMALLINT UNSIGNED NULL AFTER predicted_minutes,
  ADD COLUMN high_minutes SMALLINT UNSIGNED NULL AFTER low_minutes,
  ADD COLUMN method       VARCHAR(20)  NULL AFTER model_version,
  ADD COLUMN method_label VARCHAR(255) NULL AFTER method;
