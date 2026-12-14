package vn.hutech.fooddelivery.assignment;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.*;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.util.*;
import java.nio.file.*;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.DEFINED_PORT,properties={"debug=false","logging.level.org.springframework=INFO","logging.level.org.springframework.jdbc=INFO","server.port=18086","spring.config.import=","app.jwt.secret=","app.admin.phone=","app.admin.password=","app.fcm.project-id=","app.ai-service-url=http://127.0.0.1:1","app.assignment.scheduling.enabled=false","app.cors.allowed-origins=http://127.0.0.1:5179,http://localhost:5179"})
@Testcontainers
@org.springframework.context.annotation.Import(Week8ScoringQaEnvironment.LoadingFixture.class)
@EnabledIfSystemProperty(named="week8.ui",matches="true")
class Week8ScoringQaEnvironment {
 @Container @ServiceConnection static MySQLContainer<?> mysql=new MySQLContainer<>("mysql:8.4");
 static final String QA_SECRET=UUID.randomUUID().toString()+UUID.randomUUID();
 static final Path DATA=Path.of(System.getenv("LOCALAPPDATA"),"FoodExpress","Week8ScoringQa");
 @DynamicPropertySource static void props(DynamicPropertyRegistry p){p.add("app.jwt.secret",()->QA_SECRET);p.add("app.avatar.storage-root",()->DATA.resolve("avatars").toString());}
 @Autowired TestRestTemplate rest; @Autowired NamedParameterJdbcTemplate jdbc;
 @Test void serveIsolatedUiFixtures()throws Exception{
  Files.createDirectories(DATA);Map<String,Object> credentials=new LinkedHashMap<>();
  long driverId=0;
  for(String role:List.of("DRIVER","CUSTOMER","ADMIN","MERCHANT")){
   String phone="09"+String.format("%08d",Math.abs(UUID.randomUUID().hashCode())%100000000),password=UUID.randomUUID().toString();
   var body=new HashMap<String,Object>(Map.of("fullName","Week8 QA "+role,"phone",phone,"password",password,"role",(role.equals("ADMIN")||role.equals("MERCHANT"))?"CUSTOMER":role));
   if(role.equals("DRIVER")){body.put("vehicleType","MOTORBIKE");body.put("licensePlate","59A1-12345");}
   var registration=rest.postForEntity("/api/auth/register",body,JsonNode.class);
   if(registration.getStatusCode().value()!=201)throw new IllegalStateException("UI fixture registration failed");
   long user=registration.getBody().path("user").path("id").asLong();
   if(role.equals("DRIVER")){jdbc.update("UPDATE drivers SET status='APPROVED',is_online=0 WHERE user_id=:id",Map.of("id",user));driverId=jdbc.queryForObject("SELECT id FROM drivers WHERE user_id=:id",Map.of("id",user),Long.class);}
   if(role.equals("ADMIN"))jdbc.update("UPDATE users SET role='ADMIN' WHERE id=:id",Map.of("id",user));
   if(role.equals("MERCHANT")){
    jdbc.update("UPDATE users SET role='MERCHANT' WHERE id=:id",Map.of("id",user));
    jdbc.update("INSERT INTO merchants(owner_user_id,business_name,status) VALUES(:id,'Week8 QA Merchant','APPROVED')",Map.of("id",user));
    long merchant=jdbc.queryForObject("SELECT id FROM merchants WHERE owner_user_id=:id",Map.of("id",user),Long.class);
    jdbc.update("INSERT INTO restaurants(merchant_id,name,address,lat,lng,status,open_status) VALUES(:id,'Week8 QA Restaurant','Synthetic QA address',10.7700,106.7000,'APPROVED','OPEN')",Map.of("id",merchant));
    long restaurant=jdbc.queryForObject("SELECT MAX(id) FROM restaurants WHERE merchant_id=:id",Map.of("id",merchant),Long.class);
    for(int day=1;day<=7;day++)jdbc.update("INSERT INTO restaurant_hours(restaurant_id,day_of_week,open_time,close_time) VALUES(:id,:day,'00:00','23:59')",Map.of("id",restaurant,"day",day));
    jdbc.update("INSERT INTO menu_categories(restaurant_id,name) VALUES(:id,'Week8 QA menu')",Map.of("id",restaurant));
    long category=jdbc.queryForObject("SELECT MAX(id) FROM menu_categories WHERE restaurant_id=:id",Map.of("id",restaurant),Long.class);
    jdbc.update("INSERT INTO menu_items(category_id,name,price,is_available) VALUES(:id,'Week8 QA dish',25000,1)",Map.of("id",category));
    long item=jdbc.queryForObject("SELECT MAX(id) FROM menu_items WHERE category_id=:id",Map.of("id",category),Long.class);
    credentials.put("restaurantId",restaurant);credentials.put("menuItemId",item);
   }
   credentials.put(role.toLowerCase(),Map.of("phone",phone,"password",password,"userId",user));
  }
  credentials.put("driverNear",credentials.get("driver"));
  String farPhone="09"+String.format("%08d",Math.abs(UUID.randomUUID().hashCode())%100000000),farPassword=UUID.randomUUID().toString();
  var farResponse=rest.postForEntity("/api/auth/register",Map.of("fullName","Scoring QA Far","phone",farPhone,"password",farPassword,"role","DRIVER","vehicleType","MOTORBIKE","licensePlate","59A1-88888"),JsonNode.class);
  if(farResponse.getStatusCode().value()!=201)throw new IllegalStateException("Far fixture registration");
  long farUser=farResponse.getBody().path("user").path("id").asLong();
  long farId=jdbc.queryForObject("SELECT id FROM drivers WHERE user_id=:u",Map.of("u",farUser),Long.class);
  long restaurant=((Number)credentials.get("restaurantId")).longValue();
  long customer=((Number)((Map<?,?>)credentials.get("customer")).get("userId")).longValue();
  for(long d:List.of(driverId,farId)){
   jdbc.update("UPDATE drivers SET status='APPROVED',is_online=0,avg_rating=:legacy WHERE id=:id",Map.of("id",d,"legacy",d==driverId?5:1));
   for(int n=0;n<10;n++){
    jdbc.update("INSERT INTO orders(code,customer_id,restaurant_id,driver_id,status,receiver_name,receiver_phone,delivery_address,delivery_lat,delivery_lng,subtotal,total_amount) VALUES(:code,:c,:r,:d,'DELIVERED','Synthetic QA','0000000000','Synthetic QA',10.775,106.705,25000,25000)",Map.of("code","SCORING-HISTORY-"+d+"-"+n,"c",customer,"r",restaurant,"d",d));
    if(n==0){
     long order=jdbc.queryForObject("SELECT MAX(id) FROM orders WHERE driver_id=:d",Map.of("d",d),Long.class);
     jdbc.update("INSERT INTO reviews(order_id,customer_id,restaurant_id,restaurant_rating,driver_rating) VALUES(:o,:c,:r,5,:rating)",Map.of("o",order,"c",customer,"r",restaurant,"rating",d==driverId?1:5));
     jdbc.update("INSERT INTO order_assignments(order_id,driver_id,status,responded_at) VALUES(:o,:d,:status,NOW())",Map.of("o",order,"d",d,"status",d==driverId?"REJECTED":"ACCEPTED"));
    }
   }
  }
  credentials.put("driverNearId",driverId);credentials.put("driver",Map.of("phone",farPhone,"password",farPassword,"userId",farUser));driverId=farId;
  credentials.put("driverId",driverId);credentials.put("baseUrl","http://127.0.0.1:18086");
  new ObjectMapper().writeValue(DATA.resolve("session.json").toFile(),credentials);
  Path stop=Path.of("../android/build/week8-prompt32/STOP_UI");Files.deleteIfExists(stop);
  Files.writeString(Path.of("../android/build/week8-prompt32/UI_READY"),"Isolated backend ready on 18086; private fixture credentials are outside evidence.");
  long deadline=System.nanoTime()+java.time.Duration.ofHours(2).toNanos();
  while(!Files.exists(stop)&&System.nanoTime()<deadline)Thread.sleep(1000);
 }
 @org.springframework.boot.test.context.TestConfiguration
 static class LoadingFixture {
  @org.springframework.context.annotation.Bean
  org.springframework.boot.web.servlet.FilterRegistrationBean<jakarta.servlet.Filter> loadingDelay(){
   jakarta.servlet.Filter filter=(request,response,chain)->{
    var http=(jakarta.servlet.http.HttpServletRequest)request;
    if(Files.exists(Path.of("../android/build/week8-prompt32/SLOW_UI")) && Set.of("POST","PUT","DELETE").contains(http.getMethod()) &&
      (http.getRequestURI().startsWith("/api/driver/profile") || http.getRequestURI().startsWith("/api/users/me"))){
      try{Thread.sleep(3000);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new jakarta.servlet.ServletException(e);}
    }
    chain.doFilter(request,response);
   };
   return new org.springframework.boot.web.servlet.FilterRegistrationBean<>(filter);
  }
 }

}
