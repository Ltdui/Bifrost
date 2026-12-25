plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.mrhwsn.composelock"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 26

        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.lock.androidx.core.ktx)
    implementation(libs.lock.androidx.lifecycle.runtime.ktx)
    implementation(libs.lock.androidx.activity.compose)
    implementation(platform(libs.lock.androidx.compose.bom))
    implementation(libs.lock.androidx.ui.tooling.preview)
    implementation(libs.lock.androidx.material3)
    implementation(libs.lock.androidx.material.icons.core)
    implementation(libs.lock.androidx.material.icons.extended)

    debugImplementation(libs.lock.androidx.ui.tooling)
    debugImplementation(libs.lock.androidx.ui.test.manifest)
}
