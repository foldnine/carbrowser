import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Optional stable signing key, provided by CI from repository secrets that the
// owner creates (see docs/ANDROID.md). Without it, builds use the debug key.
// No key material is ever stored in this repository.
val stableKeystore: String? = System.getenv("CB_KEYSTORE_FILE")

android {
    namespace = "dev.foldnine.carbrowser"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.foldnine.carbrowser"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }

    signingConfigs {
        if (stableKeystore != null) {
            create("stable") {
                storeFile = file(requireNotNull(stableKeystore))
                storePassword = System.getenv("CB_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("CB_KEY_ALIAS")
                keyPassword = System.getenv("CB_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            if (stableKeystore != null) signingConfig = signingConfigs.getByName("stable")
        }
        release {
            isMinifyEnabled = false
            if (stableKeystore != null) signingConfig = signingConfigs.getByName("stable")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.car.app)

    testImplementation(libs.junit)
}
