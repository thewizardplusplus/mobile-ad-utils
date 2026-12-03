plugins {
    id("com.android.library")
}

android {
    namespace = "com.github.thewizardplusplus.mobileadutils"
    compileSdk = 36

    defaultConfig {
        // Optional (API 24) and Instant (API 26) are both available natively.
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api("io.reactivex.rxjava3:rxjava:3.1.12")
    implementation("io.reactivex.rxjava3:rxandroid:3.0.2")
    implementation("com.yandex.android:mobileads:8.6.0")

    val autoValueVersion = "1.11.0"
    compileOnly("com.google.auto.value:auto-value-annotations:$autoValueVersion")
    annotationProcessor("com.google.auto.value:auto-value:$autoValueVersion")

    val junit = "junit:junit:4.13.2"
    val androidTestCore = "androidx.test:core:1.7.0"
    testImplementation(junit)
    testImplementation(androidTestCore)
    testImplementation("org.robolectric:robolectric:4.16.1")

    androidTestImplementation(junit)
    androidTestImplementation(androidTestCore)
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
