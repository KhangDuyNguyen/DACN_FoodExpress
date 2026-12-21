package vn.hutech.fooddelivery.assignment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import vn.hutech.fooddelivery.payment.*;
import vn.hutech.fooddelivery.security.JwtService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Technical fixtures with fake signing keys/external provider mock. NEVER a Sandbox E2E claim.
 * Assignment, payment handlers, transactions, OrderPlacedEvent, inbox and driver projection are real.
 */
@SpringBootTest(properties={"spring.config.import=", "app.jwt.secret=prompt37d_synthetic_test_key_at_least_32_chars",
        "app.admin.phone=", "app.admin.password=", "app.assignment.scheduling.enabled=false",
        "app.vnpay.tmn-code=FIXTURE", "app.vnpay.hash-secret=synthetic-fixture-signing-key",
        "app.momo.partner-code=FIXTURE", "app.momo.access-key=fixture-access", "app.momo.secret-key=synthetic-fixture-signing-key",
        "app.momo.cleanup.enabled=false", "app.vnpay.cleanup.enabled=false", "app.fcm.project-id="})
@AutoConfigureMockMvc @Testcontainers
class PaymentAssignmentIntegrationTest {
    static final String KEY="synthetic-fixture-signing-key";
    static final AtomicLong IDS=new AtomicLong(9100000);
    @Container @ServiceConnection static MySQLContainer<?> mysql=new MySQLContainer<>("mysql:8.4").withDatabaseName("prompt37d_payment_chain");
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired NamedParameterJdbcTemplate jdbc; @Autowired JwtService jwt;
    @MockitoBean MomoClient momoClient; @MockitoBean VnPayClient vnPayClient;
    long customer,owner,driverUser,driver,restaurant,item;
    @BeforeEach void inputFixtureOnly() {
        assertTrue(mysql.isRunning());
        assertEquals("prompt37d_payment_chain",jdbc.queryForObject("SELECT DATABASE()",Map.of(),String.class));
        jdbc.update("UPDATE drivers SET is_online=FALSE WHERE id>=9100000",Map.of());
        customer=user("CUSTOMER");owner=user("MERCHANT");driverUser=user("DRIVER");
        long merchant=IDS.incrementAndGet();restaurant=IDS.incrementAndGet();driver=IDS.incrementAndGet();
        jdbc.update("INSERT INTO merchants(id,owner_user_id,business_name) VALUES(:id,:owner,'37D fixture')",Map.of("id",merchant,"owner",owner));
        jdbc.update("INSERT INTO restaurants(id,merchant_id,name,address,lat,lng,status,open_status) VALUES(:id,:merchant,'37D fixture','Synthetic',10.77,106.70,'ACTIVE','OPEN')",Map.of("id",restaurant,"merchant",merchant));
        jdbc.update("INSERT INTO drivers(id,user_id,status,is_online,current_lat,current_lng,last_location_at) VALUES(:id,:user,'APPROVED',TRUE,10.77,106.70,:at)",Map.of("id",driver,"user",driverUser,"at",LocalDateTime.now().withNano(0)));
        long category=IDS.incrementAndGet();item=IDS.incrementAndGet();
        jdbc.update("INSERT INTO menu_categories(id,restaurant_id,name) VALUES(:id,:restaurant,'Fixture')",Map.of("id",category,"restaurant",restaurant));
        jdbc.update("INSERT INTO menu_items(id,category_id,name,price,is_available) VALUES(:id,:category,'Fixture meal',50000,TRUE)",Map.of("id",item,"category",category));
        when(momoClient.create(anyString(),any())).thenReturn(new MomoClient.CreateResult(0,"Fixture only","https://example.test/fixture-payment"));
    }
    @ParameterizedTest @ValueSource(strings={"MOMO","VNPAY"})
    void signedFixtureHandlerCommitsPaymentBeforeAutomaticAssignmentAndDeduplicates(String method) throws Exception {
        var order=checkout(method);long id=order.get("id").asLong();
        assertEquals("PENDING_PAYMENT",state(id));assertEquals(0,offers(id));
        callback(method,order,true,false);assertEquals("PLACED",state(id));assertEquals(1,offers(id));
        assertEquals("SUCCESS",jdbc.queryForObject("SELECT status FROM payments WHERE order_id=:id",Map.of("id",id),String.class));
        long offer=jdbc.queryForObject("SELECT id FROM order_assignments WHERE order_id=:id",Map.of("id",id),Long.class);
        assertEquals(driverUser,jdbc.queryForObject("SELECT user_id FROM notifications WHERE event_key=:key",Map.of("key","offer:"+offer+":offered"),Long.class));
        long notices=notices(id);callback(method,order,true,false);assertEquals(1,offers(id));assertEquals(notices,notices(id));
        mvc.perform(post("/api/driver/offers/{id}/accept",offer).header("Authorization",token(driverUser,"DRIVER"))).andExpect(status().isOk());
        mvc.perform(get("/api/driver/orders/{id}/details",id).header("Authorization",token(driverUser,"DRIVER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.payment.status").value("SUCCESS"))
                .andExpect(jsonPath("$.payment.collectionStatus").value("NO_COLLECTION")).andExpect(jsonPath("$.payment.amountToCollect").value(0));
    }
    @ParameterizedTest @ValueSource(strings={"MOMO","VNPAY"})
    void signedFailureFixtureCancelsWithoutAnOffer(String method) throws Exception {
        var order=checkout(method);callback(method,order,false,false);long id=order.get("id").asLong();
        assertEquals("CANCELLED",state(id));assertEquals(0,offers(id));
        assertEquals("FAILED",jdbc.queryForObject("SELECT status FROM payments WHERE order_id=:id",Map.of("id",id),String.class));
    }
    @ParameterizedTest @ValueSource(strings={"MOMO","VNPAY"})
    void invalidSignatureFixtureNeverPlacesOrAssigns(String method) throws Exception {
        var order=checkout(method);callback(method,order,true,true);long id=order.get("id").asLong();
        assertEquals("PENDING_PAYMENT",state(id));assertEquals(0,offers(id));
        assertEquals("PENDING",jdbc.queryForObject("SELECT status FROM payments WHERE order_id=:id",Map.of("id",id),String.class));
    }
    private JsonNode checkout(String method) throws Exception {
        mvc.perform(post("/api/cart/items").header("Authorization",token(customer,"CUSTOMER")).contentType("application/json").content("{\"menuItemId\":"+item+",\"quantity\":1}")).andExpect(status().isOk());
        var result=mvc.perform(post("/api/orders").header("Authorization",token(customer,"CUSTOMER")).contentType("application/json")
                .content("{\"receiverName\":\"37D fixture\",\"receiverPhone\":\"0900000000\",\"deliveryAddress\":\"Synthetic\",\"deliveryLat\":10.78,\"deliveryLng\":106.71,\"paymentMethod\":\""+method+"\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(result);
    }
    private void callback(String method,JsonNode order,boolean success,boolean tampered) throws Exception {
        String code=order.get("code").asText();long amount=new BigDecimal(order.get("totalAmount").asText()).longValueExact();
        if(method.equals("MOMO")) {
            var body=new HashMap<String,Object>();body.put("partnerCode","FIXTURE");body.put("orderId",code);body.put("requestId","fixture-"+code);
            body.put("amount",amount);body.put("resultCode",success?0:1006);body.put("transId",12345L);body.put("message","Fixture only");
            var fields=List.of("accessKey","amount","extraData","message","orderId","orderInfo","orderType","partnerCode","payType","requestId","responseTime","resultCode","transId");
            body.put("signature",tampered?"invalid-fixture-signature":MomoSigner.hmacSha256(KEY,MomoSigner.data("fixture-access",body,fields)));
            mvc.perform(post("/api/payments/momo/ipn").contentType("application/json").content(json.writeValueAsString(body))).andExpect(status().isNoContent());
        } else {
            var body=new HashMap<String,String>();body.put("vnp_TxnRef",code);body.put("vnp_Amount",String.valueOf(amount*100));body.put("vnp_ResponseCode",success?"00":"24");body.put("vnp_TransactionStatus",success?"00":"02");
            body.put("vnp_SecureHash",tampered?"invalid-fixture-signature":VnPaySigner.hmacSha512(KEY,VnPaySigner.buildQuery(body)));
            var req=get("/api/payments/vnpay/ipn");body.forEach(req::param);mvc.perform(req).andExpect(status().isOk());
        }
    }
    private long user(String role){long id=IDS.incrementAndGet();jdbc.update("INSERT INTO users(id,full_name,phone,password_hash,role,status) VALUES(:id,'37D synthetic',:phone,'not-for-login',:role,'ACTIVE')",Map.of("id",id,"phone","0"+id,"role",role));return id;}
    private String token(long id,String role){return "Bearer "+jwt.generateToken(id,role);}
    private String state(long id){return jdbc.queryForObject("SELECT status FROM orders WHERE id=:id",Map.of("id",id),String.class);}
    private long offers(long id){return jdbc.queryForObject("SELECT COUNT(*) FROM order_assignments WHERE order_id=:id",Map.of("id",id),Long.class);}
    private long notices(long id){return jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE data_json->>'$.orderId'=CAST(:id AS CHAR)",Map.of("id",id),Long.class);}
}
