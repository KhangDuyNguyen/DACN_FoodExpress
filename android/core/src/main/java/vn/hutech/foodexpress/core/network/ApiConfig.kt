package vn.hutech.foodexpress.core.network

import vn.hutech.foodexpress.core.BuildConfig

object ApiConfig {
    val baseUrl: String
        get() = BuildConfig.API_BASE_URL
}
