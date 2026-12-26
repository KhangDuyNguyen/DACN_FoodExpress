package vn.hutech.fooddelivery.ai;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ChatIdentityTest {
    @Test void ignoresUntrustedHeaders() {
        var req = new MockHttpServletRequest();
        req.setRemoteAddr("192.0.2.12");
        req.addHeader("X-Forwarded-For","203.0.113.8");
        req.addHeader("X-FoodExpress-Subject","user:1");
        assertEquals("192.0.2.12", AiController.extractClientIp(req));
    }
}
