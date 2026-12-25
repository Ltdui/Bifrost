// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
}

// Host policy tests use the compiler bundled in this pinned Gradle distribution.
tasks.register<Exec>("verifyPolicy") {
    group = "verification"
    workingDir(rootDir)
    environment("BYFROST_GRADLE_LIB", gradle.gradleHomeDir!!.resolve("lib").absolutePath)
    environment("JAVA_HOME", System.getProperty("java.home"))
    commandLine("bash", "verification/run_policy_checks.sh")
}
