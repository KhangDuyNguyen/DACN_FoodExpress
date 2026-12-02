package vn.hutech.fooddelivery.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.hutech.fooddelivery.common.TooManyRequestsException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Giới hạn tần suất gửi tin nhắn chatbot theo người dùng hoặc IP (sliding window).
 * Ngăn chặn lạm dụng gọi LLM API liên tục.
 */
@Component
public class ChatRateLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int MAX_TRACKED_KEYS = 2000;

    private final int maxRequestsPerMinute;
    private final ConcurrentHashMap<String, Deque<Instant>> requestTimestamps = new ConcurrentHashMap<>();

    public ChatRateLimiter(@Value("${app.ai.chat.rate-limit-per-minute:20}") int maxRequestsPerMinute) {
        this.maxRequestsPerMinute = Math.max(1, maxRequestsPerMinute);
    }

    public void checkAllowed(String key) {
        checkAllowed(key, Instant.now());
    }

    void checkAllowed(String key, Instant now) {
        if (requestTimestamps.size() > MAX_TRACKED_KEYS) {
            cleanupExpired(now);
        }
        String safeKey = (key == null || key.isBlank()) ? "anonymous" : key;
        Deque<Instant> timestamps = requestTimestamps.computeIfAbsent(safeKey, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            Instant cutoff = now.minus(WINDOW);
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequestsPerMinute) {
                throw new TooManyRequestsException(
                        "Bạn gửi tin nhắn quá nhanh (tối đa " + maxRequestsPerMinute + " lần/phút). Vui lòng đợi một lát rồi thử lại."
                );
            }
            timestamps.addLast(now);
        }
    }

    private void cleanupExpired(Instant now) {
        Instant cutoff = now.minus(WINDOW);
        requestTimestamps.entrySet().removeIf(entry -> {
            Deque<Instant> q = entry.getValue();
            synchronized (q) {
                while (!q.isEmpty() && q.peekFirst().isBefore(cutoff)) {
                    q.pollFirst();
                }
                return q.isEmpty();
            }
        });
    }
}
