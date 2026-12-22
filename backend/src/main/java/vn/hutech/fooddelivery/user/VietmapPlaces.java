package vn.hutech.fooddelivery.user;

import ch.qos.logback.classic.LoggerContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.util.Timeout;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.web.util.UriComponentsBuilder;
import vn.hutech.fooddelivery.common.*;
import vn.hutech.fooddelivery.user.ReverseGeocodeController.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import static vn.hutech.fooddelivery.common.LocalVietmapBudget.Kind.*;

/** References are short-lived, opaque, single-use and scoped to the signed-in customer. */
final class VietmapPlaces {
    private record Reference(long owner, String providerId, Instant expires) {}
    private final Map<UUID, Reference> choices = new HashMap<>();
    private final Map<Long, ArrayDeque<Instant>> recent = new HashMap<>();
    private final ObjectMapper json;
    private final String key;
    private final LocalVietmapBudget budget;
    private final String base;

    VietmapPlaces(Environment env, ObjectMapper json, boolean noStub) {
        this.json = json;
        budget = new LocalVietmapBudget(env);
        boolean enabled = noStub && env.matchesProfiles("local & !prod & !production & !test")
                && "true".equals(env.getProperty("LOCAL_VIETMAP_ADDRESS_ENABLED"));
        key = enabled ? env.getProperty("VIETMAP_SERVICES_KEY", "").strip() : "";
        base = "https://maps.vietmap.vn/api/";
    }

    // Package-private loopback fixture, no deployment key or configurable host.
    VietmapPlaces(ObjectMapper json, LocalVietmapBudget budget, int port) {
        this.json = json;
        this.budget = budget;
        key = "fixture";
        base = "http://127.0.0.1:" + port + "/api/";
    }

    List<Place> search(long user, Query query) {
        String text = query.text().strip();
        if (text.length() < 3) return List.of();
        var args = new LinkedHashMap<String,String>();
        args.put("text", text);
        if (query.focus() != null) args.put("focus", query.focus().lat() + "," + query.focus().lng());
        JsonNode rows = request(user, "autocomplete", args);
        if (!rows.isArray()) throw unavailable();
        List<Place> hits = new ArrayList<>();
        synchronized (this) {
            Instant now = Instant.now();
            choices.values().removeIf(item -> !item.expires().isAfter(now));
            for (var row : rows) {
                String address = line(row);
                String ref = row.path("ref_id").asText("").strip();
                if (address.isEmpty() || ref.isEmpty() || ref.length() > 4096) continue;
                UUID id = UUID.randomUUID();
                choices.put(id, new Reference(user, ref, now.plusSeconds(300)));
                String name = row.path("name").asText("").strip();
                hits.add(new Place(id, name.isEmpty() ? address : name, address));
                if (hits.size() == 8) break;
            }
        }
        return hits;
    }

    Pin select(long user, Choice choice) {
        Reference ref;
        synchronized (this) {
            ref = choices.get(choice.refId());
            if (ref == null || ref.owner() != user || !ref.expires().isAfter(Instant.now()))
                throw new ServiceUnavailableException("Kết quả đã hết hạn. Vui lòng tìm lại.");
            choices.remove(choice.refId());
        }
        JsonNode place = request(user, "place", Map.of("refid", ref.providerId()));
        String address = line(place);
        if (!place.path("lat").isNumber() || !place.path("lng").isNumber() || address.isEmpty())
            throw unavailable();
        BigDecimal lat = place.get("lat").decimalValue(), lng = place.get("lng").decimalValue();
        if (lat.abs().doubleValue() > 90 || lng.abs().doubleValue() > 180) throw unavailable();
        return new Pin(lat, lng, address);
    }

    Suggestion reverse(long user, Point point) {
        JsonNode rows = request(user, "reverse", Map.of("lat", point.lat().toPlainString(),
                "lng", point.lng().toPlainString()));
        String address = line(rows.path(0));
        if (address.isEmpty()) throw unavailable();
        return new Suggestion(address);
    }

    private String line(JsonNode row) {
        String display = row.path("display").asText("").strip();
        return display.length() > 255 ? "" : display;
    }

    private synchronized void reserve(long user, String action) {
        Instant now = Instant.now();
        var window = recent.computeIfAbsent(user, id -> new ArrayDeque<>());
        while (!window.isEmpty() && !window.peek().isAfter(now.minusSeconds(60))) window.remove();
        if (window.size() >= 12 || !budget.acquire(action.equals("reverse") ? REVERSE : PLACE)) {
            if (window.isEmpty()) recent.remove(user);
            throw limited();
        }
        window.add(now);
    }

    private JsonNode request(long user, String action, Map<String,String> params) {
        if (key.isBlank() || !(LoggerFactory.getILoggerFactory() instanceof LoggerContext context)
                || context.getLogger("org.apache.hc").isDebugEnabled()
                || context.getLoggerList().stream().anyMatch(l ->
                    l.getName().startsWith("org.apache.hc.") && l.isDebugEnabled())) throw unavailable();
        var builder = UriComponentsBuilder.fromUriString(base + action + "/v4")
                .queryParam("apikey", "{key}").queryParam("display_type", "5");
        params.keySet().forEach(k -> builder.queryParam(k, "{" + k + "}"));
        var values = new HashMap<>(params);
        values.put("key", key);
        var config = RequestConfig.custom().setConnectTimeout(Timeout.ofSeconds(1))
                .setResponseTimeout(Timeout.ofSeconds(3)).setAuthenticationEnabled(false).build();
        try (var http = HttpClients.custom().disableRedirectHandling().disableAutomaticRetries()
                .disableCookieManagement().setDefaultRequestConfig(config).build()) {
            var get = new HttpGet(builder.encode().buildAndExpand(values).toUri());
            reserve(user, action);
            return http.execute(get, response -> {
                if (response.getCode() == 429) throw limited();
                if (response.getCode() != 200 || response.getEntity() == null) throw unavailable();
                byte[] bytes = response.getEntity().getContent().readNBytes(262145);
                if (bytes.length > 262144) throw unavailable();
                JsonNode body = json.readTree(bytes);
                if (body == null) throw unavailable();
                return body;
            });
        } catch (IOException | IllegalArgumentException ignored) {
            throw unavailable();
        }
    }

    private static ServiceUnavailableException unavailable() {
        return new ServiceUnavailableException("Không thể tra địa chỉ. Hãy chọn ghim và nhập thủ công.");
    }

    private static TooManyRequestsException limited() {
        return new TooManyRequestsException("Đã đạt giới hạn tra cứu. Hãy nhập địa chỉ thủ công.");
    }
}
