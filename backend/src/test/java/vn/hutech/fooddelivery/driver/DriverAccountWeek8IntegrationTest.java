package vn.hutech.fooddelivery.driver;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"debug=false","logging.level.org.springframework=INFO","logging.level.org.springframework.jdbc=INFO","spring.config.import=","app.jwt.secret=week8_isolated_test_secret_at_least_32_chars","app.admin.phone=","app.admin.password=","app.fcm.project-id=","app.assignment.scheduling.enabled=false"})
@Testcontainers
class DriverAccountWeek8IntegrationTest {
 @Container @ServiceConnection static MySQLContainer<?> mysql=new MySQLContainer<>("mysql:8.4");
 static final java.nio.file.Path AVATARS = temporaryStorage();
 static java.nio.file.Path temporaryStorage(){try{return java.nio.file.Files.createTempDirectory("foodexpress-week8-avatar-");}catch(java.io.IOException e){throw new ExceptionInInitializerError(e);}}
 @org.springframework.test.context.DynamicPropertySource static void properties(org.springframework.test.context.DynamicPropertyRegistry registry){registry.add("app.avatar.storage-root",()->AVATARS.toString());}
 @Autowired TestRestTemplate rest;
 @Autowired NamedParameterJdbcTemplate jdbc;
 @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
 @Autowired vn.hutech.fooddelivery.admin.AdminDriverRepository adminDrivers;
 @Autowired DriverService drivers;
 @Autowired DriverProfileEditGuard editGuard;
 record Account(long id,String token,String phone){}
 static final java.util.concurrent.atomic.AtomicInteger PHONE_SEQUENCE=new java.util.concurrent.atomic.AtomicInteger(94000000);
 Account account(String role){
  String phone="09"+String.format("%08d",PHONE_SEQUENCE.incrementAndGet());
  Map<String,Object> body=new HashMap<>(Map.of("fullName","Week8 Test","phone",phone,"password","fixture-old-123","role",role));
  if(role.equals("DRIVER")){body.put("vehicleType","MOTORBIKE");body.put("licensePlate","59A1-12345");}
  var result=rest.postForEntity("/api/auth/register",body,JsonNode.class);
  assertEquals(HttpStatus.CREATED,result.getStatusCode(),()->"Fixture registration: "+result.getBody().path("message").asText());
  return new Account(result.getBody().path("user").path("id").asLong(),result.getBody().path("token").asText(),phone);
 }
 ResponseEntity<JsonNode> call(Account a,String path,HttpMethod method,Object body){
  var h=new HttpHeaders();h.setBearerAuth(a.token());h.setContentType(MediaType.APPLICATION_JSON);
  return rest.exchange(path,method,new HttpEntity<>(body,h),JsonNode.class);
 }
 @Test void driverCanEditOfflineAndPasswordChangesOnlyItsLogin(){
  var a=account("DRIVER");
  assertTrue(call(a,"/api/driver/profile/edit-permission",HttpMethod.GET,null).getBody().path("allowed").asBoolean());
  assertEquals(HttpStatus.OK,call(a,"/api/users/me",HttpMethod.PUT,Map.of("fullName","Updated Name","email","updated"+a.id()+"@example.test")).getStatusCode());
  assertEquals("Updated Name",call(a,"/api/driver/profile",HttpMethod.GET,null).getBody().path("fullName").asText());
  assertEquals(HttpStatus.BAD_REQUEST,call(a,"/api/users/me/password",HttpMethod.PUT,Map.of("currentPassword","wrong","newPassword","fixture-new-123")).getStatusCode());
  assertEquals(HttpStatus.NO_CONTENT,call(a,"/api/users/me/password",HttpMethod.PUT,Map.of("currentPassword","fixture-old-123","newPassword","fixture-new-123")).getStatusCode());
  assertEquals(HttpStatus.OK,rest.postForEntity("/api/auth/login",Map.of("identifier",a.phone(),"password","fixture-new-123"),JsonNode.class).getStatusCode());
  assertEquals(HttpStatus.UNAUTHORIZED,rest.postForEntity("/api/auth/login",Map.of("identifier",a.phone(),"password","fixture-old-123"),JsonNode.class).getStatusCode());
 }
 @Test void onlineDriverCannotChangeAccountOrVehicle(){
  var a=account("DRIVER");jdbc.update("UPDATE drivers SET status='APPROVED', is_online=1 WHERE user_id=:id",Map.of("id",a.id()));
  assertEquals(HttpStatus.CONFLICT,call(a,"/api/driver/profile/edit-permission",HttpMethod.GET,null).getStatusCode());
  assertEquals(HttpStatus.CONFLICT,call(a,"/api/users/me",HttpMethod.PUT,Map.of("fullName","Forbidden Name")).getStatusCode());
  assertEquals(HttpStatus.CONFLICT,call(a,"/api/users/me/password",HttpMethod.PUT,Map.of("currentPassword","fixture-old-123","newPassword","fixture-new-123")).getStatusCode());
  assertEquals(HttpStatus.CONFLICT,call(a,"/api/driver/profile",HttpMethod.PUT,Map.of("vehicleType","CAR","licensePlate","51A-12345")).getStatusCode());
  assertEquals("Week8 Test",call(a,"/api/driver/profile",HttpMethod.GET,null).getBody().path("fullName").asText());
 }
 @Test void approvedChangesReenterPendingButNoopDoesNot(){
  var a=account("DRIVER");jdbc.update("UPDATE drivers SET status='APPROVED' WHERE user_id=:id",Map.of("id",a.id()));
  var noop=call(a,"/api/driver/profile",HttpMethod.PUT,Map.of("vehicleType","MOTORBIKE","licensePlate","59A1-12345"));
  assertEquals(HttpStatus.OK,noop.getStatusCode());assertEquals("APPROVED",noop.getBody().path("status").asText());
  var changed=call(a,"/api/driver/profile",HttpMethod.PUT,Map.of("vehicleType","CAR","licensePlate","51A-12345"));
  assertEquals(HttpStatus.OK,changed.getStatusCode());assertEquals("PENDING",changed.getBody().path("status").asText());assertFalse(changed.getBody().path("isOnline").asBoolean());
 }
 @Test void rejectedCanResubmitButSuspendedCannot(){
  var a=account("DRIVER");jdbc.update("UPDATE drivers SET status='REJECTED' WHERE user_id=:id",Map.of("id",a.id()));
  assertEquals("PENDING",call(a,"/api/driver/profile",HttpMethod.PUT,Map.of("vehicleType","CAR","licensePlate","51A-12345")).getBody().path("status").asText());
  jdbc.update("UPDATE drivers SET status='SUSPENDED' WHERE user_id=:id",Map.of("id",a.id()));
  assertEquals(HttpStatus.FORBIDDEN,call(a,"/api/driver/profile",HttpMethod.PUT,Map.of("vehicleType","MOTORBIKE","licensePlate","59A1-99999")).getStatusCode());
 }
 @Test void customerIsNotSubjectToDriverGuardAndMissingStatsStayNull(){
  var customer=account("CUSTOMER");
  assertEquals(HttpStatus.OK,call(customer,"/api/users/me",HttpMethod.PUT,Map.of("fullName","Customer Updated")).getStatusCode());
  var driver=account("DRIVER");var stats=call(driver,"/api/driver/profile/performance",HttpMethod.GET,null);
  assertEquals(HttpStatus.OK,stats.getStatusCode());assertEquals(0,stats.getBody().path("deliveredCount").asLong());assertTrue(stats.getBody().path("averageRating").isNull());assertTrue(stats.getBody().path("acceptanceRate").isNull());
  assertEquals(HttpStatus.BAD_REQUEST,call(driver,"/api/driver/profile",HttpMethod.PUT,Map.of("vehicleType","BICYCLE")).getStatusCode());
 }
 long order(Account customer,Account driver,String status) {
  long restaurant=jdbc.queryForObject("SELECT MIN(id) FROM restaurants",Map.of(),Long.class);
  String code="W8"+UUID.randomUUID().toString().replace("-","").substring(0,12);
  var args=new org.springframework.jdbc.core.namedparam.MapSqlParameterSource().addValue("code",code).addValue("customer",customer.id()).addValue("user",driver.id()).addValue("restaurant",restaurant).addValue("status",status);
  jdbc.update("INSERT INTO orders(code,customer_id,restaurant_id,driver_id,status,receiver_name,receiver_phone,delivery_address,delivery_lat,delivery_lng,subtotal,total_amount) SELECT :code,:customer,:restaurant,id,:status,'Fixture receiver','0000000000','Fixture address',10.7,106.7,10000,10000 FROM drivers WHERE user_id=:user",args);
  return jdbc.queryForObject("SELECT id FROM orders WHERE code=:code",Map.of("code",code),Long.class);
 }
 @Test void activeOrderAndUnresolvedOfferBlockEveryAccountWrite(){
  var customer=account("CUSTOMER");var driver=account("DRIVER");long orderId=order(customer,driver,"PLACED");
  assertEquals(HttpStatus.CONFLICT,call(driver,"/api/users/me",HttpMethod.PUT,Map.of("fullName","Blocked")).getStatusCode());
  jdbc.update("UPDATE orders SET driver_id=NULL WHERE id=:id",Map.of("id",orderId));
  jdbc.update("INSERT INTO order_assignments(order_id,driver_id,status,expires_at) SELECT :order,id,'OFFERED',DATE_ADD(NOW(), INTERVAL 30 SECOND) FROM drivers WHERE user_id=:user",Map.of("order",orderId,"user",driver.id()));
  assertEquals(HttpStatus.CONFLICT,call(driver,"/api/users/me/password",HttpMethod.PUT,Map.of("currentPassword","fixture-old-123","newPassword","fixture-new-123")).getStatusCode());
  assertEquals(HttpStatus.CONFLICT,call(driver,"/api/driver/profile",HttpMethod.PUT,Map.of("vehicleType","CAR","licensePlate","51A-88888")).getStatusCode());
 }
 @Test void statisticsUseDeliveredDriverRatingsAndOnlyExplicitDecisions(){
  var customer=account("CUSTOMER");var driver=account("DRIVER");long orderId=order(customer,driver,"DELIVERED");
  jdbc.update("INSERT INTO reviews(order_id,customer_id,restaurant_id,restaurant_rating,driver_rating) SELECT id,customer_id,restaurant_id,1,5 FROM orders WHERE id=:id",Map.of("id",orderId));
  for(String status:List.of("ACCEPTED","REJECTED","EXPIRED","CANCELLED"))jdbc.update("INSERT INTO order_assignments(order_id,driver_id,status,responded_at) SELECT :order,id,:status,NOW() FROM drivers WHERE user_id=:user",Map.of("order",orderId,"user",driver.id(),"status",status));
  var stats=call(driver,"/api/driver/profile/performance",HttpMethod.GET,null).getBody();
  assertEquals(1,stats.path("deliveredCount").asLong());assertEquals(5,stats.path("averageRating").asDouble());assertEquals(0.5,stats.path("acceptanceRate").asDouble());
 }
 @Test void duplicateEmailAndUnicodeOverflowAreRejected(){
  var first=account("DRIVER");var second=account("CUSTOMER");String email="unique"+first.id()+"@example.test";
  assertEquals(HttpStatus.OK,call(first,"/api/users/me",HttpMethod.PUT,Map.of("fullName","One","email",email)).getStatusCode());
  assertEquals(HttpStatus.CONFLICT,call(second,"/api/users/me",HttpMethod.PUT,Map.of("fullName","Two","email",email)).getStatusCode());
  assertEquals(HttpStatus.BAD_REQUEST,call(first,"/api/users/me",HttpMethod.PUT,Map.of("fullName","One","email","invalid@ ")).getStatusCode());
  assertEquals(HttpStatus.BAD_REQUEST,call(first,"/api/users/me/password",HttpMethod.PUT,Map.of("currentPassword","fixture-old-123","newPassword","\u754c".repeat(30))).getStatusCode());
 }

 ResponseEntity<JsonNode> upload(Account account,byte[] bytes,String name){
  var h=new HttpHeaders();h.setBearerAuth(account.token());h.setContentType(MediaType.MULTIPART_FORM_DATA);
  var body=new org.springframework.util.LinkedMultiValueMap<String,Object>();
  body.add("file",new org.springframework.core.io.ByteArrayResource(bytes){@Override public String getFilename(){return name;}});
  return rest.exchange("/api/driver/profile/avatar",HttpMethod.POST,new HttpEntity<>(body,h),JsonNode.class);
 }
 @Test void avatarRoundTripOwnerDeleteAndPersistence()throws Exception{
  var owner=account("DRIVER");var other=account("DRIVER");
  var image=new java.awt.image.BufferedImage(800,600,java.awt.image.BufferedImage.TYPE_INT_RGB);
  var bytes=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(image,"png",bytes);
  var result=upload(owner,bytes.toByteArray(),"fixture.png");assertEquals(HttpStatus.OK,result.getStatusCode());
  String url=result.getBody().path("avatarUrl").asText();String id=url.substring(url.lastIndexOf('/')+1);
  var decoded=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(new vn.hutech.fooddelivery.driver.avatar.LocalAvatarStorage(AVATARS.toString()).read(id)));
  assertEquals(512,decoded.getWidth());assertEquals(512,decoded.getHeight());
  assertEquals(HttpStatus.NOT_FOUND,call(other,url,HttpMethod.GET,null).getStatusCode());
  var headers=new HttpHeaders();headers.setBearerAuth(owner.token());
  assertEquals(HttpStatus.OK,rest.exchange(url,HttpMethod.GET,new HttpEntity<>(headers),byte[].class).getStatusCode());
  assertEquals(HttpStatus.NO_CONTENT,call(owner,"/api/driver/profile/avatar",HttpMethod.DELETE,null).getStatusCode());
  assertFalse(java.nio.file.Files.exists(AVATARS.resolve(id)));
 }
 @Test void invalidAvatarAndOnlineUploadPreserveOldImage()throws Exception{
  var owner=account("DRIVER");assertEquals(HttpStatus.BAD_REQUEST,upload(owner,"not an image".getBytes(),"wrong.png").getStatusCode());
  var image=new java.awt.image.BufferedImage(16,16,java.awt.image.BufferedImage.TYPE_INT_RGB);var bytes=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(image,"png",bytes);
  var result=upload(owner,bytes.toByteArray(),"valid.png");assertEquals(HttpStatus.OK,result.getStatusCode());String url=result.getBody().path("avatarUrl").asText();
  jdbc.update("UPDATE drivers SET is_online=1 WHERE user_id=:id",Map.of("id",owner.id()));
  assertEquals(HttpStatus.CONFLICT,upload(owner,bytes.toByteArray(),"replacement.png").getStatusCode());
  assertEquals(url,call(owner,"/api/driver/profile/avatar",HttpMethod.GET,null).getBody().path("avatarUrl").asText());
  assertEquals(HttpStatus.CONFLICT,call(owner,"/api/driver/profile/avatar",HttpMethod.DELETE,null).getStatusCode());
 }

 @Test void profileWriteWaitsForDriverLockAndRechecksOnline()throws Exception {
  var driver=account("DRIVER");
  try(var executor=java.util.concurrent.Executors.newSingleThreadExecutor()){
   var waiting=new java.util.concurrent.atomic.AtomicReference<java.util.concurrent.Future<ResponseEntity<JsonNode>>>();
   new org.springframework.transaction.support.TransactionTemplate(transactions).executeWithoutResult(tx->{
    jdbc.queryForObject("SELECT id FROM drivers WHERE user_id=:id FOR UPDATE",Map.of("id",driver.id()),Long.class);
    waiting.set(executor.submit(()->call(driver,"/api/users/me",HttpMethod.PUT,Map.of("fullName","Race mutation"))));
    try{Thread.sleep(250);}catch(InterruptedException e){throw new RuntimeException(e);}
    assertFalse(waiting.get().isDone(),"Profile write must wait for the Driver lock");
    jdbc.update("UPDATE drivers SET status='APPROVED',is_online=1 WHERE user_id=:id",Map.of("id",driver.id()));
   });
   assertEquals(HttpStatus.CONFLICT,waiting.get().get(10,java.util.concurrent.TimeUnit.SECONDS).getStatusCode());
  }
 }

 @Test void staleAdminDecisionCannotApproveDifferentVehicle(){
  var driver=account("DRIVER");
  long id=jdbc.queryForObject("SELECT id FROM drivers WHERE user_id=:id",Map.of("id",driver.id()),Long.class);
  var seen=adminDrivers.findById(id).orElseThrow();
  assertEquals(HttpStatus.OK,call(driver,"/api/driver/profile",HttpMethod.PUT,Map.of("vehicleType","CAR","licensePlate","51A-77777")).getStatusCode());
  assertEquals(0,adminDrivers.updateStatusIfUnchanged(id,"APPROVED",seen));
  assertEquals("PENDING",adminDrivers.findById(id).orElseThrow().status());
 }

 @Test void onlineWaitsForVehicleWriteAndCannotBypassReapproval()throws Exception {
  var driver=account("DRIVER");
  jdbc.update("UPDATE drivers SET status='APPROVED' WHERE user_id=:id",Map.of("id",driver.id()));
  assertEquals(HttpStatus.CREATED,call(driver,"/api/driver/location",HttpMethod.POST,Map.of("lat",10.77,"lng",106.7)).getStatusCode());
  try(var executor=java.util.concurrent.Executors.newSingleThreadExecutor()){
   var waiting=new java.util.concurrent.atomic.AtomicReference<java.util.concurrent.Future<ResponseEntity<JsonNode>>>();
   var transaction=new org.springframework.transaction.support.TransactionTemplate(transactions);
   transaction.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   transaction.executeWithoutResult(tx->{
    editGuard.lockIfDriver(driver.id());
    waiting.set(executor.submit(()->call(driver,"/api/driver/status",HttpMethod.PATCH,Map.of("isOnline",true))));
    try{Thread.sleep(250);}catch(InterruptedException e){throw new RuntimeException(e);}
    assertFalse(waiting.get().isDone(),"Online must wait for the profile transaction");
    drivers.updateProfile(driver.id(),new vn.hutech.fooddelivery.driver.dto.UpdateDriverProfileRequest("CAR","51A-55555"));
   });
   assertEquals(HttpStatus.FORBIDDEN,waiting.get().get(10,java.util.concurrent.TimeUnit.SECONDS).getStatusCode());
   var profile=call(driver,"/api/driver/profile",HttpMethod.GET,null).getBody();
   assertEquals("PENDING",profile.path("status").asText());assertFalse(profile.path("isOnline").asBoolean());
  }
 }

 @Test void oversizedAndDangerousDimensionsAreRejectedBeforeDecode()throws Exception {
  var owner=account("DRIVER");
  assertEquals(HttpStatus.PAYLOAD_TOO_LARGE,upload(owner,new byte[5*1024*1024+1],"oversized.png").getStatusCode());
  var image=new java.awt.image.BufferedImage(1,1,java.awt.image.BufferedImage.TYPE_INT_RGB);
  var out=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(image,"png",out);
  byte[] bytes=out.toByteArray();
  java.nio.ByteBuffer.wrap(bytes,16,8).putInt(100000).putInt(100000);
  var crc=new java.util.zip.CRC32();crc.update(bytes,12,17);java.nio.ByteBuffer.wrap(bytes,29,4).putInt((int)crc.getValue());
  assertEquals(HttpStatus.BAD_REQUEST,upload(owner,bytes,"huge.png").getStatusCode());
 }

 @Test void realWebPContentCanBeUploadedRegardlessOfFilename()throws Exception {
  try(var input=getClass().getResourceAsStream("/week8-avatar.webp")){
   assertNotNull(input);
   assertEquals(HttpStatus.OK,upload(account("DRIVER"),input.readAllBytes(),"untrusted-name.bin").getStatusCode());
  }
 }

 @Test void avatarSurvivesBackendApplicationContextRestart()throws Exception {
  var owner=account("DRIVER");
  byte[] source;
  try(var input=getClass().getResourceAsStream("/week8-avatar.webp")){source=input.readAllBytes();}
  String url=upload(owner,source,"fixture.webp").getBody().path("avatarUrl").asText();
  byte[] expected=null;
  for(int boot=0;boot<2;boot++){
   try(var app=new org.springframework.boot.builder.SpringApplicationBuilder(vn.hutech.fooddelivery.FoodDeliveryApplication.class).run(
    "--server.port=0","--spring.config.import=","--debug=false","--logging.level.root=WARN",
    "--spring.datasource.url="+mysql.getJdbcUrl(),"--spring.datasource.username="+mysql.getUsername(),"--spring.datasource.password="+mysql.getPassword(),
    "--spring.flyway.enabled=false","--app.jwt.secret=week8_isolated_test_secret_at_least_32_chars",
    "--app.admin.phone=","--app.admin.password=","--app.fcm.project-id=","--app.ai-service-url=http://127.0.0.1:1",
    "--app.assignment.scheduling.enabled=false","--app.avatar.storage-root="+AVATARS)){
    int port=((org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext)app).getWebServer().getPort();
    var headers=new HttpHeaders();headers.setBearerAuth(owner.token());
    var result=new TestRestTemplate().exchange("http://127.0.0.1:"+port+url,HttpMethod.GET,new HttpEntity<>(headers),byte[].class);
    assertEquals(HttpStatus.OK,result.getStatusCode());
    if(expected==null)expected=result.getBody();else assertArrayEquals(expected,result.getBody());
   }
  }
 }

}
