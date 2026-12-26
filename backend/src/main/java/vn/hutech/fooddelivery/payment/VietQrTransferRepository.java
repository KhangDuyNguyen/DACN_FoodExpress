package vn.hutech.fooddelivery.payment;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.hutech.fooddelivery.payment.dto.SePayTransfer;
import vn.hutech.fooddelivery.payment.dto.VietQrTransferResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** SQL thuan cho bang vietqr_transfers: moi dong la 1 lan tien vao tai khoan nhan tien don hang. */
@Repository
public class VietQrTransferRepository {

    /**
     * Cac khoan phai tra lai: tien khong khop don (REVIEW), hoac khop don nhung don da tra tien roi bi huy
     * (giao dich co yeu cau hoan tien dang cho).
     */
    private static final String TO_RETURN = """
            FROM vietqr_transfers t
            LEFT JOIN payments p ON p.id = t.payment_id
            LEFT JOIN orders o ON o.id = p.order_id
            LEFT JOIN users u ON u.id = o.customer_id
            LEFT JOIN refunds r ON r.payment_id = p.id AND r.status = 'PENDING' AND t.status = 'MATCHED'
            WHERE t.status = 'REVIEW' OR r.id IS NOT NULL
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public VietQrTransferRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Ghi 1 lan tien vao.
     *
     * @param paymentId giao dich cua don tim duoc theo noi dung chuyen khoan (null neu khong thay)
     * @param problem   vi sao khong xac nhan duoc don; null = khop don
     * @throws org.springframework.dao.DuplicateKeyException SePay gui lai giao dich da ghi
     */
    public void insert(SePayTransfer transfer, Long paymentId, String problem) {
        String sql = """
                INSERT INTO vietqr_transfers (sepay_id, payment_id, amount, content, reference_code, transferred_at,
                                              status, reason)
                VALUES (:sepayId, :paymentId, :amount, :content, :referenceCode, :transferredAt, :status, :reason)
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("sepayId", transfer.id())
                .addValue("paymentId", paymentId)
                .addValue("amount", transfer.transferAmount())
                .addValue("content", transfer.content())
                .addValue("referenceCode", transfer.referenceCode())
                .addValue("transferredAt", transfer.transactionDate())
                .addValue("status", problem == null ? "MATCHED" : "REVIEW")
                .addValue("reason", problem);
        jdbc.update(sql, params);
    }

    /** Tong tien da chuyen cho giao dich nay nhung khong khop va chua tra lai; khong co thi null. */
    public BigDecimal sumHeld(long paymentId) {
        return jdbc.queryForObject("""
                SELECT SUM(amount) FROM vietqr_transfers WHERE payment_id = :paymentId AND status = 'REVIEW'
                """, Map.of("paymentId", paymentId), BigDecimal.class);
    }

    /** Cac khoan phai tra lai, cu nhat truoc. */
    public List<VietQrTransferResponse> findToReturn(int limit, long offset) {
        String sql = """
                SELECT t.id, t.amount, t.content, t.reference_code, t.transferred_at, t.reason,
                       r.reason AS cancel_reason, o.id AS order_id, o.code, u.full_name, u.phone
                """ + TO_RETURN + "ORDER BY t.id LIMIT :limit OFFSET :offset";
        return jdbc.query(sql, Map.of("limit", limit, "offset", offset), (rs, i) -> new VietQrTransferResponse(
                rs.getLong("id"),
                rs.getBigDecimal("amount"),
                rs.getString("content"),
                rs.getString("reference_code"),
                rs.getObject("transferred_at", LocalDateTime.class),
                rs.getString("reason") != null ? rs.getString("reason")
                        : "Đơn đã trả tiền rồi bị hủy: " + rs.getString("cancel_reason"),
                rs.getObject("order_id", Long.class),
                rs.getString("code"),
                rs.getString("full_name"),
                rs.getString("phone")
        ));
    }

    public long countToReturn() {
        return jdbc.queryForObject("SELECT COUNT(*) " + TO_RETURN, Map.of(), Long.class);
    }

    public record LockedTransfer(Long paymentId, String status) {
    }

    /** Khoa 1 khoan den het transaction, de 2 admin bam cung luc thi chi 1 nguoi ghi duoc. */
    public Optional<LockedTransfer> lockForUpdate(long id) {
        return jdbc.query("SELECT payment_id, status FROM vietqr_transfers WHERE id = :id FOR UPDATE",
                Map.of("id", id), (rs, i) -> new LockedTransfer(rs.getObject("payment_id", Long.class),
                        rs.getString("status"))).stream().findFirst();
    }

    public void markReturned(long id, long adminId) {
        jdbc.update("""
                UPDATE vietqr_transfers SET status = 'RETURNED', returned_by = :adminId, returned_at = NOW()
                WHERE id = :id
                """, Map.of("adminId", adminId, "id", id));
    }
}
