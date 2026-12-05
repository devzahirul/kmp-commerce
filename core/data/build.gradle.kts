plugins {
    id("commerce.kmp.library")
}

kotlin {
    // SQLDelight's native driver binds the system SQLite. Its plugin adds `-lsqlite3` only to binaries
    // of :core:database, so this module's iOS test executables must link it themselves
    // (otherwise: "Undefined symbols _sqlite3_*" at link time, found by the first macOS CI run).
    targets.withType<org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget>().configureEach {
        binaries.all { linkerOpts("-lsqlite3") }
    }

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
