import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType

/**
 * Applied to the root project. It enforces ADR-0003's module boundaries in the build (issue #43):
 * - `verifyModuleGraph`, wired into `check`, fails on any [ModuleGraphRules] violation and when
 *   [GRAPH_DOC] no longer matches the build;
 * - `writeModuleGraph` regenerates [GRAPH_DOC], a Mermaid diagram of the production dependencies.
 *
 * The graph is read from *declared* dependencies (nothing is resolved), when the task graph is
 * built. The tasks only see plain strings, so they are configuration-cache compatible.
 */
class ModuleGraphConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        require(target == target.rootProject) { "commerce.module-graph applies to the root project only" }
        target.pluginManager.apply("base")

        val modules = target.provider { target.subprojects.map(Project::getPath).toSet() }
        val edges = target.provider { collectEdges(target).map(::encode) }
        val libraries = target.provider { collectLibraries(target).map(::encode) }
        val doc = target.layout.projectDirectory.file(GRAPH_DOC)

        val verify = target.tasks.register<VerifyModuleGraphTask>("verifyModuleGraph") {
            group = "verification"
            description = "Fails if a module dependency breaks ADR-0003's boundaries or $GRAPH_DOC is stale."
            this.modules.set(modules)
            this.edges.set(edges)
            this.libraries.set(libraries)
            // A file collection (not @InputFile) so a missing doc is an input too: it is reported as stale.
            committedGraph.from(doc)
            report.set(target.layout.buildDirectory.file("reports/module-graph/verify.txt"))
        }
        val write = target.tasks.register<WriteModuleGraphTask>("writeModuleGraph") {
            group = "documentation"
            description = "Regenerates $GRAPH_DOC from the build's declared module dependencies."
            this.edges.set(edges)
            output.set(doc)
        }
        verify.configure { mustRunAfter(write) }
        target.tasks.named("check") { dependsOn(verify) }
    }

    // Only *declarable* configurations (implementation, api, compileOnly, ... : neither resolvable nor
    // consumable) hold what a developer wrote in a build file. Classpaths extend from them, and plugins
    // add internal entries to resolvable ones, so reading those would duplicate edges or invent them.
    private fun Project.declarableConfigurations() =
        configurations.filter { !it.isCanBeResolved && !it.isCanBeConsumed }

    private fun collectEdges(root: Project): List<ModuleEdge> = root.subprojects.flatMap { p ->
        p.declarableConfigurations().flatMap { c ->
            c.dependencies.withType<ProjectDependency>().map { ModuleEdge(p.path, it.path, c.name) }
        }
    }

    private fun collectLibraries(root: Project): List<LibraryEdge> = root.subprojects.flatMap { p ->
        p.declarableConfigurations().flatMap { c ->
            c.dependencies.withType<ExternalModuleDependency>().map {
                LibraryEdge(p.path, "${it.group}:${it.name}", c.name)
            }
        }
    }

    companion object {
        const val GRAPH_DOC = "docs/architecture/module-graph.md"
    }
}

internal const val SEP = "|"

internal fun encode(e: ModuleEdge) = listOf(e.from, e.to, e.configuration).joinToString(SEP)

internal fun encode(e: LibraryEdge) = listOf(e.from, e.module, e.configuration).joinToString(SEP)

internal fun decodeEdge(s: String) = s.split(SEP).let { (a, b, c) -> ModuleEdge(a, b, c) }

internal fun decodeLibrary(s: String) = s.split(SEP).let { (a, b, c) -> LibraryEdge(a, b, c) }

@CacheableTask
abstract class VerifyModuleGraphTask : DefaultTask() {
    @get:Input abstract val modules: SetProperty<String>

    @get:Input abstract val edges: ListProperty<String>

    @get:Input abstract val libraries: ListProperty<String>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val committedGraph: ConfigurableFileCollection

    @get:OutputFile abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val moduleEdges = edges.get().map(::decodeEdge)
        val problems = ModuleGraphRules.check(modules.get(), moduleEdges, libraries.get().map(::decodeLibrary))
            .map(Violation::toString)
            .toMutableList()

        val expected = ModuleGraphDoc.render(moduleEdges)
        val committed = committedGraph.singleFile.takeIf { it.exists() }?.readText()
        if (committed != expected) {
            problems += "[stale-graph-doc] ${ModuleGraphConventionPlugin.GRAPH_DOC} does not match the build\n" +
                "    fix: run ./gradlew writeModuleGraph and commit the result"
        }

        report.get().asFile.writeText(problems.joinToString("\n").ifEmpty { "OK" } + "\n")
        if (problems.isNotEmpty()) {
            throw GradleException(
                "Module boundary check failed (ADR-0003, ModuleGraphRules.kt):\n\n" + problems.joinToString("\n\n"),
            )
        }
    }
}

@CacheableTask
abstract class WriteModuleGraphTask : DefaultTask() {
    @get:Input abstract val edges: ListProperty<String>

    @get:OutputFile abstract val output: RegularFileProperty

    @TaskAction
    fun write() {
        val file = output.get().asFile
        file.parentFile.mkdirs()
        file.writeText(ModuleGraphDoc.render(edges.get().map(::decodeEdge)))
    }
}

/** Renders production (non-test) module dependencies as a Mermaid flowchart, deterministically. */
object ModuleGraphDoc {
    fun render(edges: List<ModuleEdge>): String {
        val production = edges.filter { !it.isTestScope && it.from != it.to }.map { it.from to it.to }.distinct()
            .sortedWith(compareBy({ it.first }, { it.second }))
        fun id(path: String) = path.trimStart(':').replace(':', '_')
        return buildString {
            appendLine("# Module graph")
            appendLine()
            appendLine("<!-- Generated by `./gradlew writeModuleGraph`. Do not edit by hand:")
            appendLine("     `verifyModuleGraph` (part of `check`) fails when this file is stale.")
            appendLine("     Rules: ADR-0003 and build-logic/convention/src/main/kotlin/ModuleGraphRules.kt. -->")
            appendLine()
            appendLine("Production dependencies only (test-only edges such as `:core:testing` are omitted).")
            appendLine()
            appendLine("```mermaid")
            appendLine("flowchart TD")
            production.flatMap { listOf(it.first, it.second) }.distinct().sorted().forEach {
                appendLine("  ${id(it)}[\"$it\"]")
            }
            production.forEach { (from, to) -> appendLine("  ${id(from)} --> ${id(to)}") }
            appendLine("```")
        }
    }
}
