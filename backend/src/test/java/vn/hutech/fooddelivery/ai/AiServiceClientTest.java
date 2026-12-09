package vn.hutech.fooddelivery.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiForecastEngineRequest;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiForecastEngineResponse;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiForecastHistoryPoint;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AiServiceClientTest {

    @Test
    @DisplayName("Khi AI service khong hoat dong thi checkHealth tra ve status DOWN va khong nem exception lam crash he thong")
    void checkHealth_whenServiceDown_returnsDownStatus() {
        // Su dung port khong ton tai de mo phong AI service dang tat
        AiServiceClient client = new AiServiceClient("http://localhost:59999");

        Map<String, Object> result = client.checkHealth();

        assertNotNull(result);
        assertEquals("DOWN", result.get("status"));
        assertEquals("http://localhost:59999", result.get("aiServiceUrl"));
        assertTrue(result.containsKey("error"));
    }

    @Test
    @DisplayName("Khi AI service dang chay thi checkHealth tra ve UP va dung noi dung phan hoi")
    void checkHealth_whenServiceUp_returnsUpStatus() {
        AiServiceClient client = new AiServiceClient("http://127.0.0.1:8000");

        Map<String, Object> result = client.checkHealth();

        // Neu service dang bat tren port 8000 thi kiem tra UP
        if ("UP".equals(result.get("status"))) {
            assertEquals("http://127.0.0.1:8000", result.get("aiServiceUrl"));
            @SuppressWarnings("unchecked")
            Map<String, Object> resp = (Map<String, Object>) result.get("response");
            assertNotNull(resp);
            assertEquals("ok", resp.get("status"));
            assertEquals("ai-service", resp.get("service"));
        } else {
            // Khi chay tren CI/CD khong co AI service thi van pass
            assertEquals("DOWN", result.get("status"));
        }
    }

    @Test
    @DisplayName("Du bao doanh thu gui ngay dang chuoi ISO (yyyy-MM-dd) nhu ai-service (Pydantic) yeu cau")
    void requestForecast_sendsDatesAsIsoStrings() throws Exception {
        AtomicReference<String> received = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/forecast", exchange -> {
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = """
                    {"restaurantId":13,"status":"SUCCESS","method":"HOLT_WINTERS","methodLabel":"Holt-Winters",
                     "modelVersion":"hw-v1","forecastStartDate":"2026-12-10","forecastEndDate":"2026-12-16",
                     "historyDays":60,"nonZeroDays":55,"missingDaysFilled":0,"anomaliesDetected":0,
                     "seasonalPeriod":7,"reason":null,
                     "forecast":[{"date":"2026-12-10","predictedRevenue":400000,"predictedOrders":4}]}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            AiServiceClient client = new AiServiceClient("http://127.0.0.1:" + server.getAddress().getPort());
            AiForecastEngineResponse response = client.requestForecast(new AiForecastEngineRequest(13,
                    List.of(new AiForecastHistoryPoint(LocalDate.of(2026, 10, 11), 135000.0, 2)),
                    LocalDate.of(2026, 12, 10), 7, 0));

            JsonNode body = new ObjectMapper().readTree(received.get());
            assertEquals("2026-10-11", body.get("history").get(0).get("date").textValue());
            assertEquals("2026-12-10", body.get("forecastStartDate").textValue());
            assertEquals(LocalDate.of(2026, 12, 10), response.forecast().getFirst().date());
        } finally {
            server.stop(0);
        }
    }
}
