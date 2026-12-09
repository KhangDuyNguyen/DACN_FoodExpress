package vn.hutech.fooddelivery.driver.avatar;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import vn.hutech.fooddelivery.common.BadRequestException;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
@Component
public class LocalAvatarStorage {
 private final Path root;
 public LocalAvatarStorage(@Value("${app.avatar.storage-root:}") String configured){
  root=configured.isBlank()?null:Path.of(configured).toAbsolutePath().normalize();
 }
 private Path path(String id){
  if(root==null)throw new IllegalStateException("Chưa cấu hình thư mục ảnh đại diện");
  if(!id.matches("[a-f0-9]{32}\\.jpg"))throw new BadRequestException("Ảnh đại diện không hợp lệ");
  var p=root.resolve(id).normalize();if(!p.getParent().equals(root))throw new BadRequestException("Đường dẫn ảnh không hợp lệ");return p;
 }
 public String save(MultipartFile file) throws IOException {
  if(file.isEmpty()||file.getSize()>5L*1024*1024)throw new BadRequestException("Ảnh phải có dung lượng không quá 5 MB");
  BufferedImage decoded;
  try(var input=ImageIO.createImageInputStream(file.getInputStream())){
   var readers=ImageIO.getImageReaders(input);if(!readers.hasNext())throw new BadRequestException("Chỉ hỗ trợ ảnh JPEG, PNG hoặc WebP hợp lệ");
   var reader=readers.next();
   try{
    String type=reader.getFormatName().toLowerCase(Locale.ROOT);
    if(!Set.of("jpeg","jpg","png","webp").contains(type))throw new BadRequestException("Chỉ hỗ trợ JPEG, PNG hoặc WebP");
    reader.setInput(input,true,true);int w=reader.getWidth(0),h=reader.getHeight(0);
    if(w<1||h<1||(long)w*h>40000000L)throw new BadRequestException("Kích thước ảnh giải mã quá lớn");
    var param=reader.getDefaultReadParam();int sample=Math.max(1,Math.max(w,h)/1024);param.setSourceSubsampling(sample,sample,0,0);
    decoded=reader.read(0,param);
   }finally{reader.dispose();}
  }catch(javax.imageio.IIOException e){throw new BadRequestException("Nội dung ảnh không hợp lệ");}
  if(decoded==null)throw new BadRequestException("Không thể đọc ảnh");
  int side=Math.min(decoded.getWidth(),decoded.getHeight()),out=Math.min(512,side);
  var image=new BufferedImage(out,out,BufferedImage.TYPE_INT_RGB);var g=image.createGraphics();
  try{g.setColor(Color.WHITE);g.fillRect(0,0,out,out);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
   int x=(decoded.getWidth()-side)/2,y=(decoded.getHeight()-side)/2;g.drawImage(decoded,0,0,out,out,x,y,x+side,y+side,null);
  }finally{g.dispose();decoded.flush();}
  String id=UUID.randomUUID().toString().replace("-","")+".jpg";Path target=path(id);
  Files.createDirectories(root);
  // Random names and CREATE_NEW prevent an existing file from being overwritten.
  try(var stream=Files.newOutputStream(target,StandardOpenOption.CREATE_NEW)){if(!ImageIO.write(image,"jpeg",stream))throw new IOException("JPEG encoder unavailable");}
  catch(IOException e){Files.deleteIfExists(target);throw e;}finally{image.flush();}
  return id;
 }
 public byte[] read(String id) throws IOException {return Files.readAllBytes(path(id));}
 public void remove(String id) throws IOException {Files.deleteIfExists(path(id));}
}
