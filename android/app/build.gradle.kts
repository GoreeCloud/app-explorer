plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
// Made by tools/make_test_apps.py before the tests on Android run. New keys every time, never committed.
val testApps = "build/test-apps"
android {
    namespace = "com.goreecloud.appexplorer"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "com.goreecloud.appexplorer"
        minSdk = 31
        targetSdk = 37
        versionCode = 3
        versionName = "0.1.0-dev.3"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        debug {
            // A separate app, so a test key can never stand in the way of the real one.
            applicationIdSuffix = ".preview"
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets { getByName("androidTest") { assets.directories += testApps } }
    // Leaves out the encrypted dependency list that only Google can read.
    dependenciesInfo { includeInApk = false; includeInBundle = false }
    lint { warningsAsErrors = false; abortOnError = true }
}
kotlin { compilerOptions { optIn.add("androidx.compose.foundation.ExperimentalFoundationApi"); jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    implementation(project(":engine"))
    implementation("com.goreecloud.ui:gc-ui-compose:1.3.0")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.work:work-runtime:2.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.13.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.13.1")
}
