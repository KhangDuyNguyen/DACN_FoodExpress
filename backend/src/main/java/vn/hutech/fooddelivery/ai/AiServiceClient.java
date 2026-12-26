package vn.hutech.fooddelivery.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiChatEngineRequest;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiChatEngineResponse;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaRequest;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiEtaResponse;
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
    // Du doan thoi gian giao goi ngay luc xem truoc/dat don: timeout ngan, loi thi backend tu tinh bang cong thuc
    private final RestClient etaRestClient;
    private final String aiServiceUrl;

    private final boolean allowMockChat;

    @org.springframework.beans.factory.annotation.Autowired
    public AiServiceClient(org.springframework.core.env.Environment environment, @Value("${app.ai-service-url:http://localhost:8000}") String aiServiceUrl) {
        this(aiServiceUrl, environment.getActiveProfiles().length > 0
                && java.util.Arrays.stream(environment.getActiveProfiles())
                    .allMatch(profile -> "local".equals(profile) || "test".equals(profile))
                && !java.nio.file.Files.exists(java.nio.file.Path.of("/app/.foodexpress-production")));
    }

    public AiServiceClient(String aiServiceUrl) {
        this(aiServiceUrl, false);
    }

    AiServiceClient(String aiServiceUrl, boolean allowMockChat) {
        this.allowMockChat = allowMockChat;
        this.aiServiceUrl = aiServiceUrl;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = jsonClient(aiServiceUrl, requestFactory);

        SimpleClientHttpRequestFactory longRequestFactory = new SimpleClientHttpRequestFactory();
        longRequestFactory.setConnectTimeout(Duration.ofSeconds(3));
        longRequestFactory.setReadTimeout(Duration.ofSeconds(16));
        this.longTimeoutRestClient = jsonClient(aiServiceUrl, longRequestFactory);

        SimpleClientHttpRequestFactory etaRequestFactory = new SimpleClientHttpRequestFactory();
        etaRequestFactory.setConnectTimeout(Duration.ofSeconds(1));
        etaRequestFactory.setReadTimeout(Duration.ofSeconds(3));
        this.etaRestClient = jsonClient(aiServiceUrl, etaRequestFactory);
    }

    /**
     * RestClient.builder() tu tao ObjectMapper rieng (khong theo cau hinh Jackson cua Spring Boot) nen
     * LocalDate bi ghi thanh mang [2026,10,11]; Pydantic cua ai-service chi nhan chuoi "2026-10-11" va tra 422.
     * Dung chung 1 ObjectMapper ghi ngay theo ISO cho moi request goi AI service.
     */
    private static RestClient jsonClient(String baseUrl, SimpleClientHttpRequestFactory requestFactory) {
        ObjectMapper json = Jackson2ObjectMapperBuilder.json()
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build();
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .messageConverters(converters -> converters.replaceAll(converter ->
                        converter instanceof MappingJackson2HttpMessageConverter
                                ? new MappingJackson2HttpMessageConverter(json) : converter))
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
    void validateChatResponse(AiChatEngineResponse response) {
        if (response == null || response.reply() == null || response.reply().isBlank()
                || response.mode() == null || response.provider() == null || response.provider().isBlank()
                || response.suggestedItemIds() == null
                || response.suggestedItemIds().stream().anyMatch(id -> id == null || id <= 0)
                // LOCAL: mô hình tự train chạy trong ai-service, dùng được ở mọi môi trường
                || !("LOCAL".equals(response.mode()) && "local".equals(response.provider())
                    || "LLM".equals(response.mode()) && ("anthropic".equals(response.provider()) || allowMockChat)
                    || allowMockChat && "MOCK".equals(response.mode()) && "mock".equals(response.provider()))) {
            throw new ServiceUnavailableException("Trợ lý AI chưa phản hồi hợp lệ, vui lòng thử lại sau.");
        }
    }

    public AiChatEngineResponse requestChat(String subject, AiChatEngineRequest request) {
        try {
            AiChatEngineResponse response = longTimeoutRestClient.post()
                    .uri("/chat")
                    .header("X-FoodExpress-Subject", subject)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(AiChatEngineResponse.class);
            validateChatResponse(response);
            return response;
        } catch (ServiceUnavailableException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            String detail = extractSafeErrorDetail(ex.getResponseBodyAsString());
            if (ex.getStatusCode().value() == 429 && detail != null && detail.startsWith("Đã hết lượt")) {
                throw new vn.hutech.fooddelivery.common.TooManyRequestsException("Đã hết lượt tư vấn AI hôm nay. Vui lòng quay lại lúc 00:00 giờ Việt Nam.");
            }
            log.warn("AI service lỗi HTTP {} khi xử lý chat tại {}", ex.getStatusCode().value(), aiServiceUrl);
            throw new ServiceUnavailableException(
                    "Trợ lý AI hiện không phản hồi từ nhà cung cấp LLM. Vui lòng thử lại sau."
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

    /**
     * Goi POST /eta cua AI Service de du doan thoi gian giao (tuan 8).
     * Tra ve Optional.empty() neu AI service tat, loi hoac timeout (backend dung cong thuc du phong).
     */
    public Optional<AiEtaResponse> requestEta(AiEtaRequest request) {
        try {
            return Optional.ofNullable(etaRestClient.post()
                    .uri("/eta")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(AiEtaResponse.class));
        } catch (Exception e) {
            log.warn("AI service không phản hồi khi dự đoán thời gian giao ({}): {}", aiServiceUrl, e.getMessage());
            return Optional.empty();
        }
    }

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
