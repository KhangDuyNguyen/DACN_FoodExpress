package vn.hutech.fooddelivery.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import vn.hutech.fooddelivery.common.ServiceUnavailableException;
import vn.hutech.fooddelivery.common.TooManyRequestsException;
import vn.hutech.fooddelivery.user.ReverseGeocodeController.Point;
import vn.hutech.fooddelivery.user.ReverseGeocodeController.Suggestion;

import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.HashMap;
import java.util.Map;

/** Loopback stub for local/test only. Live reverse requires explicit activation and a persistent budget. */
@Service
public class ReverseGeocodeService {
    private static final String UNAVAILABLE = "Không thể tra địa chỉ lúc này. Vui lòng nhập địa chỉ thủ công.";
    private static final Duration TIMEOUT = Duration.ofSeconds(4);
    final VietmapPlaces places;
    private final ObjectMapper json;
    private final URI endpoint;
    private final HttpClient http;
    private final Map<Long, Integer> daily = new HashMap<>();
    private LocalDate day;
    private int total;

    static boolean productionLocked() {
        return java.nio.file.Files.exists(java.nio.file.Path.of("/app/.foodexpress-production"));
    }

    public ReverseGeocodeService(Environment env, ObjectMapper json) {
        this.json = json;
        String port = env.getProperty("REVERSE_GEOCODING_STUB_PORT", "");
        boolean enabled = !productionLocked() && env.matchesProfiles("(local | test) & !prod & !production")
                && "true".equalsIgnoreCase(env.getProperty("REVERSE_GEOCODING_ENABLED"))
                && port.matches("[1-9][0-9]{0,4}") && Integer.parseInt(port) <= 65535;
        places = new VietmapPlaces(env, json, port.isEmpty());
        endpoint = enabled ? URI.create("http://127.0.0.1:" + port + "/reverse") : null;
        http = enabled ? HttpClient.newBuilder().connectTimeout(TIMEOUT)
                .proxy(HttpClient.Builder.NO_PROXY).followRedirects(HttpClient.Redirect.NEVER).build() : null;
    }

    // In-process limits only for this local stub. Reserve before issuing the single request.
    synchronized void reserve(long userId, LocalDate today) {
        if (!today.equals(day)) {
            day = today;
            daily.clear();
            total = 0;
        }
        if (total >= 50 || daily.getOrDefault(userId, 0) >= 10) throw limited();
        total++;
        daily.merge(userId, 1, Integer::sum);
    }

    private static TooManyRequestsException limited() {
        return new TooManyRequestsException("Đã hết lượt tra địa chỉ. Bạn có thể nhập thủ công.");
    }

    Suggestion lookup(long userId, Point point) {
        if (endpoint == null) return places.reverse(userId, point);
        reserve(userId, LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")));
        try {
            HttpRequest request = HttpRequest.newBuilder(endpoint).timeout(TIMEOUT)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(point))).build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 429) throw limited();
            if (response.statusCode() == 200) {
                var line = json.readTree(response.body()).path("addressLine");
                if (line.isTextual() && !line.asText().isBlank() && line.asText().length() <= 255)
                    return new Suggestion(line.asText().strip());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (IOException ignored) {
            // Upstream errors may contain location details. Use only the safe local message.
        }
        throw new ServiceUnavailableException(UNAVAILABLE);
    }
}
