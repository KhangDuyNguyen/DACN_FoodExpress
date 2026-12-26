package vn.hutech.fooddelivery.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.hutech.fooddelivery.ai.ChatRepository.ChatMenuItemRecord;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiChatEngineRequest;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiChatEngineResponse;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiChatMenuCandidate;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiChatTurnPayload;
import vn.hutech.fooddelivery.ai.dto.ChatHistoryResponse;
import vn.hutech.fooddelivery.ai.dto.ChatMessageDTO;
import vn.hutech.fooddelivery.ai.dto.ChatRequest;
import vn.hutech.fooddelivery.ai.dto.ChatResponse;
import vn.hutech.fooddelivery.ai.dto.SuggestedMenuItemDTO;
import vn.hutech.fooddelivery.common.BadRequestException;
import vn.hutech.fooddelivery.common.ForbiddenException;
import vn.hutech.fooddelivery.common.NotFoundException;
import vn.hutech.fooddelivery.common.UnauthorizedException;

import java.text.Normalizer;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Nghiệp vụ Chatbot tư vấn món ăn tiếng Việt:
 * - Giới hạn tần suất request chống lạm dụng.
 * - Truy xuất thực đơn thật từ database, chỉ gửi các trường cần thiết và lọc nhóm ứng viên liên quan tới AI Service.
 * - Kiểm tra lại toàn bộ suggestedItemIds theo DB để đảm bảo không bịa tên món, giá bán hoặc món ngừng bán.
 * - Quản lý lịch sử hội thoại an toàn qua ai_chat_sessions/ai_chat_messages (cho user đăng nhập) hoặc bộ nhớ phiên ngắn hạn (cho guest).
 */
@Service
public class ChatService {

    private static final int MAX_AVAILABLE_CONTEXT_ITEMS = 40;
    private static final int MAX_LOCAL_CONTEXT_ITEMS = 500;
    private static final int MAX_UNAVAILABLE_CONTEXT_ITEMS = 8;
    private static final int MAX_HISTORY_TURNS = 8;
    private static final int MAX_GUEST_SESSIONS = 500;
    private static final Duration GUEST_SESSION_TTL = Duration.ofMinutes(30);

    private static final String MONEY = "(\\d+(?:[.,]\\d+)?)\\s*(k|nghin|ngan|trieu|tr|dong|vnd|d|₫)";
    private static final Pattern MAX_PRICE_PATTERN = Pattern.compile(
            "(duoi|toi da|khong qua|it hon|<=|<|tam|khoang|ngan sach|khong vuot qua|den)\\s*" + MONEY + "?(?![a-z0-9])"
    );
    private static final Pattern AMOUNT = Pattern.compile("(?<![\\d.,])" + MONEY + "(?![a-z0-9])");
    private static final Set<String> STOP_WORDS = Set.of(
            "toi", "minh", "em", "anh", "chi", "muon", "tim", "mon", "an", "nao", "co", "khong",
            "gia", "duoi", "tren", "khoang", "dong", "la", "gi", "voi", "cho", "xin", "goi", "y",
            "tu", "van", "phu", "hop", "nhe", "va", "hay", "hoac", "tai", "quan", "nha", "hang", "ngon"
    );

    private final ChatRepository chatRepository;
    private final AiServiceClient aiServiceClient;
    private final ChatRateLimiter rateLimiter;

    /** Cùng biến LLM_PROVIDER trong .env với ai-service. "local" là mô hình tự train, không tính tiền theo token nên gửi đủ thực đơn. */
    @Value("${LLM_PROVIDER:}")
    String chatProvider = "";

    private final ConcurrentHashMap<String, GuestSession> guestSessions = new ConcurrentHashMap<>();

    public ChatService(ChatRepository chatRepository, AiServiceClient aiServiceClient, ChatRateLimiter rateLimiter) {
        this.chatRepository = chatRepository;
        this.aiServiceClient = aiServiceClient;
        this.rateLimiter = rateLimiter;
    }

    // Re-read the latest committed catalog after the upstream call without locking merchant edits.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatResponse chat(Long userId, String clientIp, ChatRequest req) {
        String trimmedMessage = req.message() == null ? "" : req.message().trim();
        if (trimmedMessage.isEmpty()) {
            throw new BadRequestException("Tin nhắn không được để trống");
        }
        if (trimmedMessage.length() > 500) {
            throw new BadRequestException("Tin nhắn tối đa 500 ký tự");
        }

        String rateKey = userId != null ? "user:" + userId : "ip:" + (clientIp != null ? clientIp : "unknown");
        rateLimiter.checkAllowed(rateKey);

        // 1. Xác định cuộc hội thoại và tải lịch sử riêng tư
        Long dbSessionId = null;
        String effectiveConversationId;
        List<AiChatTurnPayload> historyPayloads;

        if (userId != null) {
            dbSessionId = resolveOrCreateUserSession(userId, req.conversationId());
            effectiveConversationId = String.valueOf(dbSessionId);
            historyPayloads = chatRepository.findMessagesBySessionId(dbSessionId, MAX_HISTORY_TURNS)
                    .stream()
                    .map(m -> new AiChatTurnPayload(m.role(), m.content()))
                    .toList();
        } else {
            effectiveConversationId = resolveGuestConversationId(req.conversationId());
            historyPayloads = getGuestHistory(effectiveConversationId);
        }

        // 2. Lấy dữ liệu menu thật từ MySQL và lọc tập ứng viên phù hợp
        List<ChatMenuItemRecord> allItems = chatRepository.findMenuItemsForChat(req.restaurantId());
        Long maxBudget = extractMaxBudget(normalizeVi(trimmedMessage));
        List<ChatMenuItemRecord> availableItems = new ArrayList<>();
        List<ChatMenuItemRecord> unavailableItems = new ArrayList<>();

        for (ChatMenuItemRecord item : allItems) {
            if (item.isAvailable() && "OPEN".equals(item.restaurantOpenStatus())) {
                if (maxBudget == null || item.price() <= maxBudget) {
                    availableItems.add(item);
                }
            } else {
                unavailableItems.add(item);
            }
        }

        int maxItems = "local".equals(chatProvider) ? MAX_LOCAL_CONTEXT_ITEMS : MAX_AVAILABLE_CONTEXT_ITEMS;
        List<AiChatMenuCandidate> contextAvailable = selectRelevantCandidates(trimmedMessage, availableItems, maxItems);
        List<AiChatMenuCandidate> contextUnavailable = selectMatchingUnavailable(trimmedMessage, unavailableItems, MAX_UNAVAILABLE_CONTEXT_ITEMS);

        // 3. Gọi AI Service (FastAPI -> LLM API hoặc Mock dev/test)
        AiChatEngineResponse engineResponse = aiServiceClient.requestChat(rateKey,
                new AiChatEngineRequest(
                        trimmedMessage,
                        effectiveConversationId,
                        historyPayloads,
                        contextAvailable,
                        contextUnavailable
                )
        );

        aiServiceClient.validateChatResponse(engineResponse);

        // 4. Hậu kiểm tất cả món gợi ý đối chiếu trực tiếp với DB (chỉ giữ món thật & đang bán)
        Map<Long, ChatMenuItemRecord> verified = new HashMap<>();
        if (!engineResponse.suggestedItemIds().isEmpty()) {
            Map<Long, AiChatMenuCandidate> sent = new HashMap<>();
            contextAvailable.forEach(item -> sent.put(item.itemId(), item));
            for (var current : chatRepository.findMenuItemsForChat(req.restaurantId())) {
                var original = sent.get(current.itemId());
                if (original != null && current.isAvailable() && "OPEN".equals(current.restaurantOpenStatus())
                        && current.price() == original.price() && current.restaurantId() == original.restaurantId()
                        && current.itemName().equals(original.itemName())
                        && current.restaurantName().equals(original.restaurantName())) {
                    verified.put(current.itemId(), current);
                }
            }
        }
        List<SuggestedMenuItemDTO> verifiedSuggestions = mapVerifiedSuggestions(engineResponse.suggestedItemIds(), verified);
        String cleanReply = switch (engineResponse.mode()) {
            case "LLM" -> catalogReply(verifiedSuggestions);
            case "LOCAL" -> localReply(userId, engineResponse, allItems, verifiedSuggestions);
            default -> engineResponse.reply().trim();
        };

        // 5. Lưu lịch sử hội thoại sau khi AI Service trả lời thành công
        if (dbSessionId != null) {
            chatRepository.insertChatMessage(dbSessionId, "USER", trimmedMessage);
            chatRepository.insertChatMessage(dbSessionId, "ASSISTANT", cleanReply);
        } else {
            appendGuestHistory(effectiveConversationId, trimmedMessage, cleanReply);
        }

        return new ChatResponse(
                effectiveConversationId,
                cleanReply,
                engineResponse.mode(),
                engineResponse.provider(),
                verifiedSuggestions
        );
    }

    /**
     * Mô hình tự train (LOCAL) chỉ đoán ý định. Câu hỏi về đơn, quán đang mở, phí giao: backend đọc database để trả lời.
     * Các ý định khác dùng câu của ai-service; nếu có món không qua được bước hậu kiểm thì chỉ kể các món đã kiểm.
     */
    private String localReply(Long userId, AiChatEngineResponse engineResponse, List<ChatMenuItemRecord> allItems,
                              List<SuggestedMenuItemDTO> verifiedSuggestions) {
        String intent = engineResponse.intent() == null ? "" : engineResponse.intent();
        return switch (intent) {
            case "don_hang" -> ChatIntentReplies.latestOrder(userId != null,
                    userId == null ? Optional.empty() : chatRepository.findLatestOrder(userId));
            case "quan_mo" -> ChatIntentReplies.openRestaurants(allItems);
            case "phi_giao" -> ChatIntentReplies.deliveryFee(chatRepository.findActiveFeeRule());
            default -> verifiedSuggestions.size() < engineResponse.suggestedItemIds().size()
                    ? catalogReply(verifiedSuggestions) : engineResponse.reply().trim();
        };
    }

    @Transactional(readOnly = true)
    public ChatHistoryResponse getConversationHistory(Long userId, String conversationId) {
        if (userId == null) {
            throw new UnauthorizedException("Vui lòng đăng nhập để xem lịch sử hội thoại");
        }
        Long sessionId = parseSessionId(conversationId)
                .orElseThrow(() -> new BadRequestException("Mã cuộc hội thoại không hợp lệ"));

        Long ownerId = chatRepository.findSessionOwnerId(sessionId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy cuộc hội thoại"));
        if (!ownerId.equals(userId)) {
            throw new ForbiddenException("Bạn không có quyền xem lịch sử cuộc hội thoại của người dùng khác");
        }
        List<ChatMessageDTO> messages = chatRepository.findMessagesBySessionId(sessionId, 50);
        return new ChatHistoryResponse(String.valueOf(sessionId), messages);
    }

    private long resolveOrCreateUserSession(long userId, String rawConversationId) {
        Optional<Long> parsedId = parseSessionId(rawConversationId);
        if (parsedId.isPresent()) {
            long sessionId = parsedId.get();
            Optional<Long> ownerOpt = chatRepository.findSessionOwnerId(sessionId);
            if (ownerOpt.isPresent()) {
                if (!ownerOpt.get().equals(userId)) {
                    throw new ForbiddenException("Bạn không có quyền truy cập cuộc hội thoại này");
                }
                return sessionId;
            }
        }
        return chatRepository.createChatSession(userId);
    }

    private static Optional<Long> parseSessionId(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        try {
            long val = Long.parseLong(trimmed);
            return val > 0 ? Optional.of(val) : Optional.empty();
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    private String resolveGuestConversationId(String rawConversationId) {
        if (rawConversationId != null && !rawConversationId.isBlank()) {
            String trimmed = rawConversationId.trim();
            if (trimmed.startsWith("guest-") && trimmed.length() <= 100) {
                return trimmed;
            }
        }
        return "guest-" + UUID.randomUUID();
    }

    private List<AiChatTurnPayload> getGuestHistory(String conversationId) {
        cleanupGuestSessions();
        GuestSession session = guestSessions.get(conversationId);
        if (session == null) {
            return List.of();
        }
        synchronized (session) {
            int size = session.turns.size();
            int from = Math.max(0, size - MAX_HISTORY_TURNS);
            return List.copyOf(session.turns.subList(from, size));
        }
    }

    private void appendGuestHistory(String conversationId, String userMsg, String assistantMsg) {
        cleanupGuestSessions();
        GuestSession session = guestSessions.computeIfAbsent(conversationId, k -> new GuestSession());
        synchronized (session) {
            session.lastAccessedAt = Instant.now();
            session.turns.add(new AiChatTurnPayload("USER", userMsg));
            session.turns.add(new AiChatTurnPayload("ASSISTANT", assistantMsg));
            while (session.turns.size() > 16) {
                session.turns.remove(0);
            }
        }
    }

    private void cleanupGuestSessions() {
        Instant cutoff = Instant.now().minus(GUEST_SESSION_TTL);
        if (guestSessions.size() > MAX_GUEST_SESSIONS) {
            guestSessions.entrySet().removeIf(e -> e.getValue().lastAccessedAt.isBefore(cutoff));
        }
    }

    // Only the ranking comes from the model. The transcript and cards use the same verified rows.
    private static String catalogReply(List<SuggestedMenuItemDTO> items) {
        if (items.isEmpty()) {
            return "Mình chưa tìm thấy gợi ý phù hợp từ thực đơn đang bán. Bạn muốn ăn món gì và tầm giá nào?";
        }
        var price = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"));
        var reply = new StringBuilder("Bạn có thể chọn một trong các món sau (chưa gồm tùy chọn và phí giao):");
        for (var item : items) {
            reply.append("\n• ").append(item.itemName()).append(" — ")
                    .append(price.format(item.price())).append(" đ tại ").append(item.restaurantName());
        }
        return reply.toString();
    }

    private static List<SuggestedMenuItemDTO> mapVerifiedSuggestions(
            List<Long> suggestedIds,
            Map<Long, ChatMenuItemRecord> availableById
    ) {
        if (suggestedIds == null || suggestedIds.isEmpty()) {
            return List.of();
        }
        List<SuggestedMenuItemDTO> verified = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Long itemId : suggestedIds) {
            if (itemId == null || !seen.add(itemId)) {
                continue;
            }
            ChatMenuItemRecord record = availableById.get(itemId);
            if (record == null || !record.isAvailable()) {
                continue;
            }
            verified.add(new SuggestedMenuItemDTO(
                    record.itemId(),
                    record.itemName(),
                    record.price(),
                    record.description(),
                    record.imageUrl(),
                    record.restaurantId(),
                    record.restaurantName(),
                    record.restaurantOpenStatus(),
                    true
            ));
            if (verified.size() >= 5) {
                break;
            }
        }
        return verified;
    }

    private static List<AiChatMenuCandidate> selectRelevantCandidates(
            String message,
            List<ChatMenuItemRecord> availableItems,
            int limit
    ) {
        if (availableItems.isEmpty()) {
            return List.of();
        }
        String normMsg = normalizeVi(message);
        List<String> tokens = extractTokens(normMsg);

        record Scored(ChatMenuItemRecord item, int score) {}
        List<Scored> scored = new ArrayList<>(availableItems.size());

        for (ChatMenuItemRecord item : availableItems) {
            int score = 0;
            String itemNameNorm = normalizeVi(item.itemName());
            String searchable = normalizeVi(
                    item.itemName() + " " +
                    (item.description() != null ? item.description() : "") + " " +
                    (item.categoryName() != null ? item.categoryName() : "") + " " +
                    item.restaurantName() + " " +
                    String.join(" ", item.cuisines())
            );

            for (String token : tokens) {
                if (itemNameNorm.contains(token)) {
                    score += 5;
                } else if (searchable.contains(token)) {
                    score += 3;
                }
            }
            scored.add(new Scored(item, score));
        }

        scored.sort(
                Comparator.comparingInt(Scored::score).reversed()
                        .thenComparing(Comparator.comparingDouble((Scored s) -> s.item().restaurantAvgRating()).reversed())
                        .thenComparingLong(s -> s.item().itemId())
        );

        return scored.stream()
                .limit(limit)
                .map(s -> toCandidate(s.item()))
                .toList();
    }

    private static List<AiChatMenuCandidate> selectMatchingUnavailable(
            String message,
            List<ChatMenuItemRecord> unavailableItems,
            int limit
    ) {
        if (unavailableItems.isEmpty()) {
            return List.of();
        }
        List<String> tokens = extractTokens(normalizeVi(message));
        if (tokens.isEmpty()) {
            return List.of();
        }
        List<AiChatMenuCandidate> matches = new ArrayList<>();
        for (ChatMenuItemRecord item : unavailableItems) {
            String text = normalizeVi(item.itemName() + " " + (item.description() != null ? item.description() : ""));
            boolean matched = tokens.stream().anyMatch(text::contains);
            if (matched) {
                matches.add(toCandidate(item));
                if (matches.size() >= limit) {
                    break;
                }
            }
        }
        return matches;
    }

    private static AiChatMenuCandidate toCandidate(ChatMenuItemRecord r) {
        return new AiChatMenuCandidate(
                r.itemId(),
                r.itemName(),
                r.description(),
                r.price(),
                r.categoryName(),
                r.restaurantId(),
                r.restaurantName(),
                r.restaurantOpenStatus(),
                r.cuisines(),
                r.isAvailable()
        );
    }

    private static String normalizeVi(String raw) {
        if (raw == null) {
            return "";
        }
        String replaced = raw.replace('đ', 'd').replace('Đ', 'D');
        String decomposed = Normalizer.normalize(replaced, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static List<String> extractTokens(String normMsg) {
        String[] parts = normMsg.split("[^a-z0-9]+");
        List<String> tokens = new ArrayList<>();
        for (String p : parts) {
            if (p.length() >= 2 && !STOP_WORDS.contains(p) && !p.chars().allMatch(Character::isDigit)) {
                tokens.add(p);
            }
        }
        return tokens;
    }

    private static Long extractMaxBudget(String normMsg) {
        Matcher m = MAX_PRICE_PATTERN.matcher(normMsg);
        if (m.find()) {
            Long value = money(m.group(2), m.group(3));
            if (value == null) return null;
            return Set.of("duoi", "it hon", "<").contains(m.group(1)) ? value - 1 : value;
        }
        // A single currency amount implies a budget, except for minimums and ranges.
        Matcher amount = AMOUNT.matcher(normMsg);
        if (!amount.find() || normMsg.matches(".*(?:tren|tu|toi thieu|>)\\s*\\d.*")) {
            return null;
        }
        Long value = money(amount.group(1), amount.group(2));
        return amount.find() ? null : value;
    }

    private static Long money(String numRaw, String unitRaw) {
        String unit = unitRaw != null ? unitRaw : "";
        try {
            if (unit.equals("k") || unit.equals("nghin") || unit.equals("ngan")) {
                return Math.round(Double.parseDouble(numRaw.replace(",", ".")) * 1000.0);
            }
            if (unit.equals("tr") || unit.equals("trieu")) {
                return Math.round(Double.parseDouble(numRaw.replace(",", ".")) * 1_000_000.0);
            }
            String digits = numRaw.replace(".", "").replace(",", "");
            long val = Long.parseLong(digits);
            if (val >= 1 && val <= 999 && unit.isEmpty()) {
                val *= 1000L;
            }
            return val;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static final class GuestSession {
        volatile Instant lastAccessedAt = Instant.now();
        final List<AiChatTurnPayload> turns = new ArrayList<>();
    }
}
