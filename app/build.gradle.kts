
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.somar.vip"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.somar.vip"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // Android Core
    implementation("androidx.core:core-ktx:1.15.0")

    // Google ML Kit QR Scanner
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    // QR Code Generator
    implementation("com.google.zxing:core:3.5.3")
}
