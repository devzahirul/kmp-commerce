import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("commerce.kmp.compose")
}

kotlin {
    // The iOS app links this module as a static framework named "Shared".
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.model)
            implementation(projects.core.common)
            implementation(projects.core.domain)
            implementation(projects.core.network)
            implementation(projects.core.mockbackend)
            implementation(projects.core.database)
            implementation(projects.core.data)
            implementation(projects.core.designsystem)
            implementation(projects.core.navigation)
            implementation(projects.feature.auth)
            implementation(projects.feature.catalog)
            implementation(projects.feature.cart)
            implementation(projects.feature.checkout)
            implementation(projects.feature.orders)

            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.androidx.lifecycle.viewmodel.navigation3)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)
            implementation(libs.kermit)
        }
        androidMain.dependencies {
            implementation(libs.koin.android)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        getByName("desktopMain").dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutines.swing)
            implementation(libs.ktor.client.java)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
        }
        getByName("desktopTest").dependencies {
            implementation(libs.koin.test)
        }
    }
}

compose.desktop {
    application {
        mainClass = "io.github.devzahirul.commerce.shared.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "KMP Commerce"
            // Installers need a numeric MAJOR.MINOR.PATCH; the release's full semver (e.g. 1.0.0-rc.1,
            // passed by release-build.yml) is reduced to its numeric core (#49).
            val releaseVersion = providers.gradleProperty("commerce.versionName").getOrElse("1.0.0")
            packageVersion = DesktopPackageVersion.of(releaseVersion)
        }
    }
}
