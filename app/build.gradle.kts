plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    val signingProps = file("../signing.properties")
    val commitHash = if (rootProject.file(".git").exists()) providers.exec {
        workingDir = rootDir
        commandLine = listOf("git", "rev-parse", "--short", "HEAD")
    }.standardOutput.asText.get().trim() else "source"
    val commitSubject = if (rootProject.file(".git").exists()) providers.exec {
        workingDir = rootDir
        commandLine = listOf("git", "log", "-1", "--pretty=%s")
    }.standardOutput.asText.get().trim() else "[release] source archive"

    namespace = "com.aistra.hail"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        val evaluationCopy = providers.gradleProperty("frostFirewallPreview").orNull == "true"
        val holdPreview = providers.gradleProperty("frostHoldPreview").orNull == "true"
        applicationId = when {
            holdPreview -> "com.aistra.hail.freezehold.stable72"
            evaluationCopy -> "com.aistra.hail.suitepreview"
            else -> "com.aistra.hail"
        }
        manifestPlaceholders["hailLauncherLabel"] = "Byfrost"
        val diagnostics = providers.gradleProperty("frostDiagnostics").orNull == "true"
        buildConfigField("boolean", "FROST_DIAGNOSTICS", diagnostics.toString())
        manifestPlaceholders["frostProfileable"] = (diagnostics || providers.gradleProperty("frostProfileable").orNull == "true").toString()
        minSdk = 26
        targetSdk = 36
        versionCode = 86
        versionName = "1.11.0-frost.28-hold.2-touch.1-backup.1-perf.1-motion.1-cache.1-ready.1-render.1-trace.1-unified.1-locklayout.1-pinmotion.1-press.1-batchheader.1-filterrail.1-scroll.1-security.1-batchvisibility.1-separated.1-cleanui.1-stateicons.1-power.1"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-g$commitHash"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (!commitSubject.startsWith("[release]")) versionNameSuffix = "-g$commitHash"
            signingConfig = if (signingProps.exists()) {
                val props = `java.util`.Properties().apply { load(signingProps.reader()) }
                signingConfigs.create("release") {
                    storeFile = file(props.getProperty("storeFile"))
                    storePassword = props.getProperty("storePassword")
                    keyAlias = props.getProperty("keyAlias")
                    keyPassword = props.getProperty("keyPassword")
                }
            } else if (providers.gradleProperty("allowUnsignedRelease").orNull == "true") {
                // Explicit opt-in for CI lint/compile-only checks; NEVER debug-sign a release.
                null
            } else null
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"
            )
        }
    }
    // Exact pre-existing release lint findings in v80-unchanged files.
    // New findings still fail lint; warnings are not suppressed.
    lint { baseline = file("lint-baseline.xml") }
    // Conservative manually authored profiles, not claimed device-generated traces.
    sourceSets.getByName("main").baselineProfiles.srcDir("src/main/profiles")

    androidResources {
        generateLocaleConfig = true
        // Do not compress the dex files, so the apk can be imported as a privileged app
        noCompress += "dex"
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
        compose = true
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}
androidComponents {
    onVariants { variant ->
        variant.outputs.forEach {
            if (it is com.android.build.api.variant.impl.VariantOutputImpl)
                it.outputFileName = "Byfrost.apk"
        }
    }
}
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}
kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":applock"))
    implementation(project(":lockintro")) // Shared press motion for the two native UI modules.
    implementation("androidx.metrics:metrics-performance:1.0.0")
    if (providers.gradleProperty("frostComposeTracing").orNull == "true")
        implementation("androidx.compose.runtime:runtime-tracing")
    compileOnly(project(":lockhidden")) // Platform AIDL stubs for R8; never packaged.
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.ui.tooling.preview)
    debugImplementation(libs.androidx.ui.tooling)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric.ktx)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.androidx.preference.ktx)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.pinyin4j)
    implementation(libs.material)
    implementation(libs.insetter)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    implementation(libs.dhizuku.api)
    implementation(libs.appiconloader)
    implementation(libs.compose.preference)
    implementation(libs.commons.text)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hiddenapibypass)
    compileOnly(libs.libxposed.api)
}

// Fail during release packaging, not IDE sync or debug-only work.
tasks.matching { it.name == "packageRelease" || it.name == "bundleRelease" || it.name == "signReleaseBundle" }.configureEach {
    doFirst {
        check(file("../signing.properties").isFile || providers.gradleProperty("allowUnsignedRelease").orNull == "true") {
            "Release signing.properties is required. For an explicitly unsigned CI-only build use -PallowUnsignedRelease=true."
        }
    }
}
