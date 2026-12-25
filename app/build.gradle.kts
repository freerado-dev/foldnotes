plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.foldnotes.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.foldnotes.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 12
        versionName = "0.12.0"
        // Galaxy Z Fold 8 is arm64; skipping other ABIs keeps ML Kit's native code small.
        ndk {
            abiFilters += "arm64-v8a"
            // Only for the emulator check in GitHub Actions.
            if (project.hasProperty("emulator")) abiFilters += "x86_64"
        }
    }
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "foldnotes"
            keyAlias = "foldnotes"
            keyPassword = "foldnotes"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    lint { checkReleaseBuilds = false }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.play.services)
    implementation(libs.mlkit.digital.ink)
    implementation(libs.play.services.auth)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
