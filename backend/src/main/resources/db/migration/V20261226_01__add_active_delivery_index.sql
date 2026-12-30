-- Index for optimizing active delivery order query
-- Used by tracking banner endpoint to quickly find DELIVERING orders
-- MySQL has no partial index (CREATE INDEX ... WHERE), so this index covers orders in every status
CREATE INDEX idx_orders_customer_delivering
ON orders(customer_id, status, created_at DESC);

-- Query pattern: WHERE customer_id = ? AND status = 'DELIVERING' ORDER BY created_at DESC LIMIT 1
