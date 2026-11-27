pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "buscore-mobile"

include(":app")
include(":core:model", ":core:domain", ":core:data", ":core:network", ":core:designsystem")
include(":core:security", ":core:database", ":core:upload", ":core:audio")
include(":feature:home", ":feature:auth", ":feature:library", ":feature:session", ":feature:record", ":feature:update", ":feature:knowledge", ":feature:study", ":feature:photos")
include(":konsist")
