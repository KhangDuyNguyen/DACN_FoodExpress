package vn.hutech.foodexpress.driver.ui.order

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DriverCatalogImagesTest {
    private val release = "https://foodexpress.cloud/api/"
    private val asset = "/catalog/abc/item.webp"
    private val emulator = "http://10.0.2.2:8080/api/"

    @Test fun debugCatalogUsesWebServerEvenWithEmulatorOrAdbReverse() {
        for (host in listOf("10.0.2.2", "localhost", "127.0.0.1")) {
            assertEquals("http://$host:5173$asset", menuIllustrationUrl(asset, "http://$host:8080/api/", true, -1))
        }
    }

    @Test fun debugStagingProxyKeepsCatalogAndUploadsOnTheApiOrigin() {
        val origin = "http://10.0.2.2:15174"
        val stage = "$origin/api/"
        assertEquals("$origin$asset", menuIllustrationUrl(asset, stage, true, 15174))
        assertEquals("$origin/uploads/x.png", menuIllustrationUrl("/uploads/x.png", stage, true, 15174))
    }

    @Test fun finalCatalogUsesSameOriginForStagingAndHttps() {
        val item = "/catalog/goal3/bepnuong-ba-chi-heo-nuong.webp"
        assertEquals("https://foodexpress.cloud$item", menuIllustrationUrl(item, release, false))
        val origin = "http://10.0.2.2:15175"
        assertEquals("$origin$item", menuIllustrationUrl(item, "$origin/api/", true, 15175))
    }

    @Test fun debugPortCanBeExplicitForIsolatedStaging() {
        val stage = "http://10.0.2.2:18083/api/"
        assertEquals("http://10.0.2.2:15173$asset", menuIllustrationUrl(asset, stage, true, 15173))
        assertEquals("http://10.0.2.2:18083$asset", menuIllustrationUrl(asset, stage, true, -1))
    }

    @Test fun releaseUsesHttpsAssetOriginAndIgnoresDebugPort() {
        assertEquals("https://foodexpress.cloud$asset", menuIllustrationUrl(asset, release, false, 5173))
        assertNull(menuIllustrationUrl(asset, emulator, false))
        assertNull(menuIllustrationUrl("http://foodexpress.cloud$asset", release, false))
    }

    @Test fun uploadsAndCdnAreNotRewritten() {
        assertEquals("http://10.0.2.2:8080/uploads/x.png", menuIllustrationUrl("/uploads/x.png", emulator, true))
        val external = "https://images.example.com/item.jpeg"
        assertEquals(external, menuIllustrationUrl(external, release, false))
    }

    @Test fun invalidOrMissingImageUsesExistingPlaceholder() {
        for (url in listOf(null, "", "  ", "//host/item", "https://user@example.com/a", "file:///x",
            "/catalog/../other", "/catalog/%2e%2e/other", "bad path")) {
            assertNull(menuIllustrationUrl(url, release, false))
        }
    }
}
