// Root project: declares plugin versions once (apply false) so every module shares one classloader,
// and wires repo-wide quality gates (formatting, static analysis, coverage). See docs/adr/0010-quality-gates-and-ci-cd.md.
plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.sqldelight) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover)
}

val ktlintVersion = libs.versions.ktlint.cli.get()

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        version.set(ktlintVersion)
        filter {
            exclude { it.file.path.contains("/build/") }
        }
    }
    apply(plugin = "dev.detekt")
    configure<dev.detekt.gradle.extensions.DetektExtension> {
        buildUponDefaultConfig.set(true)
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        parallel.set(true)
    }
    // Detekt 2's `detekt` task does not cover KMP source sets: without this it silently checks nothing
    // (verified: it passed while the per-source-set tasks reported 300+ findings). Wire every per-source-set task into it.
    tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
        exclude { it.file.path.contains("${File.separator}build${File.separator}") } // generated sources
    }
    tasks.named("detekt") {
        dependsOn(tasks.withType<dev.detekt.gradle.Detekt>().matching { it.name.endsWith("SourceSet") })
    }
    tasks.matching { it.name == "check" }.configureEach { dependsOn("detekt") }
}

// Aggregated coverage across all non-UI-shell modules. The gate is enforced in CI (`koverVerify`).
dependencies {
    listOf(
        ":core:model", ":core:common", ":core:domain", ":core:network", ":core:mockbackend",
        ":core:database", ":core:data", ":core:navigation",
        ":feature:auth", ":feature:catalog", ":feature:cart", ":feature:checkout", ":feature:orders",
    ).forEach { kover(project(it)) }
}

subprojects {
    plugins.withId("org.jetbrains.kotlin.multiplatform") {
        apply(plugin = "org.jetbrains.kotlinx.kover")
    }
}

kover {
    reports {
        filters {
            excludes {
                // Generated code and composables (covered by UI tests, but Kover's line metrics
                // for Compose lambdas are noisy). Business logic is held to the gate.
                classes("*.BuildConfig", "*ComposableSingletons*", "*.generated.*", "*Database*Impl*")
                annotatedBy("androidx.compose.runtime.Composable")
            }
        }
        verify {
            rule("Minimum line coverage") {
                minBound(85)
            }
        }
    }
}
