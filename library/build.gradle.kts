plugins {
    id("com.android.library")
}

android {
    namespace = "com.github.thewizardplusplus.mobileadutils"
    compileSdk = 36

    defaultConfig {
        // Optional (API 24) and Instant (API 26) are both available natively.
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
