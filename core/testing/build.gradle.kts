plugins {
    id("commerce.kmp.library")
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(projects.core.domain)
        api(libs.kotlin.test)
        api(libs.kotlinx.coroutines.test)
        api(libs.turbine)
    }
}
