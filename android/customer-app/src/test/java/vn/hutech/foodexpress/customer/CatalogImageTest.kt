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
}
