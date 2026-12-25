pluginManagement {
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
rootProject.name = "Hail"
include(":app")

include(":applock", ":lockintro", ":lockpattern", ":lockhidden")

// Opt-in device performance harness, excluded from ordinary production builds.
if (providers.gradleProperty("frostBenchmark").orNull == "true") {
    include(":macrobenchmark")
    project(":macrobenchmark").projectDir = file("verification/macrobenchmark")
}
