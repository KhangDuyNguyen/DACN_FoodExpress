-- =====================================================================
-- V20261202_01__enhance_demand_forecasts.sql (Diep, tuan 8)
-- Bo sung metadata phuong phap du bao Holt-Winters, nguon du lieu
-- va thoi diem cap nhat cho bang demand_forecasts da co san.
-- =====================================================================

ALTER TABLE demand_forecasts
  ADD COLUMN forecast_method VARCHAR(64) NOT NULL DEFAULT 'HOLT_WINTERS' AFTER model_version,
  ADD COLUMN data_source VARCHAR(32) NOT NULL DEFAULT 'MIXED' AFTER forecast_method,
  ADD COLUMN history_days INT UNSIGNED NOT NULL DEFAULT 0 AFTER data_source,
  ADD COLUMN reason VARCHAR(255) NULL AFTER history_days,
  ADD COLUMN updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP AFTER created_at;
