import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.compiler)
    id("dev.rikka.tools.refine") version "4.4.0"
}

android {
    namespace = "dev.pranav.applock"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("proguard-rules.pro")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin.compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }


}

dependencies {
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    implementation(project(":lockintro"))
    implementation(libs.lock.androidx.core.ktx)
    implementation(libs.lock.androidx.lifecycle.runtime.ktx)
    implementation(libs.lock.androidx.activity.compose)
    implementation(libs.lock.androidx.activity.ktx)
    implementation(libs.lock.androidx.fragment.ktx)
    implementation(platform(libs.lock.androidx.compose.bom))
    implementation(libs.lock.androidx.ui.tooling.preview)
    implementation(libs.lock.androidx.material3)
    implementation(libs.lock.androidx.biometric)
    implementation(libs.lock.androidx.material.icons.core)
    implementation(libs.lock.androidx.material.icons.extended)
    implementation(libs.lock.androidx.navigation.compose)

    implementation(libs.lock.shizuku.api)
    implementation(libs.lock.shizuku.provider)
    implementation(libs.lock.refine.runtime)
    compileOnly(project(":lockhidden"))
    implementation(libs.lock.hiddenapibypass)
    implementation(project(":lockpattern"))



    debugImplementation(libs.lock.androidx.ui.tooling)
    debugImplementation(libs.lock.androidx.ui.test.manifest)
}
