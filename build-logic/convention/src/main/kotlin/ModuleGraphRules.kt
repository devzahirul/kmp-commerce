/**
 * The module-boundary rules of ADR-0003, as a pure function of the dependency graph (issue #43).
 *
 * Kept free of Gradle types so every rule is unit-tested directly; [ModuleGraphConventionPlugin]
 * only collects the graph from the real build and hands it here.
 */

/** A project-to-project dependency declared in [configuration], e.g. `commonMainImplementation`. */
data class ModuleEdge(val from: String, val to: String, val configuration: String) {
    /** KMP/Android test configurations all carry "test" (commonTest*, desktopTest*, androidHostTest*). */
    val isTestScope: Boolean get() = configuration.contains("test", ignoreCase = true)

    override fun toString() = "$from -> $to ($configuration)"
}

/** A dependency on an external library, `group:name`, declared in [configuration]. */
data class LibraryEdge(val from: String, val module: String, val configuration: String) {
    val isTestScope: Boolean get() = configuration.contains("test", ignoreCase = true)

    override fun toString() = "$from -> $module ($configuration)"
}

data class Violation(val rule: String, val edge: String, val fix: String) {
    override fun toString() = "[$rule] $edge\n    fix: $fix"
}

object ModuleGraphRules {
    private const val APP = ":androidApp"
    private const val SHARED = ":shared"
    private const val TESTING = ":core:testing"

    /** Feature-to-feature edges ADR-0003 explicitly declares (both reuse cart's PriceBreakdownTable). */
    val declaredFeatureEdges: Set<Pair<String, String>> = setOf(
        ":feature:checkout" to ":feature:cart",
        ":feature:orders" to ":feature:cart",
    )

    /** Infrastructure a screen must never reach: features see repositories only through :core:domain. */
    val infrastructure: Set<String> = setOf(":core:data", ":core:network", ":core:database", ":core:mockbackend")

    /** The pure core: domain types and use cases. They may depend only on each other. */
    private val pureCoreAllowed: Map<String, Set<String>> = mapOf(
        ":core:model" to emptySet(),
        ":core:common" to setOf(":core:model"),
        ":core:domain" to setOf(":core:model", ":core:common"),
    )

    /** Library groups that would tie the pure core to I/O, persistence or UI. */
    val frameworkGroups: List<String> = listOf(
        "io.ktor",
        "app.cash.sqldelight",
        "androidx.compose",
        "org.jetbrains.compose",
        "androidx.sqlite",
        "androidx.room",
    )

    fun check(modules: Set<String>, edges: List<ModuleEdge>, libraries: List<LibraryEdge>): List<Violation> =
        buildList {
            modules.filterNot(::isClassified).sorted().forEach { module ->
                add(
                    Violation(
                        "unclassified-module",
                        module,
                        "put the module under :core: or :feature:, or add a rule for it in ModuleGraphRules",
                    ),
                )
            }
            // Plugins add self-edges to internal configurations (AGP test classpaths, Kover's aggregation):
            // a module depending on itself is never a boundary question.
            edges.distinct().filter { it.from != it.to }.sortedBy(ModuleEdge::toString)
                .forEach { edge -> addAll(checkEdge(edge)) }
            libraries.distinct().sortedBy(LibraryEdge::toString).forEach { lib -> checkLibrary(lib)?.let(::add) }
        }

    private fun checkEdge(e: ModuleEdge): List<Violation> = buildList {
        val (from, to) = e
        if (isFeature(from) && isFeature(to) && (from to to) !in declaredFeatureEdges) {
            add(
                Violation(
                    "feature-to-feature",
                    e.toString(),
                    "navigate via route keys in :core:navigation and move shared UI to :core:designsystem; " +
                        "a deliberate exception needs an ADR-0003 update and an entry in declaredFeatureEdges",
                ),
            )
        }
        if (isFeature(from) && to in infrastructure && !e.isTestScope) {
            add(
                Violation(
                    "feature-to-infrastructure",
                    e.toString(),
                    "depend on the repository interface or use case in :core:domain; :shared binds the implementation",
                ),
            )
        }
        if (isCore(from) && (isFeature(to) || to == SHARED || to == APP)) {
            add(Violation("core-to-upper-layer", e.toString(), "core modules must not know about features or apps"))
        }
        if (to == APP) {
            add(Violation("depends-on-app", e.toString(), ":androidApp is an entry point; nothing may depend on it"))
        }
        if (to == SHARED && from != APP) {
            add(Violation("depends-on-shared", e.toString(), "only :androidApp may consume :shared"))
        }
        if (to == TESTING && !e.isTestScope) {
            add(
                Violation(
                    "testing-in-production",
                    e.toString(),
                    "declare :core:testing in a test source set (commonTest.dependencies { ... })",
                ),
            )
        }
        val allowed = pureCoreAllowed[from]
        if (allowed != null && to !in allowed && !(e.isTestScope && to == TESTING)) {
            add(
                Violation(
                    "pure-core",
                    e.toString(),
                    "$from may only depend on ${allowed.ifEmpty { setOf("nothing") }.sorted().joinToString()}",
                ),
            )
        }
    }

    private fun checkLibrary(lib: LibraryEdge): Violation? {
        if (lib.from !in pureCoreAllowed || lib.isTestScope) return null
        val group = lib.module.substringBefore(':')
        val framework = frameworkGroups.firstOrNull { group == it || group.startsWith("$it.") } ?: return null
        return Violation(
            "pure-core-library",
            lib.toString(),
            "${lib.from} must stay free of $framework: put this behind an interface in :core:domain " +
                "and implement it in :core:data/:core:network/:core:database",
        )
    }

    private fun isFeature(path: String) = path.startsWith(":feature:")

    private fun isCore(path: String) = path.startsWith(":core:")

    private fun isClassified(path: String) =
        isFeature(path) || isCore(path) || path == SHARED || path == APP || path == ":core" || path == ":feature"
}
