plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.ivan3101.plain"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "io.github.ivan3101.plain"
        minSdk = 26
        targetSdk = 37
        // versionName: what people see; matches the git tag (v0.5.0). versionCode: must go up
        // by at least 1 with every release, so Android knows which build is newer.
        versionCode = 7
        versionName = "0.5.0"

    }

    buildTypes {
        release {
            // Plain is a personal app, never published to the Play Store, so release
            // builds reuse the automatic debug key instead of a private release key.
            signingConfig = signingConfigs.getByName("debug")
            // Shrink and optimise the whole app with R8 (release builds only).
            // The template limited R8 to some packages (packageScope), which broke
            // class access between optimised and unoptimised code and crashed on launch.
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.tv.material)
    // Palette: finds the main colours in a picture (used to tint the tile behind small app logos).
    implementation(libs.androidx.palette)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}