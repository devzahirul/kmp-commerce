plugins {
    `kotlin-dsl`
}

group = "io.github.devzahirul.commerce.buildlogic"

// Build with whatever JDK runs Gradle (CI: 21) but emit Java 17 bytecode – no toolchain download needed.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    // compileOnly: the real plugin versions come from the root build's plugin classpath,
    // so there is exactly one copy of AGP/KGP on the classpath at configuration time.
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.compose.gradle.plugin)
    compileOnly(libs.compose.compiler.gradle.plugin)

    testImplementation(kotlin("test-junit"))
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id = "commerce.kmp.library"
            implementationClass = "KmpLibraryConventionPlugin"
        }
        register("kmpCompose") {
            id = "commerce.kmp.compose"
            implementationClass = "KmpComposeConventionPlugin"
        }
        register("kmpFeature") {
            id = "commerce.kmp.feature"
            implementationClass = "KmpFeatureConventionPlugin"
        }
        register("moduleGraph") {
            id = "commerce.module-graph"
            implementationClass = "ModuleGraphConventionPlugin"
        }
        register("androidApplication") {
            id = "commerce.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
    }
}
