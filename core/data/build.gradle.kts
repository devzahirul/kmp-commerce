plugins {
    id("commerce.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.domain)
            implementation(projects.core.network)
            implementation(projects.core.database)
            implementation(libs.kermit)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(projects.core.mockbackend)
        }
        getByName("desktopTest").dependencies { implementation(libs.sqldelight.sqlite.driver) }
        getByName("androidHostTest").dependencies { implementation(libs.sqldelight.sqlite.driver) }
        iosTest.dependencies { implementation(libs.sqldelight.native.driver) }
    }
}
