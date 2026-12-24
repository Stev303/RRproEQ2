// Rr Pro EQ — settings.gradle.kts
pluginManagement {
    repositories {
        google { allowNonGradle = true }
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
rootProject.name = "RrProEQ"
include(":app")
