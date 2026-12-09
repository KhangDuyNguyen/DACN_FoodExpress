package vn.hutech.fooddelivery.driver.avatar;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.*;
import vn.hutech.fooddelivery.security.AuthUser;
import vn.hutech.fooddelivery.common.NotFoundException;
import java.io.IOException;
import java.util.Map;
@RestController
@RequestMapping("/api/driver/profile/avatar")
public class DriverAvatarController {
 private final LocalAvatarStorage storage;private final DriverAvatarService service;
 public DriverAvatarController(LocalAvatarStorage storage,DriverAvatarService service){this.storage=storage;this.service=service;}
 @GetMapping public Map<String,String> current(@AuthenticationPrincipal AuthUser user){var url=service.current(user.id());return url==null?Map.of():Map.of("avatarUrl",url);}
 @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
 public Map<String,String> upload(@AuthenticationPrincipal AuthUser user,@RequestPart("file") MultipartFile file)throws IOException{
  return service.replace(user.id(),storage.save(file));
 }
 @DeleteMapping public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthUser user){service.replace(user.id(),null);return ResponseEntity.noContent().build();}
 @GetMapping("/{id}") public ResponseEntity<byte[]> read(@AuthenticationPrincipal AuthUser user,@PathVariable String id)throws IOException{
  if(!(DriverAvatarService.PREFIX+id).equals(service.current(user.id())))throw new NotFoundException("Không tìm thấy ảnh đại diện");
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_JPEG).body(storage.read(id));
 }
}
