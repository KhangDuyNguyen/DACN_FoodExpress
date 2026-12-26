package vn.hutech.fooddelivery.ai;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import vn.hutech.fooddelivery.ai.ChatRepository.ChatMenuItemRecord;
import vn.hutech.fooddelivery.ai.ChatRepository.LatestOrder;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiChatEngineRequest;
import vn.hutech.fooddelivery.ai.dto.AiEngineDtos.AiChatEngineResponse;
import vn.hutech.fooddelivery.ai.dto.ChatMessageDTO;
import vn.hutech.fooddelivery.ai.dto.ChatRequest;
import vn.hutech.fooddelivery.ai.dto.ChatResponse;
import vn.hutech.fooddelivery.order.DeliveryFeeRule;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Chatbot tu train (mode LOCAL): ai-service chi doan y dinh; cau tra loi ve don hang, quan dang mo
 * va phi giao phai lay tu database cua backend.
 */
class ChatLocalModelTest {

    /** Repository gia: 2 quan (1 mo, 1 dong), 1 don dang giao cua khach 42. */
    private static class FakeRepository extends ChatRepository {
        FakeRepository() {
            super(null);
        }

        @Override
        public List<ChatMenuItemRecord> findMenuItemsForChat(Long restaurantId) {
            return List.of(
                    item(1L, "Phở bò tái", 55000, 10L, "Phở 24", "OPEN"),
                    item(2L, "Phở gà", 50000, 10L, "Phở 24", "OPEN"),
                    item(3L, "Bún chả", 45000, 20L, "Bún Chả Demo", "CLOSED"));
        }

        @Override
        public Optional<LatestOrder> findLatestOrder(long userId) {
            return userId != 42L ? Optional.empty()
                    : Optional.of(new LatestOrder("FD261225000001", "DELIVERING", "Phở 24", new BigDecimal("70000")));
        }

        @Override
        public Optional<DeliveryFeeRule> findActiveFeeRule() {
            return Optional.of(new DeliveryFeeRule(new BigDecimal("15000"), new BigDecimal("2.00"), new BigDecimal("5000")));
        }

        @Override
        public long createChatSession(long userId) {
            return 1L;
        }

        @Override
        public Optional<Long> findSessionOwnerId(long sessionId) {
            return Optional.empty();
        }

        @Override
        public void insertChatMessage(long sessionId, String role, String content) {
        }

        @Override
        public List<ChatMessageDTO> findMessagesBySessionId(long sessionId, int limit) {
            return List.of();
        }

        static ChatMenuItemRecord item(long id, String name, long price, long restaurantId,
                                               String restaurant, String openStatus) {
            return new ChatMenuItemRecord(id, name, null, price, null, true, "Món chính",
                    restaurantId, restaurant, openStatus, 4.5, List.of());
        }
    }

    private static ChatResponse ask(Long userId, String intent, List<Long> itemIds) {
        AiServiceClient ai = new AiServiceClient("http://127.0.0.1") {
            @Override
            public AiChatEngineResponse requestChat(String subject, AiChatEngineRequest request) {
                return new AiChatEngineResponse("Câu trả lời của mô hình", itemIds, "LOCAL", "local", intent);
            }
        };
        return new ChatService(new FakeRepository(), ai, new ChatRateLimiter(10))
                .chat(userId, "127.0.0.1", new ChatRequest("câu hỏi", null, null));
    }

    @Test
    void orderQuestionIsAnsweredWithLatestOrderOfThatCustomer() {
        String reply = ask(42L, "don_hang", List.of()).reply();

        assertTrue(reply.contains("FD261225000001") && reply.contains("Phở 24"), reply);
        assertTrue(reply.contains("Đang giao") && reply.contains("70.000đ"), reply);
    }

    @Test
    void orderQuestionOfGuestOrNewCustomerShowsNoOrder() {
        assertTrue(ask(null, "don_hang", List.of()).reply().contains("đăng nhập"));

        String newCustomer = ask(7L, "don_hang", List.of()).reply();
        assertTrue(newCustomer.contains("chưa có đơn"), newCustomer);
        assertFalse(newCustomer.contains("FD261225000001"));
    }

    @Test
    void openRestaurantQuestionListsOnlyOpenOnesWithoutDuplicates() {
        String reply = ask(null, "quan_mo", List.of()).reply();

        assertEquals(2, reply.split("Phở 24", -1).length, "Phở 24 chi duoc nhac 1 lan: " + reply);
        assertFalse(reply.contains("Bún Chả Demo"));
    }

    @Test
    void deliveryFeeQuestionUsesActiveRuleInDatabase() {
        String reply = ask(null, "phi_giao", List.of()).reply();

        assertTrue(reply.contains("15.000đ") && reply.contains("2 km") && reply.contains("5.000đ"), reply);
    }

    @Test
    void otherIntentsKeepReplyOfModelAndVerifiedDishes() {
        ChatResponse response = ask(null, "tim_mon", List.of(1L));

        assertEquals("Câu trả lời của mô hình", response.reply());
        assertEquals("LOCAL", response.mode());
        assertEquals(1L, response.suggestedItems().getFirst().itemId());
    }

    @Test
    void replyNeverMentionsDishThatFailedVerification() {
        // Mon 999 khong co trong database: bo cau cua mo hinh, chi ke cac mon da kiem tra
        ChatResponse response = ask(null, "tim_mon", List.of(1L, 999L));

        assertFalse(response.reply().contains("Câu trả lời của mô hình"));
        assertTrue(response.reply().contains("Phở bò tái"));
        assertEquals(1, response.suggestedItems().size());
    }

    @Test
    void wholeMenuIsSentToLocalModelButOnly40DishesToPaidLlm() {
        for (var expected : List.of(Map.entry("local", 60), Map.entry("anthropic", 40))) {
            var sentItems = new AtomicInteger();
            var repository = new FakeRepository() {
                @Override
                public List<ChatMenuItemRecord> findMenuItemsForChat(Long restaurantId) {
                    return LongStream.rangeClosed(1, 60)
                            .mapToObj(id -> item(id, "Món " + id, 40000, id, "Quán " + id, "OPEN")).toList();
                }
            };
            AiServiceClient ai = new AiServiceClient("http://127.0.0.1") {
                @Override
                public AiChatEngineResponse requestChat(String subject, AiChatEngineRequest request) {
                    sentItems.set(request.menuItems().size());
                    return new AiChatEngineResponse("OK", List.of(), "LOCAL", "local", "tim_mon");
                }
            };
            ChatService service = new ChatService(repository, ai, new ChatRateLimiter(10));
            service.chatProvider = expected.getKey();

            service.chat(null, "127.0.0.1", new ChatRequest("ăn gì", null, null));

            assertEquals(expected.getValue(), sentItems.get(), expected.getKey());
        }
    }

    @Test
    void localModelIsAcceptedInProductionProfile() {
        MockEnvironment production = new MockEnvironment();
        production.setActiveProfiles("prod");
        AiServiceClient client = new AiServiceClient(production, "http://127.0.0.1");

        assertDoesNotThrow(() -> client.validateChatResponse(
                new AiChatEngineResponse("Xin chào", List.of(), "LOCAL", "local", "chao_hoi")));
    }
}
