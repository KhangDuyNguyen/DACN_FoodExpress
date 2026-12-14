package vn.hutech.foodexpress.core.network

import vn.hutech.foodexpress.core.BuildConfig

object ApiConfig {
    const val LOCAL_EMULATOR_BASE_URL = "http://10.0.2.2:8080/api/"
    val baseUrl: String
        get() = BuildConfig.API_BASE_URL
}
