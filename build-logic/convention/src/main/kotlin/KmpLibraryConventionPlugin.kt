import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Baseline for every shared module.
 *
 * Targets: Android (AGP 9 KMP library plugin), JVM desktop, iOS device + Apple-silicon simulator.
 * - iosX64 is intentionally dropped: Intel simulators are a shrinking population and each target
 *   costs a full Kotlin/Native compilation in CI.
 * - The JVM "desktop" target doubles as the fast test target: commonTest (including Compose UI
 *   tests) runs on the JVM in seconds on a Linux runner; iOS runs the *same* tests on macOS.
 */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("kotlin-multiplatform"))
        pluginManager.apply(libs.pluginId("android-kmp-library"))

        extensions.configure<KotlinMultiplatformExtension> {
            targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
                namespace = derivedNamespace
                compileSdk {
                    version = release(libs.version("android-compileSdk").toInt()) {
                        minorApiLevel = libs.version("android-compileSdkMinor").toInt()
                    }
                }
                minSdk = libs.version("android-minSdk").toInt()
                compilerOptions { jvmTarget.set(JvmTarget.fromTarget(libs.version("jvmTarget"))) }
                // Runs commonTest on the Android JVM flavour too: catches androidMain `actual` bugs cheaply.
                withHostTest {}
            }

            jvm("desktop") {
                compilerOptions { jvmTarget.set(JvmTarget.fromTarget(libs.version("jvmTarget"))) }
            }

            iosArm64()
            iosSimulatorArm64()

            compilerOptions {
                // Warnings are bugs that have not happened yet; CI must not let them accumulate.
                allWarningsAsErrors.set(providers.gradleProperty("commerce.warningsAsErrors").map(String::toBoolean).orElse(true))
                freeCompilerArgs.addAll(
                    "-Xexpect-actual-classes",
                    "-Xconsistent-data-class-copy-visibility",
                )
                optIn.addAll(
                    "kotlinx.coroutines.ExperimentalCoroutinesApi",
                    "kotlin.time.ExperimentalTime",
                )
            }

            sourceSets.getByName("commonMain").dependencies {
                implementation(libs.lib("kotlinx-coroutines-core"))
            }
            sourceSets.getByName("commonTest").dependencies {
                implementation(libs.lib("kotlin-test"))
                implementation(libs.lib("kotlinx-coroutines-test"))
                implementation(libs.lib("turbine"))
            }
        }

        // Keep javac in lock-step with kotlinc's jvmTarget (KGP validates they match).
        tasks.withType<JavaCompile>().configureEach {
            sourceCompatibility = libs.version("jvmTarget")
            targetCompatibility = libs.version("jvmTarget")
        }

        tasks.withType<Test>().configureEach {
            testLogging {
                events("failed", "skipped")
                exceptionFormat = TestExceptionFormat.FULL
                showStandardStreams = providers.gradleProperty("commerce.showTestOutput").isPresent
            }
        }
    }
}
