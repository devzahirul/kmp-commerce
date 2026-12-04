plugins {
    id("commerce.android.application")
}

android {
    namespace = "io.github.devzahirul.commerce.android"
    defaultConfig {
        applicationId = "io.github.devzahirul.commerce"
        versionCode = providers.gradleProperty("commerce.versionCode").map(String::toInt).getOrElse(1)
        versionName = providers.gradleProperty("commerce.versionName").getOrElse("0.1.0")
    }
    buildFeatures {
        buildConfig = true
    }

    // Release signing comes from CI secrets (see .github/workflows/release.yml); never from the repo.
    val keystorePath = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").get()
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }
}

dependencies {
    implementation(projects.shared)
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.ui)
    implementation(project.dependencies.platform(libs.koin.bom))
    implementation(libs.koin.android)
}
