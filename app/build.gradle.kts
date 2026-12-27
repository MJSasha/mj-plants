import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val releaseVersion = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}

android {
    namespace = "dev.mjplants"
    compileSdk = 36
    androidResources.noCompress += "onnx"
    // Compress ML Kit's native libraries in the universal, directly installed APK.
    packaging.jniLibs.useLegacyPackaging = true
    bundle.language.enableSplit = false
    defaultConfig {
        applicationId = "dev.mjplants"
        minSdk = 26
        targetSdk = 36
        versionCode = releaseVersion.getProperty("versionCode").toInt()
        versionName = releaseVersion.getProperty("versionName")
        testInstrumentationRunner = "dev.mjplants.TestRunner"
    }
    val signingFile = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull
    if (!signingFile.isNullOrBlank()) {
        val releaseKey = signingConfigs.create("release") {
            storeFile = rootProject.file(signingFile)
            storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").get()
            keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").get()
            keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").get()
        }
        buildTypes.getByName("release").signingConfig = releaseKey
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.mj.ui)
    implementation(libs.mj.foundation)
    implementation(libs.coil)
    implementation(libs.onnx)
    implementation(libs.translate)
    implementation(libs.tasks)
    implementation(libs.okhttp)
    implementation(libs.lifecycle)
    implementation(libs.activity)
    implementation(libs.icons)
    implementation(libs.animation)
    implementation(libs.foundation)
    testImplementation(libs.junit)
    debugImplementation(libs.test.manifest)
    androidTestImplementation(composeBom)
    androidTestImplementation(libs.test.ui)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.junit)
}
