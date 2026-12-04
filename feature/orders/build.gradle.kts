plugins {
    id("commerce.kmp.feature")
}

kotlin {
    sourceSets.commonMain.dependencies {
        implementation(projects.feature.cart) // reuses PriceBreakdownTable
        implementation(libs.kotlinx.datetime)
    }
}
