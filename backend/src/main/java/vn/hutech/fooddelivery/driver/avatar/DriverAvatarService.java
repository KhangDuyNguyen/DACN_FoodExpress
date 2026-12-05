package vn.hutech.fooddelivery.driver.avatar;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.*;
import org.springframework.jdbc.core.namedparam.*;
import vn.hutech.fooddelivery.driver.DriverProfileEditGuard;
import vn.hutech.fooddelivery.common.NotFoundException;
import java.util.*;
import java.io.IOException;
@Service
public class DriverAvatarService {
 public static final String PREFIX="/api/driver/profile/avatar/";
 private final vn.hutech.fooddelivery.user.UserRepository users; private final DriverProfileEditGuard guard;private final LocalAvatarStorage storage;
 public DriverAvatarService(vn.hutech.fooddelivery.user.UserRepository users,DriverProfileEditGuard guard,LocalAvatarStorage storage){this.users=users;this.guard=guard;this.storage=storage;}
 public String current(long userId){return users.findById(userId).orElseThrow(()->new NotFoundException("Không tìm thấy tài khoản")).avatarUrl();}
 @Transactional(isolation=Isolation.READ_COMMITTED)
 public Map<String,String> replace(long userId,String assetId){
  try{guard.lockIfDriver(userId);}catch(RuntimeException error){if(assetId!=null)quietRemove(assetId);throw error;}
  String old=current(userId),url=assetId==null?null:PREFIX+assetId;
  // Register rollback cleanup before writing SQL, including failures at transaction commit.
  TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
   @Override public void afterCompletion(int status){
    if(status==STATUS_COMMITTED){if(old!=null&&old.startsWith(PREFIX))quietRemove(old.substring(PREFIX.length()));}
    else if(assetId!=null)quietRemove(assetId);
   }
  });
  users.updateAvatarUrl(userId,url);
  return url==null?Map.of():Map.of("avatarUrl",url);
 }
 private void quietRemove(String id){try{storage.remove(id);}catch(IOException|RuntimeException ignored){/* Orphan is safer than losing a committed avatar; cleanup is documented. */}}
}
