plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.thingino.ble"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.thingino.ble"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0-ble"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
