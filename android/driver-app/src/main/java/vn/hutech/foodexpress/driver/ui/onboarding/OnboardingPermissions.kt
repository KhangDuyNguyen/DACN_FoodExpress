package vn.hutech.foodexpress.driver.ui.onboarding

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private tailrec fun Context.permissionActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.permissionActivity()
    else -> null
}

/** Only a user tap starts a request. Resume from Settings rechecks without opening dialogs. */
@Composable
internal fun rememberOnboardingPermissionClick(onComplete: () -> Unit): Pair<() -> Unit, () -> Boolean> {
    val context = LocalContext.current
    val activity = context.permissionActivity()
    val owner = LocalLifecycleOwner.current
    val complete by rememberUpdatedState(onComplete)
    val history = remember(context) { context.getSharedPreferences("onboarding_permissions", Context.MODE_PRIVATE) }
    var busy by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    fun allGranted() = granted(Manifest.permission.ACCESS_FINE_LOCATION) &&
        (Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS))
    fun denied(location: Boolean) = Toast.makeText(context,
        if (location) "Cần vị trí chính xác để nhận đơn. Bạn có thể thử lại, cấp quyền trong Cài đặt hoặc chọn Để sau."
        else "Chưa cấp quyền thông báo. Bạn có thể thử lại, cấp quyền trong Cài đặt hoặc chọn Để sau.",
        Toast.LENGTH_LONG).show()

    val notification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        busy = false
        if (allowed && allGranted()) complete() else denied(location = false)
    }
    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            busy = false
            denied(location = true)
        } else if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
            // Do not re-request a notification denial made on an earlier visit.
            if (history.getBoolean("notification", false) &&
                activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) != true) {
                busy = false
                denied(location = false)
            } else {
                history.edit().putBoolean("notification", true).apply()
                notification.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            busy = false
            complete()
        }
    }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && settingsOpen) {
                settingsOpen = false
                busy = false
                if (allGranted()) complete()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val click: () -> Unit = {
        when (onboardingPermissionAction(
            granted(Manifest.permission.ACCESS_FINE_LOCATION), granted(Manifest.permission.POST_NOTIFICATIONS),
            Build.VERSION.SDK_INT >= 33, history.getBoolean("location", false),
            activity?.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) == true,
            history.getBoolean("notification", false),
            Build.VERSION.SDK_INT >= 33 && activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true,
            busy,
        )) {
            OnboardingPermissionAction.LOCATION -> {
                busy = true
                history.edit().putBoolean("location", true).apply()
                location.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
            OnboardingPermissionAction.NOTIFICATIONS -> {
                busy = true
                history.edit().putBoolean("notification", true).apply()
                notification.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            OnboardingPermissionAction.SETTINGS -> {
                busy = true
                settingsOpen = true
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
            }
            OnboardingPermissionAction.COMPLETE -> complete()
            OnboardingPermissionAction.WAIT -> Unit
        }
    }
    return click to { !busy }
}
