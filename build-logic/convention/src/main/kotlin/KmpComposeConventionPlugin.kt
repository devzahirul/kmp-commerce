import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/** Adds Compose Multiplatform UI + UI-test support on top of [KmpLibraryConventionPlugin]. */
class KmpComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("commerce.kmp.library")
        pluginManager.apply(libs.pluginId("compose-multiplatform"))
        pluginManager.apply(libs.pluginId("compose-compiler"))

        extensions.configure<KotlinMultiplatformExtension> {
            targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
                // Required so Compose Multiplatform resources are packaged into the Android AAR.
                androidResources { enable = true }
            }
            // Every compose module has material3 on the classpath, so this opt-in always resolves.
            compilerOptions.optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
            sourceSets.getByName("commonMain").dependencies {
                implementation(libs.lib("compose-runtime"))
                implementation(libs.lib("compose-foundation"))
                implementation(libs.lib("compose-material3"))
                implementation(libs.lib("compose-ui"))
                implementation(libs.lib("compose-components-resources"))
                implementation(libs.lib("compose-ui-tooling-preview"))
            }
            sourceSets.getByName("commonTest").dependencies {
                implementation(libs.lib("compose-ui-test"))
            }
        }

        extensions.configure<ComposeCompilerGradlePluginExtension> {
            // Stability report output lets reviewers catch accidental unstable parameters
            // (the #1 cause of unnecessary recomposition) – run with -Pcommerce.composeReports=true.
            if (providers.gradleProperty("commerce.composeReports").isPresent) {
                reportsDestination.set(layout.buildDirectory.dir("compose_compiler"))
                metricsDestination.set(layout.buildDirectory.dir("compose_compiler"))
            }
        }

        dependencies {
            add("androidRuntimeClasspath", libs.lib("compose-ui-tooling"))
        }
    }
}
