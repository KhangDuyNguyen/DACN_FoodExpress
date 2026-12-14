package vn.hutech.foodexpress.customer

import org.junit.Assert.*
import org.junit.Test

class CatalogImageTest {
    private val base = "https://foodexpress.cloud/api/"
    @Test fun relativePaths() {
        for (path in listOf("/uploads/a.jpg","uploads/a.jpg"))
            assertEquals("https://foodexpress.cloud/uploads/a.jpg", resolveCatalogImage(path, base))
    }
    @Test fun placeholdersAndInvalidUrls() {
        for (path in listOf(null, "", "/demo-placeholder.svg?v=1","https://foodexpress.cloud/demo-placeholder.svg","http://localhost/a","//example.org/x","http://192.168.1.2/y","bad path"))
            assertNull(resolveCatalogImage(path, base))
    }
    @Test fun absoluteHttps() {
        val url = "https://example.org/image.webp"
        assertEquals(url, resolveCatalogImage(url, base))
    }
    @Test fun onlyRelativeCatalogOnLocalHttpBase() {
        val local = "http://127.0.0.1:8080/api/"
        assertEquals("http://127.0.0.1:8080/catalog/a.webp", resolveCatalogImage("/catalog/a.webp", local))
        assertNull(resolveCatalogImage("http://127.0.0.1:8080/catalog/a.webp", local))
        assertNull(resolveCatalogImage("https://127.0.0.1/catalog/a.webp", base))
        assertNull(resolveCatalogImage("/catalog/../api/", local))
        assertNull(resolveCatalogImage("/catalog/only.svg", "https://localhost/api/"))
    }

    @Test fun errorsDoNotExposeTransportDetails() {
        val cases = listOf(java.net.SocketTimeoutException("internal"), java.io.IOException("internal"),
            IllegalStateException("internal"))
        for (e in cases) {
            val text = vn.hutech.foodexpress.customer.restaurants.ui.list.restaurantLoadError(e)
            assertFalse(text.contains("internal"))
            assertTrue(text.contains("thử lại"))
        }
    }
}
