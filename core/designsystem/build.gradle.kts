plugins {
    id("commerce.kmp.compose")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.model)
            api(libs.compose.material3)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)
        }
    }
}
