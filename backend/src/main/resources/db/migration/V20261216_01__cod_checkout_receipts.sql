-- A receipt and its COD order commit together. No address, phone or voucher in the receipt.
CREATE TABLE cod_checkout_receipts (
    customer_id BIGINT UNSIGNED NOT NULL,
    checkout_key CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    request_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    order_id BIGINT UNSIGNED NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (customer_id, checkout_key),
    UNIQUE KEY uq_cod_receipt_order (order_id)
) ENGINE=InnoDB;
