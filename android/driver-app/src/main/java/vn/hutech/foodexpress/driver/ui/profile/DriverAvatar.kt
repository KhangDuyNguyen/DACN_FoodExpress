package vn.hutech.foodexpress.driver.ui.profile

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import vn.hutech.foodexpress.driver.R

@Composable
internal fun rememberDriverAvatar(state: DriverAvatarState): ImageBitmap? = remember(state.generation, state.bytes) {
    state.bytes?.takeIf { it.size <= DriverAvatarStateHolder.MAX_AVATAR_BYTES }?.let { bytes ->
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 512) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }.getOrNull()
    }
}

@Composable
internal fun DriverAvatar(bitmap: ImageBitmap?, modifier: Modifier = Modifier) {
    if (bitmap != null) Image(bitmap, "Ảnh đại diện", modifier.clip(CircleShape), contentScale = ContentScale.Crop)
    else Image(painterResource(R.drawable.driver_profile_illustration), "Ảnh đại diện mặc định",
        modifier.clip(CircleShape), contentScale = ContentScale.Crop)
}
