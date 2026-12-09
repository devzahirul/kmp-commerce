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
    alias(libs.plugins.test.retry) apply false
    alias(libs.plugins.kover)
    // ADR-0003 module boundaries: `verifyModuleGraph` (part of `check`) and `writeModuleGraph` (#43).
    id("commerce.module-graph")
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

// Flaky-test policy (#41). On CI a failed test is retried once to *classify* it, never to pass:
// failOnPassedAfterRetry keeps the build red, and the report marks the test as flaky instead of as a
// regression. Retrying to green would hide real races in the debounce, idempotency and flow code.
// Locally there are no retries, so a failure shows at once. mergeReruns writes a retried test as one
// <testcase> with <flakyFailure>/<rerunFailure> children, which .github/scripts/junit_report.py reads.
val isCi = providers.environmentVariable("CI").isPresent
subprojects {
    apply(plugin = "org.gradle.test-retry")
    tasks.withType<Test>().configureEach {
        extensions.configure<org.gradle.testretry.TestRetryTaskExtension> {
            maxRetries.set(if (isCi) 1 else 0)
            // More than 5 failures means a broken build, not flakiness: don't spend CI time retrying.
            maxFailures.set(5)
            failOnPassedAfterRetry.set(true)
        }
    }
    tasks.withType<AbstractTestTask>().configureEach {
        reports.junitXml.mergeReruns.set(true)
    }
}

// Aggregated coverage across all non-UI-shell modules. The gate is enforced in CI (`koverVerify`).
dependencies {
    listOf(
        ":core:model", ":core:common", ":core:domain", ":core:network", ":core:mockbackend",
        ":core:database", ":core:data", ":core:navigation",
        ":feature:auth", ":feature:catalog", ":feature:cart", ":feature:checkout", ":feature:orders",
    ).forEach { kover(project(it)) }
}

// Generated code and composables are excluded (they are covered by UI tests, and Kover's line metrics
// for Compose lambdas are noisy), so the gates hold business logic. The aggregate gate and the
// per-module reports share this list, so both measure the same code (#42).
val coverageExcludedClasses = arrayOf("*.BuildConfig", "*ComposableSingletons*", "*.generated.*", "*Database*Impl*")
val coverageExcludedAnnotations = arrayOf("androidx.compose.runtime.Composable")

// Per-module line-coverage floors (#42). They ratchet: each is coverage measured in CI (run 48244822667),
// rounded down, raised when coverage improves, and never lowered without an ADR. Each module's
// `koverVerify` checks its own floor, so a module can't hide behind the aggregate.
// - A module's own report counts only its own tests. That's why model/common/database sit far below
//   the 94.8% aggregate, where other modules' tests cover them; they are raised as their tests grow.
// - Capped at 98: a floor of 100 turns any single uncovered line into a red build.
// - :core:testing has none: it's test-support code with no tests of its own.
val coverageFloors: Map<String, Int> = mapOf(
    ":core:common" to 52,
    ":core:data" to 98,
    ":core:database" to 34,
    ":core:designsystem" to 85,
    ":core:domain" to 98,
    ":core:mockbackend" to 95,
    ":core:model" to 64,
    ":core:navigation" to 91,
    ":core:network" to 83,
    ":feature:auth" to 95,
    ":feature:cart" to 92,
    ":feature:catalog" to 92,
    ":feature:checkout" to 91,
    ":feature:orders" to 93,
    ":shared" to 83,
)

subprojects {
    plugins.withId("org.jetbrains.kotlin.multiplatform") {
        apply(plugin = "org.jetbrains.kotlinx.kover")
        extensions.configure<kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension> {
            reports {
                filters {
                    excludes {
                        classes(*coverageExcludedClasses)
                        annotatedBy(*coverageExcludedAnnotations)
                    }
                }
                coverageFloors[path]?.let { floor ->
                    verify {
                        rule("Module line coverage floor") { minBound(floor) }
                    }
                }
            }
        }
    }
}

kover {
    reports {
        filters {
            excludes {
                classes(*coverageExcludedClasses)
                annotatedBy(*coverageExcludedAnnotations)
            }
        }
        verify {
            rule("Minimum line coverage") {
                minBound(85)
            }
        }
    }
}
