import groovy.json.JsonOutput
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val localVietmapTilemapKey = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties"))
    .asText.orElse("").map { content ->
        Properties().apply { load(content.reader()) }.getProperty("VIETMAP_TILEMAP_KEY", "").trim()
    }
val environmentVietmapTilemapKey = providers.environmentVariable("VIETMAP_TILEMAP_KEY").map { it.trim() }
val firebaseResources = mapOf(
    "google_app_id" to "FIREBASE_CUSTOMER_APP_ID",
    "google_api_key" to "FIREBASE_CUSTOMER_API_KEY",
    "project_id" to "FIREBASE_CUSTOMER_PROJECT_ID",
    "gcm_defaultSenderId" to "FIREBASE_CUSTOMER_SENDER_ID",
).mapValues { (_, name) -> providers.environmentVariable(name).orElse("").get().trim() }

android {
    namespace = "vn.hutech.foodexpress.customer"
    compileSdk = 36

    defaultConfig {
        applicationId = "vn.hutech.foodexpress.customer"
        minSdk = 26
        targetSdk = 36
        versionCode = 9
        versionName = "1.0.8"
        // Enable separately only after the matching Sandbox provider is configured/tested.
        buildConfigField("boolean", "VNPAY_SANDBOX_ENABLED", providers.gradleProperty("VNPAY_SANDBOX_ENABLED").orElse("false").get().toBoolean().toString())
        buildConfigField("boolean", "MOMO_SANDBOX_ENABLED", providers.gradleProperty("MOMO_SANDBOX_ENABLED").orElse("false").get().toBoolean().toString())
        buildConfigField("boolean", "VIETQR_SANDBOX_ENABLED", providers.gradleProperty("VIETQR_SANDBOX_ENABLED").orElse("false").get().toBoolean().toString())
        buildConfigField("String", "VIETMAP_TILEMAP_KEY", JsonOutput.toJson(environmentVietmapTilemapKey.orElse("").get()))
        if (firebaseResources.values.all { it.isNotEmpty() }) {
            firebaseResources.forEach { (name, value) -> resValue("string", name, value) }
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                // Anh chup man hinh khong can emulator (Robolectric + Roborazzi), nam trong goi screenshot.
                // Chi chay khi truyen -Pscreenshots, anh ghi ra customer-app/build/screenshots/.
                if (project.hasProperty("screenshots")) {
                    test.systemProperty("roborazzi.test.record", "true")
                } else {
                    test.exclude("**/screenshot/**")
                }
                // LiveApiFlowTest goi backend that, chi chay khi truyen -PliveApi=http://localhost:8080/api/
                project.findProperty("liveApi")?.let { test.systemProperty("live.api", it.toString()) }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        debug {
            buildConfigField("String", "VIETMAP_TILEMAP_KEY",
                JsonOutput.toJson(environmentVietmapTilemapKey.orElse(localVietmapTilemapKey).get()))
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.hilt.android)
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.converter.gson)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-tooling-preview")
    implementation("com.github.vietmap-company:maps-sdk-android:3.1.0")
    implementation("com.github.vietmap-company:vietmap-services-geojson-android:1.0.0")
    implementation("com.google.firebase:firebase-messaging:25.0.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.81.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.81.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

}
