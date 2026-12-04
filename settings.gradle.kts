pluginManagement {
    includeBuild("build-logic")
    repositories {
        // Content filtering: only ask Google's repo for Google artifacts. Faster resolution and
        // a smaller supply-chain surface (dependency-confusion protection).
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // Modules may not declare their own repositories: one place to audit.
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "kmp-commerce"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":androidApp")
include(":shared")

include(":core:model")
include(":core:common")
include(":core:domain")
include(":core:network")
include(":core:mockbackend")
include(":core:database")
include(":core:data")
include(":core:designsystem")
include(":core:navigation")
include(":core:testing")

include(":feature:auth")
include(":feature:catalog")
include(":feature:cart")
include(":feature:checkout")
include(":feature:orders")
