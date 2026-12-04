plugins {
    id("commerce.android.application")
}

android {
    namespace = "io.github.devzahirul.commerce.android"
    defaultConfig {
        applicationId = "io.github.devzahirul.commerce"
        versionCode = 1
        versionName = "0.1.0"
    }
}

dependencies {
    implementation(projects.shared)
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.ui)
}
