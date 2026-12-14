import groovy.json.JsonOutput
import java.net.URI

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.kapt)
}

val emulatorApiBaseUrl = "http://10.0.2.2:8080/api/"
val configuredApiBaseUrl = providers.gradleProperty("foodexpressApiBaseUrl").orNull?.trim()
if (configuredApiBaseUrl != null) {
    val endpoint = runCatching { URI(configuredApiBaseUrl) }.getOrNull()
    require(endpoint != null && endpoint.scheme in setOf("http", "https") &&
        !endpoint.host.isNullOrBlank() && !endpoint.host.endsWith(".invalid") &&
        endpoint.rawUserInfo == null && endpoint.rawQuery == null && endpoint.rawFragment == null &&
        endpoint.rawPath == "/api/" && (endpoint.port == -1 || endpoint.port in 1..65535)) {
        "foodexpressApiBaseUrl must be an HTTP(S) origin followed by /api/, without credentials, query or fragment."
    }
}

// Release manifests do not allow cleartext HTTP. Fail before producing a placeholder APK.
val validateReleaseApiEndpoint by tasks.registering {
    inputs.property("configuredApiBaseUrl", configuredApiBaseUrl.orEmpty())
    doLast {
        check(configuredApiBaseUrl != null && URI(configuredApiBaseUrl).scheme == "https") {
            "Release requires -PfoodexpressApiBaseUrl=https://<backend-host>/api/. Use Debug for Local/LAN HTTP."
        }
    }
}

android {
    namespace = "vn.hutech.foodexpress.core"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", JsonOutput.toJson(configuredApiBaseUrl ?: emulatorApiBaseUrl))
        }
        release {
            buildConfigField("String", "API_BASE_URL", JsonOutput.toJson(configuredApiBaseUrl.orEmpty()))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }
}

tasks.matching { it.name == "generateReleaseBuildConfig" }.configureEach {
    dependsOn(validateReleaseApiEndpoint)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

kapt {
    correctErrorTypes = true
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.hilt.android)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.retrofit.core)
    kapt(libs.hilt.compiler)
}
