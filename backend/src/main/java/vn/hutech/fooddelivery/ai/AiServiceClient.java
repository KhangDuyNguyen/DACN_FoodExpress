package vn.hutech.fooddelivery.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiChatEngineRequest;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiChatEngineResponse;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiForecastEngineRequest;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiForecastEngineResponse;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiRecommendRequest;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiRecommendResponse;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.SnapshotPayload;
import vn.hutech.fooddelivery.common.ServiceUnavailableException;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Client giao tiếp giữa Spring Boot backend và AI service (Python FastAPI).
 * Luôn có timeout và bắt lỗi an toàn để không làm gián đoạn ứng dụng khi AI service tắt.
 * Người phụ trách: Sầm Xuân Điệp.
 */
@Service
public class AiServiceClient {
    private static final Logger log = LoggerFactory.getLogger(AiServiceClient.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final RestClient restClient;
    private final RestClient longTimeoutRestClient;
    private final String aiServiceUrl;

    public AiServiceClient(@Value("${app.ai-service-url:http://localhost:8000}") String aiServiceUrl) {
        this.aiServiceUrl = aiServiceUrl;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder()
                .baseUrl(aiServiceUrl)
                .requestFactory(requestFactory)
                .build();

        SimpleClientHttpRequestFactory longRequestFactory = new SimpleClientHttpRequestFactory();
        longRequestFactory.setConnectTimeout(Duration.ofSeconds(3));
        longRequestFactory.setReadTimeout(Duration.ofSeconds(16));
        this.longTimeoutRestClient = RestClient.builder()
                .baseUrl(aiServiceUrl)
                .requestFactory(longRequestFactory)
                .build();
    }

    /**
     * Gọi endpoint GET /health của AI service để kiểm tra tình trạng kết nối.
     *
     * @return Map chứa trạng thái UP/DOWN, url và phản hồi từ AI service.
     */
    public Map<String, Object> checkHealth() {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restClient.get()
                    .uri("/health")
                    .retrieve()
                    .body(Map.class);
            return Map.of(
                    "status", "UP",
                    "aiServiceUrl", aiServiceUrl,
                    "response", response != null ? response : Map.of()
            );
        } catch (Exception e) {
            log.warn("Khong the ket noi den AI service tai {}: {}", aiServiceUrl, e.getMessage());
            return Map.of(
                    "status", "DOWN",
                    "aiServiceUrl", aiServiceUrl,
                    "error", e.getMessage()
            );
        }
    }

    /**
     * Đồng bộ snapshot dữ liệu tương tác & đơn hàng sang AI Service để dựng/cache ma trận.
     */
    public boolean syncSnapshot(SnapshotPayload snapshot) {
        try {
            restClient.post()
                    .uri("/recommendations/sync")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(snapshot)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception e) {
            log.warn("Không thể đồng bộ snapshot tới AI service ({}): {}", aiServiceUrl, e.getMessage());
            return false;
        }
    }

    /**
     * Gọi POST /recommendations của AI Service để tính gợi ý món.
     * Trả về Optional.empty() nếu AI service tắt, lỗi mạng hoặc timeout.
     */
    public Optional<AiRecommendResponse> requestRecommendations(AiRecommendRequest request) {
        try {
            AiRecommendResponse response = restClient.post()
                    .uri("/recommendations")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(AiRecommendResponse.class);
            return Optional.ofNullable(response);
        } catch (Exception e) {
            log.warn("AI service không phản hồi khi gợi ý món ({}): {}", aiServiceUrl, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Gọi POST /chat của AI Service để nhận câu trả lời tư vấn món ăn bằng tiếng Việt.
     * Ném ServiceUnavailableException thân thiện nếu AI Service hoặc nhà cung cấp LLM không phản hồi.
     */
    public AiChatEngineResponse requestChat(AiChatEngineRequest request) {
        try {
            AiChatEngineResponse response = longTimeoutRestClient.post()
                    .uri("/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(AiChatEngineResponse.class);
            if (response == null || response.reply() == null || response.reply().isBlank()) {
                throw new ServiceUnavailableException("Trợ lý AI chưa phản hồi hợp lệ, vui lòng thử lại sau.");
            }
            return response;
        } catch (ServiceUnavailableException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            String detail = extractSafeErrorDetail(ex.getResponseBodyAsString());
            log.warn("AI service lỗi HTTP {} khi xử lý chat tại {}", ex.getStatusCode().value(), aiServiceUrl);
            throw new ServiceUnavailableException(
                    detail != null ? detail : "Trợ lý AI hiện không phản hồi từ nhà cung cấp LLM. Vui lòng thử lại sau."
            );
        } catch (Exception ex) {
            log.warn("Không thể kết nối AI service khi xử lý chat ({}): {}", aiServiceUrl, ex.getClass().getSimpleName());
            throw new ServiceUnavailableException("Dịch vụ trợ lý AI tạm thời không khả dụng, vui lòng thử lại sau.");
        }
    }

    /**
     * Gọi POST /forecast của AI Service để tính dự báo doanh thu 7 ngày bằng Holt-Winters.
     */
    public AiForecastEngineResponse requestForecast(AiForecastEngineRequest request) {
        try {
            AiForecastEngineResponse response = longTimeoutRestClient.post()
                    .uri("/forecast")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(AiForecastEngineResponse.class);
            if (response == null) {
                throw new ServiceUnavailableException("Dịch vụ dự báo AI chưa phản hồi hợp lệ, vui lòng thử lại sau.");
            }
            return response;
        } catch (ServiceUnavailableException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            log.warn("AI service lỗi HTTP {} khi tính dự báo tại {}", ex.getStatusCode().value(), aiServiceUrl);
            throw new ServiceUnavailableException("Dịch vụ dự báo AI gặp lỗi xử lý, vui lòng thử lại sau.");
        } catch (Exception ex) {
            log.warn("Không thể kết nối AI service khi tính dự báo ({}): {}", aiServiceUrl, ex.getClass().getSimpleName());
            throw new ServiceUnavailableException("Dịch vụ dự báo AI tạm thời không khả dụng, vui lòng thử lại sau.");
        }
    }

    /**
     * Gọi POST /ai/analyze-review của AI Service để phân tích sentiment review.
     * Trả về null nếu AI service không khả dụng (không block review creation).
     *
     * @author Trần Xuân Dưỡng (Tuần 8)
     */
    public AiReviewAnalysisResponse analyzeReview(String text) {
        try {
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> requestBody = java.util.Map.of("text", text);
            AiReviewAnalysisResponse response = restClient.post()
                    .uri("/ai/analyze-review")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(AiReviewAnalysisResponse.class);
            return response;
        } catch (Exception e) {
            log.warn("AI review analysis service không phản hồi ({}): {}", aiServiceUrl, e.getMessage());
            return null;
        }
    }

    /** DTO cho AI review analysis response */
    public record AiReviewAnalysisResponse(
            String status,
            String requestId,
            java.util.Map<String, Object> data,
            int latencyMs
    ) {}

        private static String extractSafeErrorDetail(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode root = OBJECT_MAPPER.readTree(body);
            JsonNode detail = root.get("detail");
            if (detail != null && detail.isTextual() && !detail.asText().isBlank()) {
                return detail.asText();
            }
            JsonNode message = root.get("message");
            if (message != null && message.isTextual() && !message.asText().isBlank()) {
                return message.asText();
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
