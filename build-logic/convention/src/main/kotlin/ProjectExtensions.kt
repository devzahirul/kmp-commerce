import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.lib(alias: String): Provider<MinimalExternalModuleDependency> =
    findLibrary(alias).orElseThrow { IllegalArgumentException("Unknown library alias '$alias' in libs.versions.toml") }

internal fun VersionCatalog.version(alias: String): String =
    findVersion(alias).orElseThrow { IllegalArgumentException("Unknown version alias '$alias'") }.requiredVersion

internal fun VersionCatalog.pluginId(alias: String): String =
    findPlugin(alias).orElseThrow { IllegalArgumentException("Unknown plugin alias '$alias'") }.get().pluginId

/**
 * Derives a unique Android namespace from the Gradle path so module authors never hand-write one:
 * `:core:network` -> `io.github.devzahirul.commerce.core.network`.
 */
internal val Project.derivedNamespace: String
    get() = "io.github.devzahirul.commerce" + path.replace(':', '.').replace('-', '_')
