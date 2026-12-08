import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ModuleGraphRulesTest {
    private val modules = setOf(
        ":androidApp", ":shared", ":core", ":feature",
        ":core:model", ":core:common", ":core:domain", ":core:data", ":core:network", ":core:mockbackend",
        ":core:database", ":core:designsystem", ":core:navigation", ":core:testing",
        ":feature:auth", ":feature:catalog", ":feature:cart", ":feature:checkout", ":feature:orders",
    )

    private fun main(from: String, to: String) = ModuleEdge(from, to, "commonMainImplementation")

    private fun test(from: String, to: String) = ModuleEdge(from, to, "commonTestImplementation")

    private fun rules(vararg edges: ModuleEdge, libraries: List<LibraryEdge> = emptyList()) =
        ModuleGraphRules.check(modules, edges.toList(), libraries).map(Violation::rule)

    @Test
    fun `the architecture as declared in ADR-0003 passes`() {
        val violations = ModuleGraphRules.check(
            modules,
            listOf(
                main(":androidApp", ":shared"),
                main(":shared", ":core:data"),
                main(":shared", ":feature:cart"),
                main(":core:data", ":core:domain"),
                main(":core:data", ":core:network"),
                test(":core:data", ":core:testing"),
                test(":core:data", ":core:mockbackend"),
                main(":core:domain", ":core:model"),
                main(":core:domain", ":core:common"),
                test(":core:domain", ":core:testing"),
                main(":core:testing", ":core:domain"),
                main(":feature:cart", ":core:domain"),
                main(":feature:checkout", ":feature:cart"),
                main(":feature:orders", ":feature:cart"),
            ),
            listOf(
                LibraryEdge(":core:domain", "org.jetbrains.kotlinx:kotlinx-coroutines-core", "commonMainApi"),
            ),
        )
        assertEquals(emptyList(), violations)
    }

    @Test
    fun `undeclared feature to feature is rejected, in any scope`() {
        assertEquals(listOf("feature-to-feature"), rules(main(":feature:cart", ":feature:catalog")))
        assertEquals(listOf("feature-to-feature"), rules(test(":feature:auth", ":feature:orders")))
    }

    @Test
    fun `declared feature edges are directional`() {
        assertEquals(listOf("feature-to-feature"), rules(main(":feature:cart", ":feature:checkout")))
    }

    @Test
    fun `features cannot reach infrastructure in production code`() {
        ModuleGraphRules.infrastructure.forEach { infra ->
            assertEquals(listOf("feature-to-infrastructure"), rules(main(":feature:catalog", infra)), infra)
        }
        assertEquals(emptyList(), rules(test(":feature:catalog", ":core:mockbackend")))
    }

    @Test
    fun `core cannot depend on features or apps`() {
        assertEquals(listOf("core-to-upper-layer"), rules(main(":core:data", ":feature:cart")))
        assertEquals(listOf("core-to-upper-layer", "depends-on-shared"), rules(main(":core:navigation", ":shared")))
    }

    @Test
    fun `only androidApp consumes shared and nothing consumes androidApp`() {
        assertEquals(listOf("depends-on-shared"), rules(main(":feature:auth", ":shared")))
        assertTrue("depends-on-app" in rules(main(":shared", ":androidApp")))
    }

    @Test
    fun `core testing only in test scope`() {
        assertEquals(listOf("testing-in-production"), rules(main(":core:data", ":core:testing")))
        assertEquals(emptyList(), rules(ModuleEdge(":feature:cart", ":core:testing", "desktopTestImplementation")))
        assertEquals(emptyList(), rules(ModuleEdge(":core:data", ":core:testing", "androidHostTestImplementation")))
    }

    @Test
    fun `pure core depends only on the allowed core modules`() {
        assertEquals(listOf("pure-core"), rules(main(":core:domain", ":core:network")))
        assertEquals(listOf("pure-core"), rules(main(":core:model", ":core:common")))
        assertEquals(emptyList(), rules(main(":core:common", ":core:model")))
    }

    @Test
    fun `pure core stays free of framework libraries in production`() {
        val ktor = LibraryEdge(":core:domain", "io.ktor:ktor-client-core", "commonMainImplementation")
        val compose = LibraryEdge(":core:model", "org.jetbrains.compose.runtime:runtime", "commonMainApi")
        val sqlInTest = LibraryEdge(":core:domain", "app.cash.sqldelight:sqlite-driver", "desktopTestImplementation")
        val ktorInData = LibraryEdge(":core:data", "io.ktor:ktor-client-core", "commonMainImplementation")
        assertEquals(
            listOf("pure-core-library", "pure-core-library"),
            rules(libraries = listOf(ktor, compose, sqlInTest, ktorInData)),
        )
    }

    @Test
    fun `a group that merely shares a prefix is not a framework`() {
        val lookalike = LibraryEdge(":core:domain", "io.ktorx:something", "commonMainImplementation")
        assertEquals(emptyList(), rules(libraries = listOf(lookalike)))
    }

    @Test
    fun `new top-level modules must be classified`() {
        val violations = ModuleGraphRules.check(modules + ":tools:codegen", emptyList(), emptyList())
        assertEquals(listOf("unclassified-module"), violations.map(Violation::rule))
    }

    @Test
    fun `self edges added by plugins are ignored`() {
        assertEquals(emptyList(), rules(ModuleEdge(":core:model", ":core:model", "kover")))
        assertEquals(emptyList(), rules(ModuleEdge(":androidApp", ":androidApp", "debugUnitTestCompileClasspath")))
    }

    @Test
    fun `the same edge from several configurations is reported once`() {
        val e = main(":feature:cart", ":feature:catalog")
        assertEquals(listOf("feature-to-feature"), rules(e, e))
    }

    @Test
    fun `graph doc lists production edges deterministically and omits test edges`() {
        val doc = ModuleGraphDoc.render(
            listOf(
                main(":shared", ":core:data"),
                main(":androidApp", ":shared"),
                ModuleEdge(":androidApp", ":shared", "implementation"),
                test(":core:data", ":core:testing"),
                ModuleEdge(":shared", ":shared", "kover"),
            ),
        )
        assertTrue("  androidApp --> shared\n  shared --> core_data\n" in doc, doc)
        assertTrue("shared --> shared" !in doc, doc)
        assertTrue("core_testing" !in doc, doc)
        assertEquals(doc, ModuleGraphDoc.render(listOf(main(":androidApp", ":shared"), main(":shared", ":core:data"))))
    }
}
