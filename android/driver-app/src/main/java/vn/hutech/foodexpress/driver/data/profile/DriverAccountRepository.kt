package vn.hutech.foodexpress.driver.data.profile

import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import retrofit2.*
import retrofit2.http.*
import org.json.JSONObject
import java.io.File
import vn.hutech.foodexpress.driver.data.auth.DriverAuthRepository

data class DriverPerformance(val deliveredCount: Long=0, val acceptedCount: Long=0, val rejectedCount: Long=0, val ratingCount: Long=0, val averageRating: Double?=null,val acceptanceRate: Double?=null)
internal interface DriverAccountApi {
 @GET("driver/profile/edit-permission") suspend fun permission(@Header("Authorization") token:String):Response<Map<String,Boolean>>
 @GET("driver/profile/performance") suspend fun performance(@Header("Authorization") token:String):Response<DriverPerformance>
 @PUT("users/me") suspend fun personal(@Header("Authorization") token:String,@Body body:Map<String,String?>):Response<Unit>
 @PUT("users/me/password") suspend fun password(@Header("Authorization") token:String,@Body body:Map<String,String>):Response<Unit>
 @GET("driver/profile/avatar") suspend fun avatar(@Header("Authorization") token:String):Response<Map<String,String>>
 @GET suspend fun image(@Header("Authorization") token:String,@Url path:String):Response<ResponseBody>
 @Multipart @POST("driver/profile/avatar") suspend fun upload(@Header("Authorization") token:String,@Part file:MultipartBody.Part):Response<Map<String,String>>
 @DELETE("driver/profile/avatar") suspend fun delete(@Header("Authorization") token:String):Response<Unit>
}
class DriverAccountRepository @Inject constructor(retrofit:Retrofit,private val auth:DriverAuthRepository) {
 private val api=retrofit.create(DriverAccountApi::class.java)
 private suspend fun <T> call(action:suspend (String)->Response<T>):T? {
  val token=auth.currentAccessToken()?:throw AccountFailure("Phiên đăng nhập hết hạn",401)
  val response=try {action("Bearer $token")}catch(e:CancellationException){throw e}catch(e:Exception){throw AccountFailure("Không thể kết nối mạng. Nếu vừa gửi thay đổi, hãy tải lại để xác minh trước khi thử lại.")}
  if(auth.currentAccessToken()!=token)throw AccountFailure("Phiên đăng nhập đã thay đổi",401)
  if(!response.isSuccessful){
   val error=try{response.errorBody()?.use{JSONObject(it.string())}}catch(_:Exception){null}
   val fields=error?.optJSONObject("fieldErrors")
   val detail=fields?.keys()?.asSequence()?.map{fields.optString(it)}?.joinToString("\n")
   throw AccountFailure(detail?.takeIf{it.isNotBlank()}?:error?.optString("message")?.takeIf{it.isNotBlank()}?:"Không thể lưu thay đổi. Vui lòng tải lại hồ sơ.",response.code(),fields?.keys()?.asSequence()?.associateWith{fields.optString(it)}?:emptyMap())
  }
  return response.body()
 }
 suspend fun permission(){call{api.permission(it)}}
 suspend fun performance()=call{api.performance(it)}
 suspend fun personal(name:String,email:String){
  try { call{api.personal(it,mapOf("fullName" to name.trim(),"email" to email.trim().ifBlank{null}))} }
  catch(e:AccountFailure){
   if(e.code==409&&e.message?.contains("Email",ignoreCase=true)==true)
    throw AccountFailure(e.message.orEmpty(),409,mapOf("email" to e.message.orEmpty()))
   throw e
  }
 }
 suspend fun password(old:String,new:String){call{api.password(it,mapOf("currentPassword" to old,"newPassword" to new))}}
 suspend fun avatar():ByteArray? {
  val path=call{api.avatar(it)}?.get("avatarUrl")?:return null
  if(!Regex("/api/driver/profile/avatar/[a-f0-9]{32}\\.jpg").matches(path))return null
  return call{api.image(it,path)}?.use{body->if(body.contentLength()>2*1024*1024)throw AccountFailure("Ảnh phản hồi quá lớn");body.bytes()}
 }
 suspend fun upload(file:File){
  try {call{api.upload(it,MultipartBody.Part.createFormData("file","avatar.jpg",RequestBody.create("image/jpeg".toMediaType(),file)))}}
  finally {file.delete()}
 }
 suspend fun delete(){call{api.delete(it)}}
}
class AccountFailure(message:String,val code:Int=0,val fields:Map<String,String> = emptyMap()):Exception(message)
