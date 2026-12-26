package vn.hutech.foodexpress.customer.screenshot

import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import vn.hutech.foodexpress.core.ui.theme.FoodExpressTheme

/**
 * Chup anh 1 man hinh Compose tren JVM (khong can emulator).
 * Chay: ./gradlew :customer-app:testDebugUnitTest -Pscreenshots  -> anh o customer-app/build/screenshots/
 */
fun captureScreen(name: String, content: @Composable () -> Unit) {
    captureRoboImage(filePath = "build/screenshots/$name.png") {
        FoodExpressTheme { content() }
    }
}
