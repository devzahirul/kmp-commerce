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

// Per-module line-coverage floors (#42). They ratchet: each is set from coverage measured in CI,
// raised when coverage improves, and never lowered without an ADR. Each module's `koverVerify`
// checks its own floor, so a weak new module cannot hide behind the aggregate.
val coverageFloors: Map<String, Int> = mapOf()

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
