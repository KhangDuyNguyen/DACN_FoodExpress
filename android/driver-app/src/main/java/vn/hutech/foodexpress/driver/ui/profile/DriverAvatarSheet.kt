package vn.hutech.foodexpress.driver.ui.profile
import android.content.ActivityNotFoundException
import android.graphics.*
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import java.io.*
import java.util.UUID

private class AvatarInputException(message: String) : Exception(message)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverAvatarSheet(hasAvatar:Boolean,enabled:Boolean,onDismiss:()->Unit,onUpload:(File)->Unit,onDelete:()->Unit){
 val context=LocalContext.current;val scope=rememberCoroutineScope()
 var image by remember{mutableStateOf<Bitmap?>(null)}
 var error by remember{mutableStateOf<String?>(null)}
 var busy by remember{mutableStateOf(false)}
 var deleting by remember{mutableStateOf(false)}
 var cameraUri by remember{mutableStateOf<Uri?>(null)}
 val receive:(Uri)->Unit={uri->scope.launch{
  busy=true;error=null
  try{image=withContext(Dispatchers.IO){
   val bytes=context.contentResolver.openInputStream(uri)?.use{input->
    val output=ByteArrayOutputStream();val buffer=ByteArray(8192);var total=0
    while(true){val n=input.read(buffer);if(n<0)break;total+=n;if(total>5*1024*1024)throw AvatarInputException("Ảnh vượt giới hạn 5 MB");output.write(buffer,0,n)};output.toByteArray()
   }?:throw AvatarInputException("Không thể mở ảnh")
   val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
   if(bounds.outWidth<1||bounds.outHeight<1||bounds.outWidth.toLong()*bounds.outHeight>40000000L||bounds.outMimeType !in setOf("image/jpeg","image/png","image/webp"))throw AvatarInputException("Chỉ hỗ trợ ảnh JPEG, PNG, WebP hợp lệ và có kích thước giải mã an toàn")
   val opts=BitmapFactory.Options().apply { inSampleSize=1 };while(maxOf(bounds.outWidth,bounds.outHeight)/opts.inSampleSize>2048)opts.inSampleSize*=2
   val decoded=BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)?:throw AvatarInputException("Ảnh không hợp lệ")
   val orientation=try{ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION,1)}catch(_:Exception){1}
   val matrix=Matrix().apply{when(orientation){2->setScale(-1f,1f);3->setRotate(180f);4->setScale(1f,-1f);5->{setRotate(90f);postScale(-1f,1f)};6->setRotate(90f);7->{setRotate(270f);postScale(-1f,1f)};8->setRotate(270f)}}
   Bitmap.createBitmap(decoded,0,0,decoded.width,decoded.height,matrix,true)
  }}catch(e:CancellationException){throw e}catch(e:AvatarInputException){error=e.message}catch(_:Exception){error="Không thể đọc ảnh. Vui lòng chọn ảnh khác."}finally{busy=false}
 }}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){it?.let(receive)}
 val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()){success->if(success)cameraUri?.let(receive)}
 ModalBottomSheet(onDismissRequest={if(!busy)onDismiss()}){
  Column(Modifier.fillMaxWidth().heightIn(max=700.dp).verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   Text(if(image==null)"Đổi ảnh đại diện"else"Xem trước và căn chỉnh ảnh",style=MaterialTheme.typography.titleLarge)
   error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
   if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
   val current=image
   if(current==null){
    OutlinedButton(onClick={try{val folder=File(context.cacheDir,"avatars").apply{mkdirs()};val file=File(folder,"camera-${UUID.randomUUID()}.jpg");cameraUri=FileProvider.getUriForFile(context,"${context.packageName}.avatar.files",file);camera.launch(cameraUri!!)}catch(_:ActivityNotFoundException){error="Camera không khả dụng."}catch(_:SecurityException){error="Không thể truy cập camera. Vui lòng kiểm tra quyền ứng dụng."}catch(_:Exception){error="Không thể mở camera. Vui lòng chọn ảnh từ thư viện."}},enabled=enabled&&!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Chụp ảnh")}
    OutlinedButton(onClick={picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))},enabled=enabled&&!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Chọn ảnh từ thư viện")}
    OutlinedButton(onClick={deleting=true},enabled=enabled&&hasAvatar&&!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Xóa ảnh hiện tại")}
    if(!hasAvatar)Text("Bạn chưa có ảnh đại diện đã lưu.",style=MaterialTheme.typography.bodyMedium)
   }else{
    AvatarCrop(current,enabled&&!busy){file->onDismiss();onUpload(file)}
    TextButton(onClick={image=null},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Chọn ảnh khác")}
   }
   TextButton(onClick=onDismiss,enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Hủy")}
   Spacer(Modifier.height(16.dp))
  }
 }
 if(deleting)AlertDialog(onDismissRequest={deleting=false},title={Text("Xóa ảnh đại diện?")},text={Text("Ảnh đại diện sẽ được xóa và khôi phục về ảnh mặc định.")},confirmButton={TextButton({deleting=false;onDismiss();onDelete()}){Text("Xóa")}},dismissButton={TextButton({deleting=false}){Text("Hủy")}})
}
@Composable private fun AvatarCrop(bitmap:Bitmap,enabled:Boolean,onUse:(File)->Unit){
 val context=LocalContext.current
 var zoom by remember(bitmap){mutableFloatStateOf(1f)};var pan by remember(bitmap){mutableStateOf(Offset.Zero)};var width by remember{mutableFloatStateOf(1f)}
 var error by remember{mutableStateOf<String?>(null)}
 Box(Modifier.fillMaxWidth().aspectRatio(1f).clipToBounds().background(androidx.compose.ui.graphics.Color.DarkGray).onSizeChanged{width=it.width.toFloat()}.pointerInput(bitmap){detectTransformGestures{_,delta,scale,_->
  zoom=(zoom*scale).coerceIn(1f,4f);val actual=width/minOf(bitmap.width,bitmap.height)*zoom
  val maxX=((bitmap.width*actual-width)/2).coerceAtLeast(0f);val maxY=((bitmap.height*actual-width)/2).coerceAtLeast(0f)
  pan=Offset((pan.x+delta.x).coerceIn(-maxX,maxX),(pan.y+delta.y).coerceIn(-maxY,maxY))
 }}){
  Image(bitmap.asImageBitmap(),"Vùng ảnh đại diện vuông 1:1",contentScale=ContentScale.Crop,modifier=Modifier.fillMaxSize().graphicsLayer{scaleX=zoom;scaleY=zoom;translationX=pan.x;translationY=pan.y})
  Box(Modifier.fillMaxSize().border(2.dp,androidx.compose.ui.graphics.Color.White))
 }
 Text("Khung vuông 1:1. Kéo để căn chỉnh, chụm hai ngón để phóng to.",style=MaterialTheme.typography.bodyMedium)
 error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
 Button(onClick={try{
  val side=minOf(bitmap.width,bitmap.height)/zoom;val scale=width/minOf(bitmap.width,bitmap.height)*zoom
  val cx=(bitmap.width/2f-pan.x/scale).coerceIn(side/2,bitmap.width-side/2);val cy=(bitmap.height/2f-pan.y/scale).coerceIn(side/2,bitmap.height-side/2)
  val rect=Rect((cx-side/2).toInt(),(cy-side/2).toInt(),(cx+side/2).toInt().coerceAtMost(bitmap.width),(cy+side/2).toInt().coerceAtMost(bitmap.height))
  val out=minOf(512,rect.width(),rect.height());val cropped=Bitmap.createBitmap(out,out,Bitmap.Config.ARGB_8888)
  Canvas(cropped).apply{drawColor(Color.WHITE);drawBitmap(bitmap,rect,Rect(0,0,out,out),Paint(Paint.FILTER_BITMAP_FLAG))}
  val folder=File(context.cacheDir,"avatars").apply{mkdirs()};val file=File(folder,"upload-${UUID.randomUUID()}.jpg")
  file.outputStream().use{cropped.compress(Bitmap.CompressFormat.JPEG,90,it)};cropped.recycle();onUse(file)
 }catch(_:Exception){error="Không thể chuẩn bị ảnh. Vui lòng chọn lại."}},enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Sử dụng ảnh")}
}
