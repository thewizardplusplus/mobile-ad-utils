plugins {
    id("com.android.library")
    checkstyle
    id("com.diffplug.spotless") version "8.12.0"
}

android {
    namespace = "com.github.thewizardplusplus.mobileadutils"
    compileSdk = 36

    defaultConfig {
        // Optional (API 24) and Instant (API 26) are both available natively.
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    lint {
        warningsAsErrors = true
        checkTestSources = true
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
    api("androidx.annotation:annotation:1.11.0")
    api("io.reactivex.rxjava3:rxjava:3.1.12")
    // Keep the existing Core version. Core 1.20 requires compileSdk 37 and AGP 9.1.
    //noinspection GradleDependency
    implementation("androidx.core:core:1.13.1")
    implementation("androidx.startup:startup-runtime:1.2.0")
    implementation("io.reactivex.rxjava3:rxandroid:3.0.2")
    implementation("com.yandex.android:mobileads:8.6.0")

    val autoValueVersion = "1.11.1"
    compileOnly("com.google.auto.value:auto-value-annotations:$autoValueVersion")
    annotationProcessor("com.google.auto.value:auto-value:$autoValueVersion")

    val junit = "junit:junit:4.13.2"
    val androidTestCore = "androidx.test:core:1.7.0"
    testImplementation(junit)
    testImplementation(androidTestCore)
    testImplementation("org.robolectric:robolectric:4.18.1")

    androidTestImplementation(junit)
    androidTestImplementation(androidTestCore)
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}

spotless {
    java {
        target("src/**/*.java")
        googleJavaFormat("1.28.0")
    }
}

checkstyle {
    toolVersion = "10.26.1"
    maxWarnings = 0
}

val checkstyleJava = tasks.register<Checkstyle>("checkstyleJava") {
    source(fileTree("src") { include("**/*.java") })
    classpath = files()
    val checkstyleJar = configurations.checkstyle.get().incoming.artifactView {
        componentFilter { id ->
            id is ModuleComponentIdentifier && id.group == "com.puppycrawl.tools" && id.module == "checkstyle"
        }
    }.files
    config = resources.text.fromArchiveEntry(checkstyleJar, "google_checks.xml")
}

tasks.register("lintAll") {
    group = "verification"
    description = "Checks Android lint, Java style rules, and Java formatting."
    dependsOn("lintDebug", checkstyleJava, "spotlessCheck")
}
