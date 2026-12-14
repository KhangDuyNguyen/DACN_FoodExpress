package vn.hutech.foodexpress.driver.ui.profile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import vn.hutech.foodexpress.driver.R
import java.io.File
import vn.hutech.foodexpress.driver.ui.report.ReportPullToRefresh

private val Brand=Color(0xFFD71920)
private val Ink=Color(0xFF202124)
private val Muted=Color(0xFF59636E)
private val Page=Color(0xFFF3F4F6)
@Composable private fun ProfileIcon(id:Int,label:String,tint:Color=Brand){Icon(painterResource(id),label,tint=tint,modifier=Modifier.size(24.dp))}
@Composable private fun Group(title:String,content:@Composable ColumnScope.()->Unit){
 Surface(color=Color.White,shape=RoundedCornerShape(16.dp),shadowElevation=2.dp,modifier=Modifier.fillMaxWidth()){
  Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
    ProfileIcon(when {title.startsWith("Hiệu")->R.drawable.ic_profile_chart;title.contains("phương tiện")->R.drawable.ic_profile_car;title.contains("bảo mật")->R.drawable.ic_profile_lock;else->R.drawable.ic_profile_person},title)
    Text(title,color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold)
   };content()
  }
 }
}
@Composable private fun Info(label:String,value:String){
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
  ProfileIcon(when {
   label.startsWith("Họ") -> R.drawable.ic_profile_person
   label.startsWith("Email") -> R.drawable.ic_profile_email
   label.startsWith("Số điện") -> R.drawable.ic_profile_phone
   label.startsWith("Trạng thái") -> R.drawable.ic_profile_check
   label.startsWith("Biển") -> R.drawable.ic_profile_plate
   label.startsWith("Loại") -> if(value=="Ô tô") R.drawable.ic_profile_car else R.drawable.ic_profile_motorbike
   else -> R.drawable.ic_profile_person
  },label)
  Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
   Text(label,color=Muted,fontSize=14.sp,fontWeight=FontWeight.Medium)
   Text(value,color=Ink,fontSize=16.sp,fontWeight=FontWeight.Medium,lineHeight=24.sp,modifier=Modifier.fillMaxWidth())
  }
 }
}
@Composable private fun Primary(text:String,enabled:Boolean=true,action:()->Unit){Button(action,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(12.dp),colors=ButtonDefaults.buttonColors(containerColor=Brand)){ProfileIcon(if(text.startsWith("Gửi"))R.drawable.ic_profile_send else if(text.startsWith("Lưu"))R.drawable.ic_profile_check else R.drawable.ic_profile_lock,text,Color.White);Spacer(Modifier.width(10.dp));Text(text,fontSize=16.sp,fontWeight=FontWeight.SemiBold)}}
@Composable private fun EditAction(text:String,enabled:Boolean,action:()->Unit){OutlinedButton(action,enabled=enabled,colors=ButtonDefaults.outlinedButtonColors(containerColor=Color(0xFFFFEBEE),disabledContainerColor=Color(0xFFE5E7EB)),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(12.dp)){ProfileIcon(if(text.contains("phương tiện"))R.drawable.ic_profile_car else R.drawable.ic_profile_edit,nullLabel(),if(enabled)Brand else Muted);Spacer(Modifier.width(8.dp));Text(text,color=if(enabled)Brand else Muted,fontSize=15.sp)}}
private fun nullLabel()="Chỉnh sửa"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverProfileScreen(
 state:DriverProfileUiState,onRetry:()->Unit,onEdit:()->Unit,onCancel:()->Unit,
 onVehicle:(String)->Unit,onPlate:(String)->Unit,onSave:()->Unit,onHome:()->Unit,onLogout:()->Unit,
 onPersonal:(String,String)->Unit,onPassword:(String,String)->Unit,onUpload:(File)->Unit,onDeleteAvatar:()->Unit,
 bottomBar:@Composable ()->Unit={},editBlockReason:String?=null,verificationRequired:Boolean=true,viewOnly:Boolean=false,onAccountUpdated:()->Unit={},onFieldEdited:(String)->Unit={},
 avatarState:DriverAvatarState=DriverAvatarState(bytes=state.avatar),
){
 MaterialTheme(typography=MaterialTheme.typography.copy(
  bodyLarge=MaterialTheme.typography.bodyLarge.copy(fontFamily=FontFamily.SansSerif,fontSize=16.sp,lineHeight=24.sp,fontWeight=FontWeight.Medium),
  bodyMedium=MaterialTheme.typography.bodyMedium.copy(fontSize=15.sp,lineHeight=22.sp,fontWeight=FontWeight.Medium),
  bodySmall=MaterialTheme.typography.bodySmall.copy(fontSize=13.sp,lineHeight=18.sp,fontWeight=FontWeight.Medium)
 )){
 val context=LocalContext.current
 var mode by remember{mutableStateOf("")}
 var name by remember(state.profile?.fullName){mutableStateOf(state.profile?.fullName.orEmpty())}
 var email by remember(state.profile?.email){mutableStateOf(state.profile?.email.orEmpty())}
 var old by remember{mutableStateOf("")};var password by remember{mutableStateOf("")};var confirm by remember{mutableStateOf("")}
 var localError by remember{mutableStateOf<String?>(null)}
 var confirmVehicle by remember{mutableStateOf(false)}
 var avatarSheet by remember{mutableStateOf(false)}
 val reason=editBlockReason?:state.editReason.takeIf{!state.editAllowed}
 val refreshing=state.loading || (state.profile!=null && state.performance==null && state.message==null)
 val editable=state.editAllowed&&reason==null&&!state.saving&&!refreshing
 val profile=state.profile
 val bitmap=rememberDriverAvatar(avatarState)
 BackHandler(mode.isNotEmpty()&&!state.saving){mode="";old="";password="";confirm="";localError=null;onCancel()}
 LaunchedEffect(state.passwordChanged){if(state.passwordChanged){old="";password="";confirm="";Toast.makeText(context,"Đổi mật khẩu thành công. Vui lòng đăng nhập lại.",Toast.LENGTH_LONG).show();onLogout()}}
 LaunchedEffect(state.accountRevision){if(state.accountRevision>0)onAccountUpdated()}
 LaunchedEffect(state.saved){if(state.saved){mode="";localError=null}}
 val scroll=rememberScrollState()
 Scaffold(containerColor=Page,topBar={
  Surface(modifier=Modifier.statusBarsPadding(),color=Brand,contentColor=Color.White){Row(Modifier.fillMaxWidth().heightIn(min=56.dp),verticalAlignment=Alignment.CenterVertically){
   IconButton(onClick={if(mode.isEmpty())onHome()else{mode="";old="";password="";confirm="";localError=null;onCancel()}},enabled=!state.saving){Icon(painterResource(R.drawable.ic_profile_back),"Quay lại",tint=Color.White)}
   Text(when(mode){"personal"->"Chỉnh sửa thông tin";"password"->"Đổi mật khẩu";"vehicle"->"Đổi phương tiện";else->"Hồ sơ tài xế"},fontSize=20.sp,fontWeight=FontWeight.Bold)
  }}
 },bottomBar={if(mode.isEmpty())Column(Modifier.navigationBarsPadding()){bottomBar()}}){padding->
 Box(Modifier.fillMaxSize().padding(padding)){
 ReportPullToRefresh(refreshing,mode.isEmpty()&&!state.saving&&!avatarSheet,{scroll.value==0},{if(!refreshing&&!state.saving)onRetry()}){
 Column(Modifier.fillMaxSize().drawBehind { drawCircle(Color(0xFFE9E6ED),size.width,Offset(size.width,size.height+size.width*.7f)) }.imePadding().verticalScroll(scroll)){
  if(mode.isEmpty()){
   Box(Modifier.fillMaxWidth().clipToBounds().background(Color(0xFFFFF6F7)).drawBehind {
    drawCircle(Color(0xFFFFE6EC),size.width*.65f,Offset(size.width*1.05f,size.height*1.6f))
    drawCircle(Color(0xFFFFEFF2),size.width*.5f,Offset(size.width*.15f,size.height*1.5f))
   }){
   Icon(painterResource(R.drawable.ic_profile_motorbike),null,tint=Brand.copy(alpha=.1f),modifier=Modifier.align(Alignment.BottomEnd).padding(12.dp).size(64.dp))
   Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(18.dp)){
    Box(Modifier.size(96.dp)){
     DriverAvatar(bitmap,Modifier.fillMaxSize().border(2.dp,Brand,CircleShape))
     FilledIconButton(onClick={avatarSheet=true},enabled=editable,modifier=Modifier.align(Alignment.BottomEnd).size(48.dp),colors=IconButtonDefaults.filledIconButtonColors(containerColor=Color.White)){ProfileIcon(R.drawable.ic_profile_camera,"Đổi ảnh đại diện")}
    }
    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){
    Text(profile?.fullName.orEmpty(),color=Ink,fontSize=24.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Start)
    Text("Tài xế FoodExpress",color=Muted,fontSize=15.sp,fontWeight=FontWeight.Medium)
    Text(approval(profile?.status),color=Brand,fontSize=15.sp,fontWeight=FontWeight.SemiBold)
    Surface(color=Color.White,shape=RoundedCornerShape(24.dp)){Text(if(profile?.isOnline==true)"● Đang Online"else if(profile!=null)"● Đang Offline"else"Đang xác minh trạng thái",color=if(profile?.isOnline==true)Color(0xFF187231)else Muted,fontSize=14.sp,fontWeight=FontWeight.Medium,modifier=Modifier.padding(horizontal=12.dp,vertical=6.dp))}
    }
   }
   }
  }
  Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   if(refreshing)LinearProgressIndicator(Modifier.fillMaxWidth(),color=Brand)
   if(state.message!=null)Surface(color=if(state.saved)Color(0xFFE7F9EE)else Color(0xFFFFEBED),shape=RoundedCornerShape(12.dp)){Text(state.message,Modifier.padding(14.dp),color=Ink,fontSize=15.sp)}
   if(reason!=null)Surface(color=Color(0xFFFFF7E6),shape=RoundedCornerShape(12.dp)){Text(reason,Modifier.padding(14.dp),color=Ink,fontSize=15.sp)}
   localError?.let{Text(it,color=Brand,fontSize=15.sp)}
   if(state.passwordUnconfirmed){
    Text("Chưa xác nhận được kết quả đổi mật khẩu. Mật khẩu mới có thể đã được lưu. Vui lòng đăng nhập lại để xác minh trước khi gửi yêu cầu khác.",color=Brand,fontSize=15.sp)
    Primary("Đăng nhập lại để xác minh",!state.saving,onLogout)
   }
   if(profile==null&&!state.loading)Primary("Tải lại hồ sơ",!state.saving,onRetry)
   // A failed profile read must not trap the existing session on this screen.
   if(mode.isEmpty()&&profile==null){
    OutlinedButton(onClick=onLogout,enabled=!state.saving,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(12.dp)){ProfileIcon(R.drawable.ic_profile_logout,"Đăng nhập tài khoản khác");Spacer(Modifier.width(10.dp));Text("Đăng nhập tài khoản khác",color=Brand,fontSize=16.sp,fontWeight=FontWeight.Bold)}
   }
   if(mode.isEmpty()&&profile!=null){
    Group("Hiệu suất hoạt động"){
     val stats=state.performance
     Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(8.dp)){
      Metric("Đơn hoàn thành",stats?.deliveredCount?.toString()?:"—",R.drawable.ic_profile_bag,Modifier.weight(1f).fillMaxHeight())
      Metric("Tỷ lệ nhận lời mời",stats?.acceptanceRate?.let{String.format(java.util.Locale.US,"%.0f%%",it*100)}?:"—",R.drawable.ic_profile_percent,Modifier.weight(1f).fillMaxHeight())
      Metric("Đánh giá",stats?.averageRating?.let{String.format(java.util.Locale.US,"%.1f",it)}?:"—",R.drawable.ic_profile_star,Modifier.weight(1f).fillMaxHeight())
     }
     if(stats==null)Text("Chưa xác minh được số liệu. Hãy tải lại hồ sơ.",fontSize=14.sp,color=Muted)
     else if(stats.ratingCount==0L||stats.acceptanceRate==null)Text(listOfNotNull("Chưa có đánh giá".takeIf{stats.ratingCount==0L},"Chưa có dữ liệu lời mời".takeIf{stats.acceptanceRate==null}).joinToString(" · "),fontSize=14.sp,color=Muted)
    }
    Group("Thông tin tài khoản"){
     Info("Họ và tên",profile.fullName.orEmpty());Info("Số điện thoại (chỉ đọc)",profile.phone.orEmpty());Info("Email",profile.email?.takeIf{it.isNotBlank()}?:"Chưa cung cấp")
     EditAction("Chỉnh sửa thông tin",editable){mode="personal";localError=null}
    }
    Group("Thông tin phương tiện"){
     Info("Loại phương tiện",vehicle(profile.vehicleType));Info("Biển số xe",profile.licensePlate?:"Chưa cung cấp");Info("Trạng thái xét duyệt",approval(profile.status))
     if(profile.status=="REJECTED")Text("Hồ sơ bị từ chối. Vui lòng sửa thông tin và gửi xét duyệt lại.",color=Brand,fontSize=15.sp)
     if(profile.status=="PENDING")Text("Bạn chưa thể nhận đơn trong thời gian chờ xét duyệt.",color=Muted,fontSize=15.sp)
     EditAction(if(profile.status=="PENDING")"Chỉnh sửa phương tiện"else"Đổi phương tiện (cần xét duyệt)",editable&&profile.status in setOf("PENDING","APPROVED","REJECTED")){onEdit();mode="vehicle";localError=null}
    }
    Group("Cài đặt và bảo mật"){
     OutlinedButton(onClick={mode="password";localError=null},enabled=editable,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(12.dp)){ProfileIcon(R.drawable.ic_profile_lock,"Mật khẩu");Spacer(Modifier.width(10.dp));Text("Đổi mật khẩu",fontSize=16.sp)}
     OutlinedButton(onClick=onLogout,enabled=!state.saving,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(12.dp)){ProfileIcon(R.drawable.ic_profile_logout,"Đăng xuất");Spacer(Modifier.width(10.dp));Text("Đăng xuất",color=Brand,fontSize=16.sp,fontWeight=FontWeight.Bold)}
    }
    if(profileRetryRequired(state.message!=null&&!state.saved,state.permissionRecoveryRequired||(!state.editAllowed&&!viewOnly),verificationRequired))TextButton(onRetry,enabled=!state.saving&&!refreshing,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Thử tải lại hồ sơ",fontSize=16.sp)}
   }
   if(mode=="personal")Group("Thông tin cá nhân"){
    OutlinedTextField(name,{name=it;localError=null;onFieldEdited("fullName")},label={Text("Họ và tên *")},leadingIcon={ProfileIcon(R.drawable.ic_profile_person,"Họ tên")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!state.saving,isError=state.fieldErrors.containsKey("fullName"),supportingText={state.fieldErrors["fullName"]?.let{Text(it)}})
    OutlinedTextField(email,{email=it;localError=null;onFieldEdited("email")},label={Text("Email (không bắt buộc)")},leadingIcon={ProfileIcon(R.drawable.ic_profile_email,"Email")},modifier=Modifier.fillMaxWidth(),enabled=!state.saving,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email),isError=state.fieldErrors.containsKey("email"),supportingText={state.fieldErrors["email"]?.let{Text(it)}})
    OutlinedTextField(profile?.phone.orEmpty(),{},readOnly=true,colors=OutlinedTextFieldDefaults.colors(unfocusedContainerColor=Color(0xFFF0F1F4),focusedContainerColor=Color(0xFFF0F1F4)),supportingText={Text("Thông tin đăng nhập · không thể thay đổi")},label={Text("Số điện thoại")},leadingIcon={ProfileIcon(R.drawable.ic_profile_phone,"Chỉ đọc")},modifier=Modifier.fillMaxWidth())
    Primary("Lưu thay đổi",editable){if(name.isBlank()||name.trim().length>100)localError="Họ tên bắt buộc và tối đa 100 ký tự."else if(email.trim().length>150)localError="Email tối đa 150 ký tự."else onPersonal(name,email)}
   }
   if(mode=="password")Group("Đổi mật khẩu"){
    Text("Nhập mật khẩu hiện tại và mật khẩu mới. Sau khi đổi thành công, bạn cần đăng nhập lại.",fontSize=16.sp)
    PasswordField("Mật khẩu hiện tại",old,{old=it},!state.saving)
    PasswordField("Mật khẩu mới",password,{password=it},!state.saving)
    PasswordField("Xác nhận mật khẩu mới",confirm,{confirm=it},!state.saving)
    Text("Mật khẩu mới từ 8–72 ký tự, không vượt quá 72 byte UTF-8.",fontSize=14.sp,color=Muted)
    Primary("Đổi mật khẩu",editable){localError=when{old.isBlank()->"Vui lòng nhập mật khẩu hiện tại.";password.length !in 8..72||password.toByteArray(Charsets.UTF_8).size>72->"Mật khẩu mới cần 8–72 ký tự và tối đa 72 byte UTF-8.";password==old->"Mật khẩu mới phải khác mật khẩu hiện tại.";password!=confirm->"Xác nhận mật khẩu chưa trùng khớp.";else->null};if(localError==null)onPassword(old,password)}
   }
   if(mode=="vehicle")Group("Thông tin phương tiện mới"){
    Surface(color=Color(0xFFFFF1F3),shape=RoundedCornerShape(12.dp)){Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){ProfileIcon(R.drawable.ic_profile_info,"Thông tin");Text("Khi thông tin phương tiện thực sự thay đổi, hồ sơ cần Admin xét duyệt lại. Trong thời gian chờ duyệt, bạn không thể nhận đơn.",modifier=Modifier.weight(1f),fontSize=15.sp,lineHeight=22.sp,color=Ink)}}
    listOf("MOTORBIKE" to "Xe máy","CAR" to "Ô tô").forEach{(type,label)->Row(Modifier.fillMaxWidth().background(if(state.vehicleType==type)Color(0xFFFFEBEE)else Color.White,RoundedCornerShape(12.dp)).border(1.dp,if(state.vehicleType==type)Brand else Color(0xFFDDDFE4),RoundedCornerShape(12.dp)).heightIn(min=64.dp).clickable(enabled=editable){onVehicle(type)},verticalAlignment=Alignment.CenterVertically){RadioButton(selected=state.vehicleType==type,onClick={onVehicle(type)},enabled=editable);ProfileIcon(if(type=="CAR")R.drawable.ic_profile_car else R.drawable.ic_profile_motorbike,label);Spacer(Modifier.width(12.dp));Text(label,fontSize=16.sp)}}
    OutlinedTextField(state.licensePlate,onPlate,label={Text("Biển số xe *")},leadingIcon={ProfileIcon(R.drawable.ic_profile_plate,"Biển số")},singleLine=true,enabled=editable,modifier=Modifier.fillMaxWidth())
    state.fieldErrors.values.forEach{Text(it,color=Brand,fontSize=14.sp)}
    Primary("Gửi yêu cầu xét duyệt",editable){confirmVehicle=true}
   }
   if(mode.isNotEmpty())OutlinedButton(onClick={mode="";old="";password="";confirm="";localError=null;onCancel()},enabled=!state.saving,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){ProfileIcon(R.drawable.ic_profile_back,"Quay lại",Muted);Spacer(Modifier.width(10.dp));Text("Quay lại hồ sơ",fontSize=15.sp,fontWeight=FontWeight.SemiBold)}
   Spacer(Modifier.height(16.dp))
  }
 }
 }
 }
 }
 if(state.saving)AlertDialog(onDismissRequest={},confirmButton={},title={Text("Đang xử lý…")},text={Row(verticalAlignment=Alignment.CenterVertically){CircularProgressIndicator(Modifier.size(28.dp),color=Brand);Spacer(Modifier.width(16.dp));Text("Vui lòng chờ xác nhận từ máy chủ.")}})
 if(confirmVehicle)AlertDialog(onDismissRequest={confirmVehicle=false},title={Text("Xác nhận thay đổi phương tiện")},text={Text("${vehicle(state.vehicleType)} · ${state.licensePlate}\nHồ sơ sẽ cần xét duyệt lại nếu thông tin thay đổi.")},confirmButton={TextButton({confirmVehicle=false;onSave()}){Text("Xác nhận")}},dismissButton={TextButton({confirmVehicle=false}){Text("Hủy")}})
 if(avatarSheet)DriverAvatarSheet(bitmap!=null,editable,{avatarSheet=false},onUpload,onDeleteAvatar)
 }
}
@Composable private fun RowScope.Metric(label:String,value:String,icon:Int,modifier:Modifier){Column(modifier.heightIn(min=126.dp).background(Page,RoundedCornerShape(12.dp)).padding(vertical=12.dp,horizontal=4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)){ProfileIcon(icon,label);Text(value,fontSize=23.sp,fontWeight=FontWeight.Bold,color=Ink);Text(label,fontSize=14.sp,fontWeight=FontWeight.Medium,lineHeight=20.sp,textAlign=TextAlign.Center,color=Muted)}}
@Composable private fun PasswordField(label:String,value:String,change:(String)->Unit,enabled:Boolean){var shown by remember{mutableStateOf(false)};OutlinedTextField(value,change,label={Text(label)},enabled=enabled,singleLine=true,modifier=Modifier.fillMaxWidth(),visualTransformation=if(shown)VisualTransformation.None else PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),trailingIcon={IconButton({shown=!shown}){ProfileIcon(R.drawable.ic_profile_eye,if(shown)"Ẩn mật khẩu"else"Hiện mật khẩu")}})}
private fun approval(status:String?)=when(status){"APPROVED"->"Đã được phê duyệt";"PENDING"->"Chờ xét duyệt";"REJECTED"->"Bị từ chối";"SUSPENDED"->"Tạm đình chỉ";else->"Chưa xác minh trạng thái xét duyệt"}
private fun vehicle(type:String?)=when(type){"MOTORBIKE"->"Xe máy";"CAR"->"Ô tô";else->"Phương tiện lịch sử — vui lòng cập nhật xe máy hoặc ô tô"}
