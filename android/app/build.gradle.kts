import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The Firebase config file is kept out of git (the repo is public). CI writes it from the
// GOOGLE_SERVICES_JSON secret. Without it the app still builds, and shows a setup message.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
} else {
    logger.warn("Ares: app/google-services.json not found. This build can't sign in or save workouts.")
}

// A fixed signing key keeps Google sign-in working (Firebase checks the key's SHA-1) and lets
// each new APK install over the previous one. CI provides it from secrets; on your own computer
// put it in android/keystore.properties (kept out of git), which install.ps1 creates for you.
val keystoreProperties = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.reader()?.use { load(it) }
}
fun signingValue(env: String, key: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() } ?: keystoreProperties.getProperty(key)?.takeIf { it.isNotBlank() }
val keystoreFile = signingValue("ARES_KEYSTORE_FILE", "storeFile")?.let { rootProject.file(it) }?.takeIf { it.exists() }

android {
    namespace = "com.kartikey.ares"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.kartikey.ares"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "2.0"
    }

    signingConfigs {
        if (keystoreFile != null) {
            create("ares") {
                storeFile = keystoreFile
                storePassword = signingValue("ARES_KEYSTORE_PASSWORD", "storePassword")
                keyAlias = signingValue("ARES_KEY_ALIAS", "keyAlias") ?: "ares"
                keyPassword = signingValue("ARES_KEY_PASSWORD", "keyPassword")
                    ?: signingValue("ARES_KEYSTORE_PASSWORD", "storePassword")
            }
        }
    }

    buildTypes {
        val aresSigning = signingConfigs.findByName("ares")
        getByName("debug") {
            if (aresSigning != null) signingConfig = aresSigning
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = aresSigning ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        // Robolectric renders the screens in JVM tests and needs the app's resources.
        unitTests.isIncludeAndroidResources = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")

    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-ai")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")

    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.2.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    // Android's built-in org.json is a stub in local unit tests; use the real one.
    testImplementation("org.json:json:20261213")
}
