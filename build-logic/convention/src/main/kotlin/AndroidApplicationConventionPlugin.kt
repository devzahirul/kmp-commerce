import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Android app shell. AGP 9 compiles Kotlin itself, so no `kotlin-android` plugin is applied. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("android-application"))
        pluginManager.apply(libs.pluginId("compose-compiler"))

        extensions.configure<ApplicationExtension> {
            compileSdk {
                version = release(libs.version("android-compileSdk").toInt()) {
                    minorApiLevel = libs.version("android-compileSdkMinor").toInt()
                }
            }
            defaultConfig {
                minSdk = libs.version("android-minSdk").toInt()
                targetSdk = libs.version("android-targetSdk").toInt()
            }
            val jvm = JavaVersion.toVersion(libs.version("jvmTarget"))
            compileOptions {
                sourceCompatibility = jvm
                targetCompatibility = jvm
            }
            lint {
                warningsAsErrors = false
                abortOnError = true
                checkDependencies = true
            }
        }
    }
}
