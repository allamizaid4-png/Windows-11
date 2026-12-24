plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.zaid.hyperdroid"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.zaid.hyperdroid"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "0.5.3"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
