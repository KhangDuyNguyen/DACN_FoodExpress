package vn.hutech.foodexpress.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.network.ConnectivityChecker
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import java.net.URI
import vn.hutech.foodexpress.core.network.ApiConfig

internal fun resolveCatalogImage(model: String?, base: String): String? = runCatching {
    if (model.isNullOrBlank() || model.startsWith("//")) return null
    val origin = URI(base).resolve("/")
    val url = origin.resolve(model)
    val host = url.host?.lowercase() ?: return null
    if (url.userInfo != null) return null
    // An explicit local HTTP API (ADB reverse) may serve relative catalog assets.
    // An absolute loopback URL in an API response is never trusted.
    if (host in setOf("localhost", "127.0.0.1", "[::1]") &&
        !(origin.scheme == "http" && url.authority == origin.authority && model.startsWith("/catalog/") &&
            url.path.startsWith("/catalog/") && url.path.split("/").none { it == ".." })) return null
    if (url.scheme != "https" && !(origin.scheme == "http" && url.authority == origin.authority)) return null
    if (url.path == "/demo-placeholder.svg") null else url.toASCIIString()
}.getOrNull()

// ADB reverse uses loopback even when the emulator has no active network.
// Use this fetcher only for same-origin Debug catalog URLs, never remote hosts.
private val localCatalogFetcher by lazy {
    OkHttpNetworkFetcherFactory(
        callFactory = { okhttp3.OkHttpClient.Builder().followRedirects(false).build() },
        connectivityChecker = { ConnectivityChecker.ONLINE },
    )
}

@Composable
internal fun CatalogImage(model: String?, contentDescription: String?, contentScale: ContentScale, modifier: Modifier) {
    val url = remember(model) { resolveCatalogImage(model, ApiConfig.baseUrl) }
    var failed by remember(url) { mutableStateOf(false) }
    if (url != null && !failed) {
        val context = LocalContext.current
        val request = remember(url, context) {
            if (BuildConfig.DEBUG && url.startsWith("http://127.0.0.1:") &&
                url.startsWith(URI(ApiConfig.baseUrl).resolve("/catalog/").toASCIIString())) {
                ImageRequest.Builder(context).data(url).fetcherFactory(localCatalogFetcher).build()
            } else url
        }
        AsyncImage(model = request, contentDescription = contentDescription, modifier = modifier,
            contentScale = contentScale, onError = { failed = true })
    } else {
        Box(modifier.background(Color(0xFFF1F5F9)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(40.dp).background(Color(0xFFFED7AA), CircleShape), contentAlignment = Alignment.Center) {
                Text("FE", fontSize = 12.sp, color = Color(0xFF334155))
            }
        }
    }
}
