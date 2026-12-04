// build-logic is an *included build* (not buildSrc): changing a convention plugin
// only invalidates projects that apply it, and it is configuration-cache friendly.
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    versionCatalogs {
        create("libs") { from(files("../gradle/libs.versions.toml")) }
    }
}

rootProject.name = "build-logic"
include(":convention")
