package vn.hutech.fooddelivery.assignment;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import vn.hutech.fooddelivery.common.ConflictException;
import vn.hutech.fooddelivery.order.OrderManagementService;
import vn.hutech.fooddelivery.order.OrderRepository;
import vn.hutech.fooddelivery.order.dto.ChangeOrderStatusRequest;
import vn.hutech.fooddelivery.security.JwtService;

import javax.sql.DataSource;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** MySQL 8.4/Flyway rieng; moi ghi fixture chi sau khi xac minh catalog va cong container. */
@SpringBootTest(properties = {
        "spring.config.import=", "app.jwt.secret=week5br_test_secret_at_least_thirty_two_chars",
        "app.admin.phone=", "app.admin.password=", "app.assignment.scheduling.enabled=false",
        "spring.datasource.hikari.connection-init-sql=SET SESSION innodb_lock_wait_timeout=5",
        "logging.level.org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration=ERROR"
})
@AutoConfigureMockMvc
@WithMockUser(roles = "DRIVER")
@Testcontainers(disabledWithoutDocker = true)
class OrderAssignmentIntegrationTest {
    private static final String DATABASE = "week5br_assignment_test";
    private static final AtomicLong IDS = new AtomicLong(810000);
    @Container @ServiceConnection
    static MySQLContainer<?> mysql = new vn.hutech.fooddelivery.deploy.DeployTestMySql().withDatabaseName(DATABASE);
    @Autowired NamedParameterJdbcTemplate jdbc;
    @Autowired DataSource dataSource;
    @Autowired AssignmentService assignments;
    @Autowired AssignmentRecoveryService recovery;
    @Autowired AssignmentOfferLifecycleService lifecycle;
    @Autowired DriverOfferDecisionService decisions;
    @Autowired DriverOfferService driverOffers;
    @Autowired OrderManagementService merchant;
    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @MockitoSpyBean OrderRepository orders;
    @MockitoSpyBean AssignmentOfferRepository parents;
    @MockitoSpyBean DriverOfferRepository offers;
    Fixture f;

    @BeforeEach void isolatedFixtureOnly() throws Exception {
        assertTrue(mysql.isRunning());
        try (var connection = dataSource.getConnection()) {
            assertEquals(DATABASE, connection.getCatalog());
            assertTrue(connection.getMetaData().getURL().contains(":" + mysql.getMappedPort(3306) + "/" + DATABASE));
        }
        jdbc.update("UPDATE orders SET status='CANCELLED' WHERE id>=810000", Map.of());
        jdbc.update("UPDATE order_assignments SET status='CANCELLED' WHERE order_id>=810000 AND status='OFFERED'", Map.of());
        jdbc.update("UPDATE drivers SET is_online=FALSE WHERE id>=810000", Map.of());
        long customer = user("CUSTOMER"), owner = user("MERCHANT"), driverUser = user("DRIVER"), otherUser = user("DRIVER");
        long merchantId = IDS.incrementAndGet(), restaurant = IDS.incrementAndGet();
        jdbc.update("INSERT INTO merchants (id,owner_user_id,business_name) VALUES (:id,:owner,'5BR Fixture')",
                Map.of("id", merchantId, "owner", owner));
        jdbc.update("""
                INSERT INTO restaurants (id,merchant_id,name,address,lat,lng)
                VALUES (:id,:merchant,'5BR Restaurant','Fixture pickup',10.77,106.70)
                """, Map.of("id", restaurant, "merchant", merchantId));
        long driver = driver(driverUser, 10.77), otherDriver = driver(otherUser, 10.78);
        long order = IDS.incrementAndGet();
        jdbc.update("""
                INSERT INTO orders (id,code,customer_id,restaurant_id,status,receiver_name,receiver_phone,
                                    delivery_address,delivery_lat,delivery_lng,subtotal,delivery_fee,total_amount)
                VALUES (:id,:code,:customer,:restaurant,'PLACED','Fixture','0900000000',
                        'Fixture delivery',10.78,106.71,50000,15001,65001)
                """, Map.of("id", order, "code", "FD261208" + String.format("%06d", order), "customer", customer, "restaurant", restaurant));
        orders.insertStatusHistory(order, "PLACED", customer, null);
        f = new Fixture(order, customer, owner, driverUser, driver, otherUser, otherDriver);
    }

    @Test void offerGetAcceptAndReplayLeaveOrderPlaced() {
        var before = row();
        long preparationHistory = history("PREPARING");
        var offer = assignments.createOffer(f.order()).orElseThrow();
        assertEquals(f.driver(), offer.driverId());
        assertEquals(1, driverOffers.getOffers(f.driverUser()).offers().size());
        assertTrue(lifecycle.reconcileOffer(offer.id()).isEmpty());
        var response = decisions.accept(f.driverUser(), offer.id());
        assertEquals("ACCEPTED", response.status());
        assertEquals(f.driver(), ((Number) row().get("driver_id")).longValue());
        assertEquals("PLACED", row().get("status"));
        assertEquals(preparationHistory, history("PREPARING"));
        assertEquals(before.get("accepted_at"), row().get("accepted_at"));
        var after = row(); long allHistory = history(null);
        assertEquals(response, decisions.accept(f.driverUser(), offer.id()));
        assertEquals(after, row()); assertEquals(allHistory, history(null));
        assertEquals(1, count("SELECT COUNT(*) FROM order_assignments WHERE order_id=:id AND status='ACCEPTED'"));
    }

    @Test void waitingWithoutCandidatesKeepsOrderUntilDriverBecomesAvailable() {
        jdbc.update("UPDATE drivers SET is_online=FALSE WHERE id IN (:a,:b)", Map.of("a", f.driver(), "b", f.otherDriver()));
        assertEquals(0, recovery.recoverWaitingOrders().created());
        assertEquals("PLACED", row().get("status")); assertNull(row().get("driver_id"));
        assertEquals(0, count("SELECT COUNT(*) FROM order_assignments WHERE order_id=:id"));
        jdbc.update("UPDATE drivers SET is_online=TRUE,last_location_at=:now WHERE id=:id",
                Map.of("id", f.driver(), "now", Timestamp.valueOf(LocalDateTime.now().withNano(0))));
        assertEquals(1, recovery.recoverWaitingOrders().created());
        assertEquals(0, recovery.recoverWaitingOrders().created());
    }

    @Test void merchantPreparesAfterAcceptAndCannotMoveReadyBackwards() throws Exception {
        var offer = assignments.createOffer(f.order()).orElseThrow();
        decisions.accept(f.driverUser(), offer.id());
        var before = row(); long beforeHistory = history(null);
        mvc.perform(patch("/api/merchant/orders/{id}/status", f.order())
                .header("Authorization", "Bearer " + jwt.generateToken(f.owner(), "MERCHANT"))
                .contentType("application/json").content("{\"status\":\"PREPARING\"}"))
                .andExpect(status().isOk());
        assertEquals("PLACED", before.get("status"));
        assertEquals("PREPARING", row().get("status"));
        assertEquals(beforeHistory + 1, history(null));
        assertThrows(vn.hutech.fooddelivery.common.ForbiddenException.class,
                () -> merchant.changeStatusByMerchant(f.customer(), f.order(), new ChangeOrderStatusRequest("PREPARING", null)));
        merchant.changeStatusByMerchant(f.owner(), f.order(), new ChangeOrderStatusRequest("READY_FOR_PICKUP", null));
        assertThrows(ConflictException.class,
                () -> merchant.changeStatusByMerchant(f.owner(), f.order(), new ChangeOrderStatusRequest("PREPARING", null)));
        assertEquals("READY_FOR_PICKUP", row().get("status")); assertEquals(1, history("PREPARING"));
        assertEquals(1, history("READY_FOR_PICKUP"));
    }

    @Test void rejectedDriverRemainsExcludedAndRecoveryCanRepairCommittedReject() {
        var first = assignments.createOffer(f.order()).orElseThrow();
        decisions.reject(f.driverUser(), first.id()); // Mo phong crash sau commit, truoc reassign.
        var report = recovery.recoverWaitingOrders();
        assertEquals(0, report.errors()); assertEquals(1, report.created());
        assertEquals(f.otherDriver(), jdbc.queryForObject("SELECT driver_id FROM order_assignments WHERE order_id=:id AND status='OFFERED'",
                Map.of("id", f.order()), Long.class));
        assertEquals("PLACED", row().get("status"));
    }

    @Test void assignmentWriteFailureRollsBackOfferAndDriverWithoutChangingOrderStatus() {
        var offer = assignments.createOffer(f.order()).orElseThrow();
        var before = row();
        var beforeOffer = jdbc.queryForMap("SELECT * FROM order_assignments WHERE id=:id", Map.of("id", offer.id()));
        long beforeHistory = history(null);
        doAnswer(call -> {
            call.callRealMethod();
            throw new DataIntegrityViolationException("fixture assignment failure");
        }).when(offers).assignOrder(f.order(), f.driver());

        assertThrows(DataIntegrityViolationException.class, () -> decisions.accept(f.driverUser(), offer.id()));
        assertEquals(before, row());
        assertEquals(beforeHistory, history(null));
        assertEquals(beforeOffer, jdbc.queryForMap("SELECT * FROM order_assignments WHERE id=:id", Map.of("id", offer.id())));
    }

    @ParameterizedTest @CsvSource({"PLACED,READY_FOR_PICKUP", "READY_FOR_PICKUP,PREPARING", "DELIVERING,PREPARING", "DELIVERED,PREPARING"})
    void merchantHttpCannotSkipPreparationOrMoveBackwards(String from, String target) throws Exception {
        setStatus(from); var before = row(); long beforeHistory = history(null);
        merchantHttp(f.owner(), "MERCHANT", target).andExpect(status().isConflict());
        assertEquals(before, row()); assertEquals(beforeHistory, history(null));
    }

    @Test void readyForPickupValidationStillRequiresAuthenticatedMerchantAndRestaurantOwnership() throws Exception {
        setStatus("PREPARING"); var before = row(); long beforeHistory = history(null);
        long otherMerchant = user("MERCHANT");
        merchantHttp(otherMerchant, "MERCHANT", "READY_FOR_PICKUP").andExpect(status().isForbidden());
        merchantHttp(f.customer(), "CUSTOMER", "READY_FOR_PICKUP").andExpect(status().isForbidden());
        merchantHttp(f.driverUser(), "DRIVER", "READY_FOR_PICKUP").andExpect(status().isForbidden());
        // Xoa @WithMockUser cua test cho request rieng nay; khong doi Security production.
        mvc.perform(patch("/api/merchant/orders/{id}/status", f.order())
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous())
                .contentType("application/json").content("{\"status\":\"READY_FOR_PICKUP\"}"))
                .andExpect(status().isUnauthorized());
        merchantHttp(f.owner(), "MERCHANT", "NOT_A_STATUS").andExpect(status().isBadRequest());
        assertEquals(before, row()); assertEquals(beforeHistory, history(null));
    }

    @ParameterizedTest @CsvSource({"true,PREPARING", "false,PREPARING", "true,READY_FOR_PICKUP", "false,READY_FOR_PICKUP"})
    void merchantAndAcceptSerializeOnOrderWithoutRegression(boolean merchantFirst, String target) throws Exception {
        var offer = assignments.createOffer(f.order()).orElseThrow();
        var locked = new CountDownLatch(1); var otherEntered = new CountDownLatch(1); var release = new CountDownLatch(1);
        Set<Long> connections = ConcurrentHashMap.newKeySet(); Set<String> isolation = ConcurrentHashMap.newKeySet();
        if (merchantFirst) {
            doAnswer(call -> { Object result = call.callRealMethod(); observe(connections, isolation); locked.countDown();
                assertTrue(release.await(10, TimeUnit.SECONDS)); return result; }).when(orders).lockForUpdate(f.order());
            doAnswer(call -> { observe(connections, isolation); otherEntered.countDown(); return call.callRealMethod(); }).when(parents).lockOrder(f.order());
        } else {
            doAnswer(call -> { Object result = call.callRealMethod(); observe(connections, isolation); locked.countDown();
                assertTrue(release.await(10, TimeUnit.SECONDS)); return result; }).when(parents).lockOrder(f.order());
            doAnswer(call -> { observe(connections, isolation); otherEntered.countDown(); return call.callRealMethod(); }).when(orders).lockForUpdate(f.order());
        }
        java.util.concurrent.Callable<Object> accept = () -> acceptResult(f.driverUser(), offer.id());
        java.util.concurrent.Callable<Object> prepare = () -> {
            merchant.changeStatusByMerchant(f.owner(), f.order(), new ChangeOrderStatusRequest("PREPARING", null));
            if (target.equals("READY_FOR_PICKUP")) merchant.changeStatusByMerchant(f.owner(), f.order(), new ChangeOrderStatusRequest(target, null));
            return row().get("status");
        };
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(merchantFirst ? prepare : accept);
            assertTrue(locked.await(10, TimeUnit.SECONDS));
            var second = executor.submit(merchantFirst ? accept : prepare);
            try { assertTrue(otherEntered.await(10, TimeUnit.SECONDS)); } finally { release.countDown(); }
            Object firstResult = first.get(20, TimeUnit.SECONDS);
            Object secondResult = second.get(20, TimeUnit.SECONDS);
            assertEquals("ACCEPTED", merchantFirst ? secondResult : firstResult);
        } finally { release.countDown(); }
        assertEquals(target, row().get("status"));
        assertEquals(f.driver(), ((Number) row().get("driver_id")).longValue());
        assertEquals(1, history("PREPARING")); assertEquals(target.equals("READY_FOR_PICKUP") ? 1 : 0, history("READY_FOR_PICKUP"));
        assertEquals(2, connections.size()); assertTrue(isolation.contains("READ-COMMITTED"));
        System.out.println("5BR_MYSQL_ORDER_LOCK merchantFirst=" + merchantFirst + " target=" + target + " isolation=" + isolation + " connections=" + connections);
    }

    @ParameterizedTest @ValueSource(strings = {"PLACED", "PREPARING", "READY_FOR_PICKUP"})
    void twoDriversCompeteOnlyOneAcceptsOnAssignableOrder(String state) throws Exception {
        prepareThroughMerchant(state);
        var first = assignments.createOffer(f.order()).orElseThrow();
        long otherOffer = IDS.incrementAndGet();
        jdbc.update("""
                INSERT INTO order_assignments (id,order_id,driver_id,status,offered_at,expires_at)
                VALUES (:id,:order,:driver,'OFFERED',:now,:expires)
                """, Map.of("id", otherOffer, "order", f.order(), "driver", f.otherDriver(),
                        "now", Timestamp.valueOf(LocalDateTime.now()), "expires", Timestamp.valueOf(LocalDateTime.now().plusSeconds(30))));
        var entered = new CountDownLatch(2); var release = new CountDownLatch(1);
        Set<Long> connections = ConcurrentHashMap.newKeySet(); Set<String> isolation = ConcurrentHashMap.newKeySet();
        doAnswer(call -> { observe(connections, isolation); entered.countDown(); assertTrue(release.await(10, TimeUnit.SECONDS));
            return call.callRealMethod(); }).when(parents).lockOrder(f.order());
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var a = executor.submit(() -> acceptResult(f.driverUser(), first.id()));
            var b = executor.submit(() -> acceptResult(f.otherUser(), otherOffer));
            try { assertTrue(entered.await(10, TimeUnit.SECONDS)); } finally { release.countDown(); }
            assertEquals(List.of("ACCEPTED", "CONFLICT"), java.util.stream.Stream.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS)).sorted().toList());
        } finally { release.countDown(); }
        assertEquals(2, connections.size()); assertEquals(Set.of("READ-COMMITTED"), isolation);
        assertEquals(state, row().get("status")); assertEquals(1, count("SELECT COUNT(*) FROM order_assignments WHERE order_id=:id AND status='ACCEPTED'"));
        System.out.println("5BR_MYSQL_TWO_DRIVERS connections=" + connections + " isolation=" + isolation);
    }

    @ParameterizedTest @ValueSource(strings = {"PREPARING", "READY_FOR_PICKUP"})
    void merchantProgressBeforeOfferRemainsVisibleAndAssignable(String state) {
        prepareThroughMerchant(state);
        var offer = assignments.createOffer(f.order()).orElseThrow();
        assertEquals(1, driverOffers.getOffers(f.driverUser()).offers().size());
        assertEquals("ACCEPTED", decisions.accept(f.driverUser(), offer.id()).status());
        assertEquals(state, row().get("status"));
        assertEquals(f.driver(), ((Number) row().get("driver_id")).longValue());
        assertTrue(assignments.createOffer(f.order()).isEmpty());
        assertEquals(1, count("SELECT COUNT(*) FROM order_assignments WHERE order_id=:id AND status='ACCEPTED'"));
    }

    @Test void acceptedDriverWaitsUntilReadyAndDeliveryRecordsEarningsOnce() {
        var offer = assignments.createOffer(f.order()).orElseThrow();
        decisions.accept(f.driverUser(), offer.id());
        assertThrows(ConflictException.class, () -> merchant.changeStatusByDriver(f.driverUser(), f.order(), "DELIVERING"));
        prepareThroughMerchant("PREPARING");
        assertThrows(ConflictException.class, () -> merchant.changeStatusByDriver(f.driverUser(), f.order(), "DELIVERING"));
        merchant.changeStatusByMerchant(f.owner(), f.order(), new ChangeOrderStatusRequest("READY_FOR_PICKUP", null));
        merchant.changeStatusByDriver(f.driverUser(), f.order(), "DELIVERING");
        merchant.changeStatusByDriver(f.driverUser(), f.order(), "DELIVERED");
        assertThrows(ConflictException.class, () -> merchant.changeStatusByDriver(f.driverUser(), f.order(), "DELIVERED"));
        assertEquals(1, history("DELIVERED"));
        assertEquals(1, count("SELECT COUNT(*) FROM driver_earnings WHERE order_id=:id"));
        assertEquals(new java.math.BigDecimal("12001"), jdbc.queryForObject("SELECT amount FROM driver_earnings WHERE order_id=:id", Map.of("id", f.order()), java.math.BigDecimal.class));
    }

    @Test
    @org.springframework.security.test.context.support.WithAnonymousUser
    void previewAdminGuard() throws Exception {
        var json = new com.fasterxml.jackson.databind.ObjectMapper();
        var pw=java.util.UUID.randomUUID().toString();
        String phone="09"+IDS.incrementAndGet()+"01";
        var form=new java.util.HashMap<String,String>(Map.of("phone",phone,"fullName","Preview Demo","password",pw,"role","ADMIN"));
        mvc.perform(post("/api/auth/register").contentType("application/json").content(json.writeValueAsBytes(form)))
                .andExpect(status().isBadRequest());
        form.put("role","CUSTOMER");
        mvc.perform(post("/api/auth/register").contentType("application/json").content(json.writeValueAsBytes(form)))
                .andExpect(status().isCreated());
        String endpoint="/api/admin/driver-monitoring";
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(endpoint))
                .andExpect(status().isUnauthorized());
        var response=mvc.perform(post("/api/auth/login").contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("identifier",phone,"password",pw))))
                .andExpect(status().isOk()).andReturn().getResponse();
        var token=json.readTree(response.getContentAsString()).path("token").asText();
        assertFalse(token.isBlank());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(endpoint)
                .header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="FE_MAP_BRIDGE", matches="[a-f0-9]{32}")
    void previewMapBridge() throws Exception {
        var fixture=Map.of("order",f.order(),"driver",f.otherDriver());
        jdbc.update("UPDATE orders SET driver_id=:driver,status='DELIVERING' WHERE id=:order",fixture);
        long offerOrder=IDS.incrementAndGet();
        jdbc.update("""
            INSERT INTO orders (id,code,customer_id,restaurant_id,status,receiver_name,receiver_phone,
              delivery_address,delivery_lat,delivery_lng,subtotal,delivery_fee,total_amount)
            SELECT :id,:code,customer_id,restaurant_id,'PLACED',receiver_name,receiver_phone,
              delivery_address,delivery_lat,delivery_lng,subtotal,delivery_fee,total_amount FROM orders WHERE id=:old
            """,Map.of("id",offerOrder,"code","FD261208"+offerOrder,"old",f.order()));
        assertEquals(f.driver(),assignments.createOffer(offerOrder).orElseThrow().driverId());
        long ready=driver(user("DRIVER"),10.775), stale=driver(user("DRIVER"),10.774), missing=driver(user("DRIVER"),10.771);
        jdbc.update("UPDATE drivers SET current_lng=106.705 WHERE id=:id",Map.of("id",ready));
        jdbc.update("UPDATE drivers SET current_lng=106.695,last_location_at=DATE_SUB(last_location_at,INTERVAL 90 SECOND) WHERE id=:id",Map.of("id",stale));
        jdbc.update("UPDATE drivers SET current_lng=NULL,current_lat=NULL,last_location_at=NULL WHERE id=:id",Map.of("id",missing));
        long admin=user("ADMIN");
        var seq=new java.util.concurrent.atomic.AtomicInteger();
        String secret=System.getenv("FE_MAP_BRIDGE");
        var server=com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1",0),0);
        var done=new java.util.concurrent.CountDownLatch(1);
        server.createContext("/",ex->{
            try(ex){
                if(!"GET".equals(ex.getRequestMethod()) || !secret.equals(ex.getRequestHeaders().getFirst("X-Fixture"))){ex.sendResponseHeaders(403,-1);return;}
                if("/done".equals(ex.getRequestURI().getPath())){ex.sendResponseHeaders(204,-1);done.countDown();return;}
                if(seq.incrementAndGet()==2)jdbc.update("UPDATE drivers SET current_lng=106.707,last_location_at=:at WHERE id=:id",Map.of("id",ready,"at",Timestamp.valueOf(LocalDateTime.now().withNano(0))));
                var res=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/admin/driver-monitoring")
                    .header("Authorization","Bearer "+jwt.generateToken(admin,"ADMIN"))).andReturn().getResponse();
                var bytes=res.getContentAsByteArray();
                ex.sendResponseHeaders(res.getStatus(),bytes.length);
                ex.getResponseBody().write(bytes);
            }catch(Exception e){done.countDown();}
        });
        server.start();
        try{
            java.nio.file.Files.writeString(java.nio.file.Path.of("target/preview-port.txt"),""+server.getAddress().getPort());
            assertTrue(done.await(65,java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(seq.get()>0);
        }finally{server.stop(0);}
    }

    @Test void previewDecisionFlow() throws Exception {
        long thirdUser=user("DRIVER"), third=driver(thirdUser,10.78);
        long stale=driver(user("DRIVER"),10.77);
        jdbc.update("UPDATE drivers SET last_location_at=DATE_SUB(last_location_at,INTERVAL 90 SECOND) WHERE id=:id",Map.of("id",stale));
        setStatus("CANCELLED");
        long restaurant = ((Number) row().get("restaurant_id")).longValue();
        // Input fixture only. Checkout and its event/listener/offer creation below are real production calls.
        jdbc.update("UPDATE restaurants SET status='ACTIVE',open_status='OPEN' WHERE id=:id", Map.of("id", restaurant));
        long category=IDS.incrementAndGet(), item=IDS.incrementAndGet();
        jdbc.update("INSERT INTO menu_categories(id,restaurant_id,name) VALUES (:id,:restaurant,'37BC fixture')", Map.of("id",category,"restaurant",restaurant));
        jdbc.update("INSERT INTO menu_items(id,category_id,name,price,is_available) VALUES (:id,:category,'37BC fixture',50000,TRUE)",Map.of("id",item,"category",category));
        String customer="Bearer "+jwt.generateToken(f.customer(),"CUSTOMER");
        mvc.perform(post("/api/cart/items").header("Authorization",customer).contentType("application/json")
                .content("{\"menuItemId\":"+item+",\"quantity\":1}")).andExpect(status().isOk());
        String response=mvc.perform(post("/api/orders").header("Authorization",customer).contentType("application/json")
                .content("{\"receiverName\":\"37BC fixture\",\"receiverPhone\":\"0900000000\",\"deliveryAddress\":\"Fixture\",\"deliveryLat\":10.78,\"deliveryLng\":106.71,\"paymentMethod\":\"COD\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id=new com.fasterxml.jackson.databind.ObjectMapper().readTree(response).get("id").asLong();
        mvc.perform(patch("/api/merchant/orders/{id}/status", id)
                .header("Authorization","Bearer "+jwt.generateToken(f.owner(),"MERCHANT"))
                .contentType("application/json").content("{\"status\":\"PREPARING\"}"))
                .andExpect(status().isOk());
        var first=assignments.recentDecisions().stream().filter(x->x.orderId()==id).findFirst().orElseThrow();
        assertEquals(f.driver(), first.winner());
        assertEquals(3L,first.entries().stream().filter(e->e.rank()!=null).count());
        assertTrue(first.entries().stream().anyMatch(e->e.driverId()==stale && e.rank()==null));
        decisions.reject(f.driverUser(),first.offerId());
        var second=assignments.createOffer(id).orElseThrow();
        assertEquals(f.otherDriver(),second.driverId());
        Thread.sleep(31000);
        assertEquals("EXPIRED",lifecycle.reconcileOffer(second.id()).orElseThrow().status());
        var last=assignments.createOffer(id).orElseThrow();
        assertEquals(third,last.driverId());
        decisions.accept(thirdUser,last.id());
        jdbc.update("UPDATE drivers SET is_online=false WHERE id IN (:ids)",Map.of("ids",java.util.List.of(stale,third)));
        long admin=user("ADMIN");
        var responseAdmin=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/admin/driver-monitoring")
                .header("Authorization","Bearer "+jwt.generateToken(admin,"ADMIN")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var tree=new com.fasterxml.jackson.databind.ObjectMapper().readTree(responseAdmin);
        int rounds=0;
        for(var x:tree.get("decisions")) if(x.get("orderId").asLong()==id){
            rounds++;
            var offer=Map.of("id",x.get("offerId").asLong());
            assertEquals(jdbc.queryForObject("SELECT driver_id FROM order_assignments WHERE id=:id",offer,Long.class),x.get("winner").asLong());
            String state=jdbc.queryForObject("SELECT status FROM order_assignments WHERE id=:id",offer,String.class);
            assertTrue(java.util.stream.StreamSupport.stream(tree.get("outcomes").spliterator(),false)
                .anyMatch(o->o.get("id").asLong()==offer.get("id") && state.equals(o.get("status").asText())));
            for(var e:x.get("entries")) if(e.get("reason").asText().equals("SELECTED")){
                assertEquals(1,e.get("rank").asInt());
                assertTrue(e.get("points").size()==4 && e.get("total").asDouble()>0);
            }
        }
        assertEquals(3,rounds);
        // Export only decision fields from this disposable test order for offline UI verification.
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper();
        var evidence=mapper.createObjectNode();
        evidence.put("now",tree.path("now").asText());
        evidence.putArray("drivers");
        var snapshots=evidence.putArray("decisions");
        var results=evidence.putArray("outcomes");
        for(var x:tree.get("decisions")) if(x.get("orderId").asLong()==id){
            snapshots.add(x);
            for(var o:tree.get("outcomes")) if(o.get("id").equals(x.get("offerId"))) results.add(o);
        }
        assertEquals(3,results.size());
        mapper.writeValue(new java.io.File("target/preview-decisions.json"),evidence);
        boolean busy=false;
        for(var d:tree.get("drivers")){
            assertNotEquals(stale,d.get("id").asLong());
            if(d.get("id").asLong()==third)busy="BUSY".equals(d.get("state").asText());
        }
        assertTrue(busy);
    }

    @Test void realCheckoutImmediatelyCreatesOfferThroughOrderPlacedListener() throws Exception {
        long restaurant = ((Number) row().get("restaurant_id")).longValue();
        // Input fixture only. Checkout and its event/listener/offer creation below are real production calls.
        jdbc.update("UPDATE restaurants SET status='ACTIVE',open_status='OPEN' WHERE id=:id", Map.of("id", restaurant));
        long category=IDS.incrementAndGet(), item=IDS.incrementAndGet();
        jdbc.update("INSERT INTO menu_categories(id,restaurant_id,name) VALUES (:id,:restaurant,'37BC fixture')", Map.of("id",category,"restaurant",restaurant));
        jdbc.update("INSERT INTO menu_items(id,category_id,name,price,is_available) VALUES (:id,:category,'37BC fixture',50000,TRUE)",Map.of("id",item,"category",category));
        String customer="Bearer "+jwt.generateToken(f.customer(),"CUSTOMER");
        mvc.perform(post("/api/cart/items").header("Authorization",customer).contentType("application/json")
                .content("{\"menuItemId\":"+item+",\"quantity\":1}")).andExpect(status().isOk());
        String response=mvc.perform(post("/api/orders").header("Authorization",customer).contentType("application/json")
                .content("{\"receiverName\":\"37BC fixture\",\"receiverPhone\":\"0900000000\",\"deliveryAddress\":\"Fixture\",\"deliveryLat\":10.78,\"deliveryLng\":106.71,\"paymentMethod\":\"COD\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id=new com.fasterxml.jackson.databind.ObjectMapper().readTree(response).get("id").asLong();
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM order_assignments WHERE order_id=:id AND status='OFFERED'",Map.of("id",id),Long.class));
        assertEquals("PLACED",jdbc.queryForObject("SELECT status FROM orders WHERE id=:id",Map.of("id",id),String.class));
    }

    @ParameterizedTest @ValueSource(booleans = {true,false})
    void merchantCancellationAndAcceptanceSerializeWithoutPartialAssignment(boolean cancelFirst) throws Exception {
        var offer=assignments.createOffer(f.order()).orElseThrow();
        var locked=new CountDownLatch(1);var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        Set<Long> connections=ConcurrentHashMap.newKeySet();Set<String> isolation=ConcurrentHashMap.newKeySet();
        if(cancelFirst){
            doAnswer(c->{Object v=c.callRealMethod();observe(connections,isolation);locked.countDown();assertTrue(release.await(10,TimeUnit.SECONDS));return v;}).when(orders).lockForUpdate(f.order());
            doAnswer(c->{observe(connections,isolation);entered.countDown();return c.callRealMethod();}).when(parents).lockOrder(f.order());
        } else {
            doAnswer(c->{Object v=c.callRealMethod();observe(connections,isolation);locked.countDown();assertTrue(release.await(10,TimeUnit.SECONDS));return v;}).when(parents).lockOrder(f.order());
            doAnswer(c->{observe(connections,isolation);entered.countDown();return c.callRealMethod();}).when(orders).lockForUpdate(f.order());
        }
        java.util.concurrent.Callable<String> cancel=()->{try{merchant.changeStatusByMerchant(f.owner(),f.order(),new ChangeOrderStatusRequest("CANCELLED","QA fixture"));return "CANCELLED";}catch(ConflictException expected){return "CONFLICT";}};
        java.util.concurrent.Callable<String> accept=()->acceptResult(f.driverUser(),offer.id());
        try(var executor=Executors.newVirtualThreadPerTaskExecutor()){
            var first=executor.submit(cancelFirst?cancel:accept);assertTrue(locked.await(10,TimeUnit.SECONDS));
            var second=executor.submit(cancelFirst?accept:cancel);
            try{assertTrue(entered.await(10,TimeUnit.SECONDS));}finally{release.countDown();}
            assertEquals(cancelFirst?"CANCELLED":"ACCEPTED",first.get(20,TimeUnit.SECONDS));
            assertEquals("CONFLICT",second.get(20,TimeUnit.SECONDS));
        }finally{release.countDown();}
        // OrderManagementService keeps its existing default RR; Assignment explicitly uses RC.
        // Verify both real isolation levels, rather than changing production transactions to suit a test.
        assertEquals(2,connections.size());assertEquals(Set.of("READ-COMMITTED","REPEATABLE-READ"),isolation);
        if(cancelFirst){
            assertEquals("CANCELLED",row().get("status"));assertNull(row().get("driver_id"));
            assertEquals(1,recovery.expireAndReassign().cancelled());
        }else{assertEquals("PLACED",row().get("status"));assertEquals(f.driver(),((Number)row().get("driver_id")).longValue());}
        assertEquals(0,count("SELECT COUNT(*) FROM driver_earnings WHERE order_id=:id"));
    }

    @ParameterizedTest @ValueSource(booleans = {true,false})
    void merchantCancellationAndOfferCreationSerializeOnTheRealOrderLock(boolean cancelFirst) throws Exception {
        var locked=new CountDownLatch(1);var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        Set<Long> connections=ConcurrentHashMap.newKeySet();Set<String> isolation=ConcurrentHashMap.newKeySet();
        if(cancelFirst){
            doAnswer(c->{Object v=c.callRealMethod();observe(connections,isolation);locked.countDown();assertTrue(release.await(10,TimeUnit.SECONDS));return v;}).when(orders).lockForUpdate(f.order());
            doAnswer(c->{observe(connections,isolation);entered.countDown();return c.callRealMethod();}).when(parents).lockOrder(f.order());
        }else{
            doAnswer(c->{Object v=c.callRealMethod();observe(connections,isolation);locked.countDown();assertTrue(release.await(10,TimeUnit.SECONDS));return v;}).when(parents).lockOrder(f.order());
            doAnswer(c->{observe(connections,isolation);entered.countDown();return c.callRealMethod();}).when(orders).lockForUpdate(f.order());
        }
        java.util.concurrent.Callable<Boolean> cancel=()->{merchant.changeStatusByMerchant(f.owner(),f.order(),new ChangeOrderStatusRequest("CANCELLED","QA fixture"));return true;};
        java.util.concurrent.Callable<Boolean> create=()->assignments.createOffer(f.order()).isPresent();
        try(var executor=Executors.newVirtualThreadPerTaskExecutor()){
            var first=executor.submit(cancelFirst?cancel:create);assertTrue(locked.await(10,TimeUnit.SECONDS));
            var second=executor.submit(cancelFirst?create:cancel);
            try{assertTrue(entered.await(10,TimeUnit.SECONDS));}finally{release.countDown();}
            assertTrue(first.get(20,TimeUnit.SECONDS));
            assertEquals(!cancelFirst,second.get(20,TimeUnit.SECONDS));
        }finally{release.countDown();}
        assertEquals(2,connections.size());assertEquals(Set.of("READ-COMMITTED","REPEATABLE-READ"),isolation);
        assertEquals("CANCELLED",row().get("status"));assertNull(row().get("driver_id"));
        assertEquals(cancelFirst?0:1,recovery.expireAndReassign().cancelled());
        assertEquals(0,count("SELECT COUNT(*) FROM order_assignments WHERE order_id=:id AND status IN ('OFFERED','ACCEPTED')"));
        assertEquals(0,count("SELECT COUNT(*) FROM driver_earnings WHERE order_id=:id"));
    }

    private void prepareThroughMerchant(String state) {
        if(!state.equals("PLACED"))merchant.changeStatusByMerchant(f.owner(),f.order(),new ChangeOrderStatusRequest("PREPARING",null));
        if(state.equals("READY_FOR_PICKUP"))merchant.changeStatusByMerchant(f.owner(),f.order(),new ChangeOrderStatusRequest("READY_FOR_PICKUP",null));
    }

    @Test void merchantCancelAfterAcceptReturns409AndPreservesAllBusinessRows() throws Exception {
        var offer=assignments.createOffer(f.order()).orElseThrow();
        decisions.accept(f.driverUser(),offer.id());
        var orderBefore=row();long historyBefore=history(null);
        var offerBefore=jdbc.queryForList("SELECT * FROM order_assignments WHERE order_id=:id",Map.of("id",f.order()));
        var paymentBefore=jdbc.queryForList("SELECT * FROM payments WHERE order_id=:id",Map.of("id",f.order()));
        var driverBefore=jdbc.queryForMap("SELECT * FROM drivers WHERE id=:id",Map.of("id",f.driver()));
        mvc.perform(patch("/api/merchant/orders/{id}/status",f.order())
                .header("Authorization","Bearer "+jwt.generateToken(f.owner(),"MERCHANT"))
                .contentType("application/json").content("{\"status\":\"CANCELLED\",\"reason\":\"QA cancellation contract\"}"))
                .andExpect(status().isConflict());
        assertEquals(orderBefore,row());assertEquals(historyBefore,history(null));
        assertEquals(offerBefore,jdbc.queryForList("SELECT * FROM order_assignments WHERE order_id=:id",Map.of("id",f.order())));
        assertEquals(paymentBefore,jdbc.queryForList("SELECT * FROM payments WHERE order_id=:id",Map.of("id",f.order())));
        assertEquals(driverBefore,jdbc.queryForMap("SELECT * FROM drivers WHERE id=:id",Map.of("id",f.driver())));
        assertEquals(0,count("SELECT COUNT(*) FROM driver_earnings WHERE order_id=:id"));
    }

    @ParameterizedTest @ValueSource(strings = {"PREPARING", "READY_FOR_PICKUP"})
    void acceptedReplayDoesNotDuplicateNotificationsOrOrderAssignment(String state) {
        prepareThroughMerchant(state);
        var offer=assignments.createOffer(f.order()).orElseThrow();
        assertEquals(1,count("SELECT COUNT(*) FROM notifications WHERE JSON_UNQUOTE(JSON_EXTRACT(data_json,'$.orderId'))=CAST(:id AS CHAR) AND event_key LIKE 'offer:%:offered'"),
                "An assignable order must still notify the invited driver; do not hide a cross-module integration gap");
        assertEquals(f.driverUser(),jdbc.queryForObject("SELECT user_id FROM notifications WHERE event_key=:key",Map.of("key","offer:"+offer.id()+":offered"),Long.class));
        decisions.accept(f.driverUser(),offer.id());
        assertEquals(1,count("SELECT COUNT(*) FROM notifications WHERE JSON_UNQUOTE(JSON_EXTRACT(data_json,'$.orderId'))=CAST(:id AS CHAR) AND event_key LIKE 'offer:%:accepted'"));
        assertEquals(f.owner(),jdbc.queryForObject("SELECT user_id FROM notifications WHERE event_key=:key",Map.of("key","offer:"+offer.id()+":accepted"),Long.class));
        long notices=count("SELECT COUNT(*) FROM notifications WHERE JSON_UNQUOTE(JSON_EXTRACT(data_json,'$.orderId'))=CAST(:id AS CHAR)");
        assertTrue(notices>0, "Production business events must have produced an inbox notification");
        decisions.accept(f.driverUser(),offer.id());
        assertEquals(notices,count("SELECT COUNT(*) FROM notifications WHERE JSON_UNQUOTE(JSON_EXTRACT(data_json,'$.orderId'))=CAST(:id AS CHAR)"));
        assertEquals(1,count("SELECT COUNT(*) FROM order_assignments WHERE order_id=:id AND status='ACCEPTED'"));
        assertEquals(state,row().get("status"));
    }

    private void observe(Set<Long> connections, Set<String> isolation) {
        connections.add(jdbc.queryForObject("SELECT CONNECTION_ID()", Map.of(), Long.class));
        isolation.add(jdbc.queryForObject("SELECT @@transaction_isolation", Map.of(), String.class));
    }
    private org.springframework.test.web.servlet.ResultActions merchantHttp(long user, String role, String target) throws Exception {
        return mvc.perform(patch("/api/merchant/orders/{id}/status", f.order())
                .header("Authorization", "Bearer " + jwt.generateToken(user, role))
                .contentType("application/json").content("{\"status\":\"" + target + "\"}"));
    }
    private String acceptResult(long user, long offer) {
        try { return decisions.accept(user, offer).status(); } catch (ConflictException expected) { return "CONFLICT"; }
    }
    private long user(String role) {
        long id = IDS.incrementAndGet();
        jdbc.update("INSERT INTO users (id,full_name,phone,email,password_hash,role,status) VALUES (:id,'5BR Fixture',:phone,:email,'not-a-login-hash',:role,'ACTIVE')",
                Map.of("id", id, "phone", "09" + id, "email", "5br-" + id + "@example.test", "role", role)); return id;
    }
    private long driver(long user, double lat) {
        long id = IDS.incrementAndGet();
        jdbc.update("INSERT INTO drivers (id,user_id,status,is_online,current_lat,current_lng,last_location_at) VALUES (:id,:user,'APPROVED',TRUE,:lat,106.70,:now)",
                Map.of("id", id, "user", user, "lat", lat, "now", Timestamp.valueOf(LocalDateTime.now().withNano(0)))); return id;
    }
    private void setStatus(String status) {
        if (!status.equals("PLACED")) {
            assertEquals(1, orders.updateStatus(f.order(), "PLACED", status, null));
            orders.insertStatusHistory(f.order(), status, f.owner(), null);
        }
    }
    private Map<String, Object> row() { return jdbc.queryForMap("SELECT * FROM orders WHERE id=:id", Map.of("id", f.order())); }
    private long history(String status) {
        return status == null ? count("SELECT COUNT(*) FROM order_status_history WHERE order_id=:id")
                : jdbc.queryForObject("SELECT COUNT(*) FROM order_status_history WHERE order_id=:id AND status=:status", Map.of("id", f.order(), "status", status), Long.class);
    }
    private long count(String sql) { return jdbc.queryForObject(sql, Map.of("id", f.order()), Long.class); }
    private record Fixture(long order, long customer, long owner, long driverUser, long driver, long otherUser, long otherDriver) {}
}
