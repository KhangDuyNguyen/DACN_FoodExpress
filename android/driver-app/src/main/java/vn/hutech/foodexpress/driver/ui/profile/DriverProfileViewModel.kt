package vn.hutech.foodexpress.driver.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import vn.hutech.foodexpress.driver.data.profile.DriverProfile
import vn.hutech.foodexpress.driver.data.profile.DriverProfileRepository
import vn.hutech.foodexpress.driver.data.profile.DriverProfileResult
import vn.hutech.foodexpress.driver.data.profile.DriverAccountRepository
import vn.hutech.foodexpress.driver.data.profile.DriverPerformance
import vn.hutech.foodexpress.driver.data.profile.AccountFailure
import kotlinx.coroutines.CancellationException

internal val editableVehicleTypes = listOf("MOTORBIKE", "CAR")

data class DriverProfileUiState(
    val profile: DriverProfile? = null,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val editing: Boolean = false,
    val vehicleType: String = "",
    val licensePlate: String = "",
    val fieldErrors: Map<String, String> = emptyMap(),
    val message: String? = null,
    val saved: Boolean = false,
    val sessionExpired: Boolean = false,
    val performance: DriverPerformance? = null,
    val avatar: ByteArray? = null,
    val editAllowed: Boolean = false,
    val permissionRecoveryRequired: Boolean = true,
    val editReason: String = "Vui lòng đợi xác minh trạng thái hồ sơ.",
    val passwordChanged: Boolean = false,
    val passwordUnconfirmed: Boolean = false,
    val accountRevision: Long = 0,

)

@HiltViewModel
class DriverProfileViewModel @Inject constructor(private val repository: DriverProfileRepository, private val account: DriverAccountRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(DriverProfileUiState())
    val state = mutableState.asStateFlow()
    private var request: Job? = null
    private var accountRevision = 0L
    private val avatarHolder = DriverAvatarStateHolder(viewModelScope) { account.avatar() }
    val avatar = avatarHolder.state
    private var avatarRead: Job? = null

    fun activateAvatarSession(owner: Long) {
        if (avatar.value.ownerId != owner) { avatarRead?.cancel(); avatarRead = null }
        avatarHolder.activate(owner)
        if (avatarRead?.isActive == true) return
        avatarRead = viewModelScope.launch {
            try { readAvatar() }
            catch (e: CancellationException) { throw e }
            catch (_: AccountFailure) { /* Fallback; Profile load retains its existing error/permission policy. */ }
        }
    }
    fun pauseAvatarVerification() { avatarRead?.cancel(); avatarRead = null; avatarHolder.pauseVerification() }
    fun endAvatarSession() { avatarRead?.cancel(); avatarRead = null; avatarHolder.endSession(); clear() }
    private suspend fun readAvatar(): ByteArray? = try { avatarHolder.read() }
        catch (e: CancellationException) { throw e }
        catch (e: AccountFailure) { throw e }
        catch (e: IllegalArgumentException) { throw AccountFailure("Ảnh phản hồi quá lớn") }
        // Reading ResponseBody bytes happens after the repository's HTTP call. Keep stream/decode
        // failures at this UI read boundary; they must not crash the new Dashboard background read.
        catch (_: Exception) { throw AccountFailure("Chưa tải được ảnh đại diện. Vui lòng thử tải lại hồ sơ.") }
    override fun onCleared() { avatarHolder.endSession(); super.onCleared() }


    fun clear() {
        request?.cancel()
        request = null
        mutableState.value = DriverProfileUiState()
    }

    fun load() {
        if (request?.isActive == true) return
        mutableState.value = DriverProfileUiState(loading = true)
        request = viewModelScope.launch {
            val result = repository.getProfile()
            coroutineContext.ensureActive()
            applyLoad(result)
            refreshAccountDetails()
        }
    }

    private suspend fun refreshAccountDetails() {
        if(state.value.profile!=null) {
                try { account.permission(); mutableState.value=state.value.copy(editAllowed=true,permissionRecoveryRequired=false,editReason="") }
                catch(e:AccountFailure){mutableState.value=state.value.copy(editAllowed=false,permissionRecoveryRequired=e.code!=409,editReason=e.message.orEmpty(),sessionExpired=e.code==401)}
                try { mutableState.value=state.value.copy(performance=account.performance(),avatar=readAvatar()) }
                catch(e:AccountFailure){mutableState.value=state.value.copy(message=e.message,editAllowed=if(e.code==0)false else state.value.editAllowed,editReason=if(e.code==0)e.message.orEmpty() else state.value.editReason)}
        }
    }

    fun startEditing() {
        val current = state.value
        val currentProfile = current.profile ?: return
        if (current.loading || current.saving || currentProfile.status !in setOf("PENDING","APPROVED","REJECTED") || !current.editAllowed) return
        mutableState.value = current.copy(
            editing = true, vehicleType = currentProfile.vehicleType?.takeIf { it in editableVehicleTypes }.orEmpty(),
            licensePlate = currentProfile.licensePlate.orEmpty(), fieldErrors = emptyMap(), message = null, saved = false,
        )
    }

    fun cancelEditing() {
        if (!state.value.saving) mutableState.value = state.value.copy(editing = false, fieldErrors = emptyMap(), message = null)
    }

    fun selectVehicle(type: String) {
        if (state.value.editing && !state.value.saving && type in editableVehicleTypes) mutableState.value = state.value.copy(
            vehicleType = type, fieldErrors = emptyMap(), message = null,
        )
    }

    fun updatePlate(plate: String) {
        if (state.value.editing && !state.value.saving) mutableState.value = state.value.copy(
            licensePlate = plate, fieldErrors = state.value.fieldErrors - "licensePlate", message = null,
        )
    }

    fun save() {
        val current = state.value
        val currentProfile = current.profile ?: return
        if (request?.isActive == true || !current.editing || currentProfile.status !in setOf("PENDING","APPROVED","REJECTED") || !current.editAllowed) return
        val plate = current.licensePlate.trim().takeIf { it.isNotEmpty() }
        val errors = buildMap {
            if (current.vehicleType !in editableVehicleTypes) put("vehicleType", "Vui lòng chọn loại xe.")
            if (plate != null && plate.length > 20) put("licensePlate", "Biển số tối đa 20 ký tự.")
            if (current.vehicleType in editableVehicleTypes && plate == null) put("licensePlate", "Xe máy và ô tô bắt buộc có biển số.")
        }
        mutableState.value = current.copy(fieldErrors = errors, message = null, saved = false)
        if (errors.isNotEmpty()) return
        mutableState.value = state.value.copy(saving = true)
        request = viewModelScope.launch {
            when (val result = repository.updateVehicle(current.vehicleType, plate)) {
                is DriverProfileResult.Loaded -> {
                    // PUT acknowledgement is followed by a fresh GET; the UI never assumes local edits were saved.
                    mutableState.value = DriverProfileUiState(loading = true, saving = true)
                    applyLoad(repository.getProfile(), afterUpdate = true)
                    mutableState.value = state.value.copy(accountRevision = ++accountRevision)
                    refreshAccountDetails()
                }
                DriverProfileResult.SessionExpired -> mutableState.value = DriverProfileUiState(sessionExpired = true)
                is DriverProfileResult.Failed -> {
                    mutableState.value = if (result.reloadRequired) DriverProfileUiState(message = result.message)
                    else state.value.copy(saving = false, message = result.message, fieldErrors = result.fieldErrors)
                }
            }
        }
    }

    fun personal(name:String,email:String)=mutate { account.personal(name,email) }
    fun password(old:String,new:String)=mutate(password=true) { account.password(old,new) }
    fun upload(file:java.io.File)=mutate(avatarMutation=true) { account.upload(file) }
    fun deleteAvatar()=mutate(avatarMutation=true) { account.delete() }
    fun clearAccountFieldError(field:String) {
        mutableState.value=state.value.copy(fieldErrors=state.value.fieldErrors-field,message=null,saved=false)
    }
    private fun mutate(password:Boolean=false, avatarMutation:Boolean=false, action:suspend ()->Unit) {
        if(request?.isActive==true || !state.value.editAllowed)return
        if(avatarMutation) avatarHolder.invalidateForMutation()
        mutableState.value=state.value.copy(saving=true,message=null,saved=false,fieldErrors=emptyMap())
        request=viewModelScope.launch {
            try {
                action()
                if(password)mutableState.value=DriverProfileUiState(passwordChanged=true)
                else {
                    applyLoad(repository.getProfile(),afterUpdate=true)
                    if(state.value.profile!=null) {
                        mutableState.value=state.value.copy(accountRevision=++accountRevision,message="Đã lưu thay đổi.")
                        try {account.permission();mutableState.value=state.value.copy(editAllowed=true,permissionRecoveryRequired=false,editReason="",performance=account.performance(),avatar=readAvatar())}
                        catch(e:AccountFailure){mutableState.value=state.value.copy(editAllowed=false,permissionRecoveryRequired=e.code!=409,editReason=e.message.orEmpty())}
                    }
                }
            }catch(e:CancellationException){throw e}
             catch(e:AccountFailure){mutableState.value=state.value.copy(saving=false,message=e.message,saved=false,fieldErrors=e.fields,sessionExpired=e.code==401,passwordUnconfirmed=password && e.code==0,editAllowed=if((e.code==409 && e.fields.isEmpty()) || e.code==0)false else state.value.editAllowed,editReason=if((e.code==409 && e.fields.isEmpty()) || e.code==0)e.message.orEmpty() else state.value.editReason)}
             catch(_:Exception){mutableState.value=state.value.copy(saving=false,message="Chưa xác nhận được kết quả. Hãy tải lại hồ sơ trước khi thử lại.",editAllowed=false)}
        }
    }

    private fun applyLoad(result: DriverProfileResult, afterUpdate: Boolean = false) {
        mutableState.value = when (result) {
            is DriverProfileResult.Loaded -> DriverProfileUiState(
                profile = result.profile, saved = afterUpdate,
                message = if (afterUpdate) "Đã cập nhật phương tiện và tải lại hồ sơ." else null,
            )
            is DriverProfileResult.Failed -> DriverProfileUiState(message =
                if (afterUpdate) "Máy chủ đã nhận cập nhật nhưng chưa tải lại được hồ sơ. ${result.message}" else result.message)
            DriverProfileResult.SessionExpired -> DriverProfileUiState(sessionExpired = true)
        }
    }
}
