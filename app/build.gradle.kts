plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.cvs.launch"
    compileSdk = 35

    // Release signing config - auto-generated keystore
    val releaseKeystore = file("../cvs-launcher-release.keystore")
    val releaseStorePassword = "cvslauncher123"
    val releaseKeyAlias = "cvs-launcher"
    val releaseKeyPassword = "cvslauncher123"

    signingConfigs {
        create("release") {
            storeFile = releaseKeystore
            storePassword = releaseStorePassword
            keyAlias = releaseKeyAlias
            keyPassword = releaseKeyPassword
        }
    }

    defaultConfig {
        applicationId = "com.cvs.launch"
        minSdk = 26
        targetSdk = 35
        versionCode = providers.gradleProperty("cvs.version.code").getOrElse("7").toInt()
        versionName = providers.gradleProperty("cvs.version.name").getOrElse("1.0.7")

        buildConfigField(
            "String",
            "GITHUB_REPO",
            "\"${providers.gradleProperty("cvs.github.repo").getOrElse("rcvs38/CVS-LAUNCH")}\""
        )
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ""
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "META-INF/DEPENDENCIES",
            "META-INF/LICENSE*",
            "META-INF/NOTICE*"
        )
    }

    lint {
        // Split-screen uses reflective, best-effort access to hidden windowing APIs.
        // Every call is guarded and falls back to a normal fullscreen launch.
        disable += setOf("BlockedPrivateApi", "DiscouragedPrivateApi")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.security.crypto)
    implementation(libs.kotlinx.coroutines.android)
}
