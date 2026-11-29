package vn.hutech.fooddelivery.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Goi API v2 cua MoMo tu may chu minh: tao giao dich (/create), hoi trang thai (/query), hoan tien (/refund).
 * Tach rieng class nay de test thay bang mock, khong phai goi Internet.
 * Tai lieu: developers.momo.vn (One-Time Payments, Check Transaction Status, Reverse & Refund).
 */
@Component
public class MomoClient {

    private static final Logger log = LoggerFactory.getLogger(MomoClient.class);

    private final MomoProperties props;
    private final RestClient restClient;

    public MomoClient(MomoProperties props) {
        this.props = props;
        // Tai lieu MoMo: timeout khi goi cac API nay toi thieu 30 giay
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(30));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    /** Tao giao dich thanh toan bang vi MoMo cho don orderId; thanh cong thi co payUrl de chuyen khach sang. */
    public CreateResult create(String orderId, BigDecimal amount) {
        Map<String, Object> response = post("/create", createRequest(orderId, amount), orderId);
        if (response == null) {
            return new CreateResult(null, "Không kết nối được MoMo", null);
        }
        return new CreateResult(number(response.get("resultCode")), text(response.get("message")),
                text(response.get("payUrl")));
    }

    /** Hoi MoMo trang thai giao dich cua don orderId. Loi mang thi resultCode = null (chua ro). */
    public QueryResult query(String orderId) {
        Map<String, Object> response = post("/query", queryRequest(orderId), orderId);
        if (response == null) {
            return new QueryResult(null, null, Map.of());
        }
        Integer resultCode = number(response.get("resultCode"));
        Long amount = response.get("amount") instanceof Number n ? n.longValue() : null;
        return new QueryResult(resultCode, amount, response);
    }

    /** Gui yeu cau hoan TOAN BO so tien cua giao dich. Loi mang thi resultCode = null (chua ro). */
    public RefundResult refund(RefundRow refund) {
        Map<String, Object> response = post("/refund", refundRequest(refund), refund.transactionRef());
        if (response == null) {
            return new RefundResult(null, Map.of());
        }
        return new RefundResult(number(response.get("resultCode")), response);
    }

    /** Noi dung tao giao dich da ky, theo bang tham so cua tai lieu (POST /v2/gateway/api/create). */
    Map<String, Object> createRequest(String orderId, BigDecimal amount) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("partnerCode", props.partnerCode());
        body.put("requestId", UUID.randomUUID().toString()); // moi lan goi 1 ma, khong trung
        body.put("amount", amount.longValueExact());         // MoMo nhan so dong (Long), khong nhan 100 nhu VNPay
        body.put("orderId", orderId);                         // = ma don, da duy nhat
        body.put("orderInfo", "Thanh toan don hang " + orderId);
        body.put("redirectUrl", props.redirectUrl());
        body.put("ipnUrl", props.ipnUrl());
        body.put("requestType", "captureWallet");             // thanh toan bang vi MoMo
        body.put("extraData", "");
        body.put("lang", "vi");
        body.put("signature", sign(body, MomoSigner.CREATE_FIELDS));
        return body;
    }

    /** Noi dung hoi trang thai giao dich da ky (POST /v2/gateway/api/query). */
    Map<String, Object> queryRequest(String orderId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("partnerCode", props.partnerCode());
        body.put("requestId", UUID.randomUUID().toString());
        body.put("orderId", orderId);
        body.put("lang", "vi");
        body.put("signature", sign(body, MomoSigner.QUERY_FIELDS));
        return body;
    }

    /**
     * Noi dung hoan tien da ky (POST /v2/gateway/api/refund). orderId cua giao dich hoan phai khac ma don goc.
     * requestId co dinh theo yeu cau hoan tien: gui lai (sau loi mang) van la 1 yeu cau, MoMo tra lai dung ket qua cu.
     */
    Map<String, Object> refundRequest(RefundRow refund) {
        String refundId = "RF" + refund.id() + "-" + refund.transactionRef();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("partnerCode", props.partnerCode());
        body.put("orderId", refundId);
        body.put("requestId", refundId);
        body.put("amount", refund.amount().longValueExact());
        body.put("transId", Long.parseLong(refund.gatewayTransactionNo())); // ma giao dich MoMo luc thanh toan
        body.put("lang", "vi");
        body.put("description", "Hoan tien don " + refund.transactionRef());
        body.put("signature", sign(body, MomoSigner.REFUND_FIELDS));
        return body;
    }

    private String sign(Map<String, Object> body, List<String> fields) {
        return MomoSigner.hmacSha256(props.secretKey(), MomoSigner.data(props.accessKey(), body, fields));
    }

    /** POST JSON toi {apiUrl}{path}; loi mang hoac MoMo tra loi loi thi tra null (ben goi coi la chua ro). */
    private Map<String, Object> post(String path, Map<String, Object> body, String orderId) {
        try {
            return restClient.post()
                    .uri(props.apiUrl() + path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {
                    });
        } catch (RestClientException ex) {
            log.warn("Khong goi duoc MoMo {} cho don {}: {}", path, orderId, ex.getMessage());
            return null;
        }
    }

    private static Integer number(Object value) {
        return value instanceof Number n ? n.intValue() : null;
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /** Ket qua tao giao dich: resultCode 0 = tao duoc, kem payUrl; null = khong goi duoc MoMo. */
    public record CreateResult(Integer resultCode, String message, String payUrl) {
    }

    /**
     * Ket qua hoi trang thai giao dich.
     *
     * @param resultCode ma ket qua cua giao dich theo bang ma MoMo; null = khong hoi duoc
     * @param amount     so tien cua giao dich (dong)
     * @param raw        toan bo phan hoi, luu vao payments.gateway_payload de doi soat
     */
    public record QueryResult(Integer resultCode, Long amount, Map<String, Object> raw) {
    }

    /** Ket qua hoan tien: resultCode 0 = thanh cong; null = khong goi duoc MoMo. */
    public record RefundResult(Integer resultCode, Map<String, Object> raw) {
    }
}
