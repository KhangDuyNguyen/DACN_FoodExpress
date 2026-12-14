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
import java.net.URI
import vn.hutech.foodexpress.core.network.ApiConfig

internal fun resolveCatalogImage(model: String?, base: String): String? = runCatching {
    if (model.isNullOrBlank() || model.startsWith("//")) return null
    val origin = URI(base).resolve("/")
    val url = origin.resolve(model)
    val host = url.host?.lowercase() ?: return null
    if (url.userInfo != null || host in setOf("localhost", "127.0.0.1", "[::1]")) return null
    if (url.scheme != "https" && !(origin.scheme == "http" && url.authority == origin.authority)) return null
    if (url.path == "/demo-placeholder.svg") null else url.toASCIIString()
}.getOrNull()

@Composable
internal fun CatalogImage(model: String?, contentDescription: String?, contentScale: ContentScale, modifier: Modifier) {
    val url = remember(model) { resolveCatalogImage(model, ApiConfig.baseUrl) }
    var failed by remember(url) { mutableStateOf(false) }
    if (url != null && !failed) {
        AsyncImage(model = url, contentDescription = contentDescription, modifier = modifier,
            contentScale = contentScale, onError = { failed = true })
    } else {
        Box(modifier.background(Color(0xFFF1F5F9)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(40.dp).background(Color(0xFFFED7AA), CircleShape), contentAlignment = Alignment.Center) {
                Text("FE", fontSize = 12.sp, color = Color(0xFF334155))
            }
        }
    }
}
