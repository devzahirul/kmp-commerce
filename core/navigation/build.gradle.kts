plugins {
    id("commerce.kmp.compose")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(libs.androidx.navigation3.ui)
        implementation(libs.kotlinx.serialization.json)
    }
}
