-- Index for optimizing active delivery order query
-- Used by tracking banner endpoint to quickly find DELIVERING orders
CREATE INDEX idx_orders_customer_delivering 
ON orders(customer_id, status, created_at DESC) 
WHERE status = 'DELIVERING';

-- This partial index only includes DELIVERING orders, keeping it small and fast
-- Query pattern: WHERE customer_id = ? AND status = 'DELIVERING' ORDER BY created_at DESC LIMIT 1
