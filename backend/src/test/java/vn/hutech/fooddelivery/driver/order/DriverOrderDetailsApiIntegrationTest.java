package vn.hutech.fooddelivery.driver.order;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import static org.mockito.Mockito.*;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import vn.hutech.fooddelivery.security.JwtService;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic fixtures in a disposable database only; no payment provider calls. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.import=", "app.admin.phone=", "app.admin.password=",
        "app.jwt.secret=driver_details_fixture_secret_at_least_32_characters",
        "app.assignment.scheduling.enabled=false"
})
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class DriverOrderDetailsApiIntegrationTest {
    @Container @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4").withDatabaseName("driver_details_test")
            .withCreateContainerCmdModifier(cmd -> cmd.getHostConfig().withMemory(512L * 1024 * 1024));
    @MockitoSpyBean NamedParameterJdbcTemplate jdbc;
    @Autowired TestRestTemplate rest;
    @Autowired JwtService jwt;
    @Autowired DriverOrderService service;

    void sql(String query) { jdbc.update(query, Map.of()); }
    @BeforeEach void fixtures() {
        assertTrue(mysql.isRunning());
        assertEquals("driver_details_test", jdbc.queryForObject("SELECT DATABASE()", Map.of(), String.class));
        for (String t : List.of("refunds","payments","order_item_options","order_items","order_assignments","orders","drivers","menu_items","menu_categories","restaurants","merchants","users"))
            sql("DELETE FROM " + t); // Fixed test-only table allowlist, never client input.
        sql("INSERT INTO users(id,full_name,phone,password_hash,role) VALUES (42,'QA Driver','0900000042','fixture','DRIVER'),(43,'QA Other','0900000043','fixture','DRIVER'),(44,'QA Customer','0900000044','fixture','CUSTOMER'),(45,'QA Merchant','0900000045','fixture','MERCHANT')");
        sql("INSERT INTO merchants(id,owner_user_id,business_name) VALUES(91,45,'QA Merchant')");
        sql("INSERT INTO restaurants(id,merchant_id,name,address,phone,lat,lng) VALUES(91,91,'QA Restaurant','QA Pickup','0280000000',10,106)");
        sql("INSERT INTO drivers(id,user_id,status) VALUES(7,42,'APPROVED'),(8,43,'APPROVED')");
        order(301);
        sql("INSERT INTO order_items(id,order_id,item_name,unit_price,quantity) VALUES(701,301,'Snapshot meal',47000,2),(702,301,'Second snapshot',0,1)");
        sql("INSERT INTO order_item_options(order_item_id,option_name,extra_price) VALUES(701,'Large snapshot',10000),(701,'Jelly snapshot',7000)");
    }
    void order(long id) {
        jdbc.update("""
            INSERT INTO orders(id,code,customer_id,restaurant_id,driver_id,status,receiver_name,receiver_phone,
              delivery_address,delivery_lat,delivery_lng,subtotal,delivery_fee,discount_amount,total_amount,payment_method)
            VALUES(:id,:code,44,91,7,'DELIVERING','QA Receiver','0900000044','QA Address',10,106,94000,15000,10000,99000,'COD')
            """, Map.of("id",id,"code","DETAILS-"+id));
    }
    ResponseEntity<JsonNode> get(long user, long order) {
        var h = new HttpHeaders(); h.setBearerAuth(jwt.generateToken(user,"DRIVER"));
        return rest.exchange("/api/driver/orders/"+order+"/details", HttpMethod.GET,new HttpEntity<>(h),JsonNode.class);
    }
    @Test void snapshotAmountsOptionsAndSafeResponse() {
        var r = get(42,301); assertEquals(200,r.getStatusCode().value()); assertEquals("no-store",r.getHeaders().getCacheControl());
        var b = r.getBody(); assertNotNull(b);
        assertEquals(99000,b.at("/payment/amountToCollect").asInt());
        assertEquals(2,b.path("items").size()); assertEquals(2,b.at("/items/0/options").size());
        assertEquals(47000,b.at("/items/0/unitPrice").asInt()); assertEquals(94000,b.at("/items/0/lineTotal").asInt());
        assertTrue(b.at("/items/0/imageUrl").isNull());
        assertFalse(b.toString().contains("password")); assertFalse(b.toString().contains("gatewayPayload"));
    }
    @Test void ownershipTerminalAndConflictAreHardFailures() {
        assertEquals(404,get(43,301).getStatusCode().value());
        assertEquals(403,get(44,301).getStatusCode().value());
        assertEquals(400,get(42,0).getStatusCode().value());
        order(302); assertEquals(409,get(42,301).getStatusCode().value());
        sql("UPDATE orders SET status='DELIVERED'"); assertEquals(404,get(42,301).getStatusCode().value());
        assertEquals(401,rest.getForEntity("/api/driver/orders/301/details",JsonNode.class).getStatusCode().value());
    }
    @Test void latestPaymentAndOlderRefundNeverSilentlyConfirm() {
        sql("UPDATE orders SET payment_method='MOMO'");
        sql("INSERT INTO payments(id,order_id,method,amount,status) VALUES(801,301,'MOMO',99000,'FAILED'),(802,301,'MOMO',99000,'SUCCESS')");
        assertEquals("NO_COLLECTION",get(42,301).getBody().at("/payment/collectionStatus").asText());
        sql("INSERT INTO refunds(payment_id,amount,status) VALUES(801,99000,'REJECTED')");
        assertTrue(get(42,301).getBody().at("/payment/amountToCollect").isNull());
        sql("DELETE FROM refunds");
        sql("INSERT INTO payments(id,order_id,method,amount,status) VALUES(803,301,'MOMO',99000,'FAILED')");
        assertTrue(get(42,301).getBody().at("/payment/amountToCollect").isNull());
    }
    @Test void menuChangesAffectOnlyIllustrationAndDeletionPreservesSnapshots() {
        sql("INSERT INTO menu_categories(id,restaurant_id,name) VALUES(91,91,'QA Category')");
        sql("INSERT INTO menu_items(id,category_id,name,price,image_url) VALUES(101,91,'Current menu name',999999,'/qa/meal.png')");
        sql("UPDATE order_items SET menu_item_id=101 WHERE id=701");
        var item = get(42,301).getBody().at("/items/0");
        assertEquals("Snapshot meal",item.path("name").asText()); assertEquals(47000,item.path("unitPrice").asInt());
        assertEquals("/qa/meal.png",item.path("imageUrl").asText());
        sql("DELETE FROM menu_items WHERE id=101");
        item = get(42,301).getBody().at("/items/0");
        assertTrue(item.path("menuItemId").isNull()); assertEquals("Snapshot meal",item.path("name").asText());
    }

    @Test void comboIllustrationIsScopedAndDoesNotReplaceSnapshotOrCod() {
        sql("INSERT INTO combos(id,restaurant_id,name,price,image_url) VALUES (501,91,'Updated combo',999999,'/qa/combo.webp')");
        sql("UPDATE order_items SET combo_id=501 WHERE id=701");
        var response = get(42,301);
        assertEquals(200,response.getStatusCode().value());
        var details = response.getBody();
        assertNotNull(details);
        var item = details.at("/items/0");
        assertEquals("/qa/combo.webp",item.path("imageUrl").asText());
        assertTrue(item.path("menuItemId").isNull());
        assertEquals("Snapshot meal",item.path("name").asText());
        assertEquals(47000,item.path("unitPrice").asInt());
        assertEquals(2,item.path("quantity").asInt());
        assertEquals(2,item.path("options").size());
        assertEquals(99000,details.at("/payment/amountToCollect").asInt());
        sql("DELETE FROM combos WHERE id=501");
        item = get(42,301).getBody().at("/items/0");
        assertTrue(item.path("imageUrl").isNull());
        assertEquals(94000,item.path("lineTotal").asInt());
    }

    @Test void unrelatedRestaurantImagesAreNotUsedEvenForInconsistentReferences() {
        sql("INSERT INTO restaurants(id,merchant_id,name,address,lat,lng) SELECT 92,merchant_id,'Second shop',address,lat,lng FROM restaurants WHERE id=91");
        sql("INSERT INTO combos(id,restaurant_id,name,price,image_url) VALUES (502,92,'Other combo',50000,'/qa/other-combo.webp')");
        sql("INSERT INTO menu_categories(id,restaurant_id,name) VALUES(92,92,'Other category')");
        sql("INSERT INTO menu_items(id,category_id,name,price,image_url) VALUES(102,92,'Other meal',99000,'/qa/other-meal.webp')");
        sql("UPDATE order_items SET combo_id=502 WHERE id=701");
        sql("UPDATE order_items SET menu_item_id=102 WHERE id=702");
        var details = get(42,301).getBody();
        assertNotNull(details);
        assertEquals(2,details.path("items").size());
        assertTrue(details.at("/items/0/imageUrl").isNull());
        assertTrue(details.at("/items/1/imageUrl").isNull());
        assertEquals("Second snapshot",details.at("/items/1/name").asText());
    }

    @Test void onlineRefundAndMismatchFixtures() {
        for (String method : List.of("MOMO", "VNPAY")) {
            sql("DELETE FROM refunds"); sql("DELETE FROM payments");
            jdbc.update("UPDATE orders SET payment_method=:method", Map.of("method", method));
            jdbc.update("INSERT INTO payments(id,order_id,method,amount,status) VALUES(801,301,:method,99000,'SUCCESS')", Map.of("method", method));
            assertEquals(0,get(42,301).getBody().at("/payment/amountToCollect").asInt(-1));
            for (String refund : List.of("PENDING", "COMPLETED", "REJECTED")) {
                sql("DELETE FROM refunds");
                jdbc.update("INSERT INTO refunds(payment_id,amount,status) VALUES(801,99000,:status)",Map.of("status",refund));
                assertTrue(get(42,301).getBody().at("/payment/amountToCollect").isNull());
            }
            sql("DELETE FROM refunds"); sql("UPDATE payments SET amount=98000");
            assertTrue(get(42,301).getBody().at("/payment/amountToCollect").isNull());
        }
    }

    @Test void fixedReadQueryBudgetAndCurrentOrderUnchanged() {
        clearInvocations(jdbc);
        assertEquals(2,service.getDetails(42,301).items().size());
        long queries = mockingDetails(jdbc).getInvocations().stream()
                .filter(i -> i.getMethod().getName().equals("query") && i.getArguments().length == 3
                        && i.getArgument(1) instanceof Map).count();
        assertEquals(3,queries,"Driver lookup + active header + flattened items; no per-item query");
        var h=new HttpHeaders(); h.setBearerAuth(jwt.generateToken(42,"DRIVER"));
        var current=rest.exchange("/api/driver/orders/current",HttpMethod.GET,new HttpEntity<>(h),JsonNode.class).getBody();
        assertNotNull(current); assertFalse(current.path("currentOrder").has("payment"));
        assertFalse(current.path("currentOrder").has("items"));
    }

    @Test void swaggerDescribesRequiredNullsAndCollectionEnum() {
        var doc=rest.getForObject("/v3/api-docs",JsonNode.class);
        assertNotNull(doc);
        var schema=doc.at("/components/schemas/DriverOrderPaymentDetails");
        var required=new HashSet<String>();schema.path("required").forEach(v -> required.add(v.asText()));
        assertTrue(required.containsAll(List.of("status","refundStatus","amountToCollect")));
        for (String field : List.of("status","refundStatus","amountToCollect")) {
            var property=schema.path("properties").path(field);
            boolean nullable=property.path("nullable").asBoolean();
            for (var type:property.path("type")) nullable|="null".equals(type.asText());
            assertTrue(nullable,field+" must allow explicit null");
        }
        assertEquals(3,schema.at("/properties/collectionStatus/enum").size());
    }
}
