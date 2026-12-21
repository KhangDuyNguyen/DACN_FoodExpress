import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.kapt)
}

val localFirebaseProperties = Properties().apply {
    val localFile = rootProject.file("local.properties")
    if (localFile.isFile) localFile.inputStream().use { load(it) }
}

val driverFirebase = mapOf(
    "google_app_id" to "FIREBASE_DRIVER_APP_ID",
    "google_api_key" to "FIREBASE_DRIVER_API_KEY",
    "project_id" to "FIREBASE_DRIVER_PROJECT_ID",
    "gcm_defaultSenderId" to "FIREBASE_DRIVER_SENDER_ID",
).mapValues { (_, name) ->
    providers.environmentVariable(name)
        .orElse(localFirebaseProperties.getProperty(name).orEmpty()).get().trim()
}

android {
    namespace = "vn.hutech.foodexpress.driver"
    compileSdk = 36

    defaultConfig {
        applicationId = "vn.hutech.foodexpress.driver"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.1.2-beta"
        testInstrumentationRunner = "vn.hutech.foodexpress.driver.offer.OfferUiInstrumentation"
        if (!providers.gradleProperty("driverOfflineStaging").isPresent && driverFirebase.values.all { it.isNotEmpty() }) {
            driverFirebase.forEach { (resource, value) -> resValue("string", resource, value) }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        debug {
            // Optional development port when catalog assets are served by Vite.
            val port = providers.gradleProperty("driverCatalogPort").orNull
            require(port == null || port.toIntOrNull() in 1..65535) { "Invalid driverCatalogPort" }
            buildConfigField("int", "CATALOG_PORT", port?.toInt()?.toString() ?: "-1")
        }
        release {
            buildConfigField("int", "CATALOG_PORT", "-1")
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }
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
    implementation(project(":core"))
    implementation(libs.retrofit.core)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.hilt.android)
    kapt(libs.hilt.compiler)
    implementation("com.google.firebase:firebase-messaging:25.0.2")
    testImplementation("junit:junit:4.13.2")
}
