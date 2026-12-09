package vn.hutech.fooddelivery.driver.performance;
import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.util.*;
@Repository
public class DriverPerformanceRepository {
 private final NamedParameterJdbcTemplate jdbc;
 public DriverPerformanceRepository(NamedParameterJdbcTemplate jdbc){this.jdbc=jdbc;}
 public Performance forUser(long userId){
  var ids=jdbc.queryForList("SELECT id FROM drivers WHERE user_id=:id",Map.of("id",userId),Long.class);
  if(ids.isEmpty())throw new vn.hutech.fooddelivery.common.NotFoundException("Không tìm thấy tài xế");
  return load(ids).get(ids.getFirst());
 }
 public record Performance(long deliveredCount,long acceptedCount,long rejectedCount,long ratingCount,Double averageRating,Double acceptanceRate){}
 @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
 public Map<Long,Performance> load(Collection<Long> ids){
  if(ids.isEmpty()) return Map.of();
  Map<Long,Performance> result=new HashMap<>(); ids.forEach(id->result.put(id,new Performance(0,0,0,0,null,null)));
  var args=Map.of("ids",ids);
  jdbc.query("SELECT o.driver_id, COUNT(*) delivered, COUNT(r.driver_rating) ratings, AVG(r.driver_rating) rating FROM orders o LEFT JOIN reviews r ON r.order_id=o.id AND r.driver_rating BETWEEN 1 AND 5 WHERE o.driver_id IN (:ids) AND o.status='DELIVERED' GROUP BY o.driver_id",args,rs->{
   long id=rs.getLong("driver_id"); long n=rs.getLong("ratings"); result.put(id,new Performance(rs.getLong("delivered"),0,0,n,n==0?null:rs.getDouble("rating"),null));
  });
  jdbc.query("SELECT driver_id, SUM(status='ACCEPTED') a, SUM(status='REJECTED') r FROM order_assignments WHERE driver_id IN (:ids) AND status IN ('ACCEPTED','REJECTED') AND responded_at IS NOT NULL GROUP BY driver_id",args,rs->{
   long id=rs.getLong("driver_id"),a=rs.getLong("a"),r=rs.getLong("r"); var old=result.get(id); result.put(id,new Performance(old.deliveredCount(),a,r,old.ratingCount(),old.averageRating(),a+r==0?null:(double)a/(a+r)));
  }); return Map.copyOf(result);
 }
}
