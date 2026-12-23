plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "ph.lakbay.medals"
    compileSdk = 36

    defaultConfig {
        applicationId = "ph.lakbay.medals"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        // Newer-version notices are not defects; dependency updates are reviewed by hand.
        disable += "GradleDependency"
        disable += "AndroidGradlePluginVersion"
        disable += "NewerVersionAvailable"
        // The spec fixes targetSdk at 36 even though a newer SDK is installed.
        disable += "OldTargetApi"
        // androidx.lifecycle ships a lint jar this AGP cannot load; lint reports it as an error, not a code defect.
        disable += "ObsoleteLintCustomCheck"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

// Local debug tools in the git-ignored devtools/ folder. A checkout without the folder builds as before.
val devtools = rootProject.file("devtools")
if (devtools.isDirectory) {
    androidComponents {
        onVariants(selector().withBuildType("debug")) { variant ->
            variant.sources.kotlin?.addStaticSourceDirectory(devtools.resolve("kotlin").path)
            variant.sources.manifests.addStaticManifestFile("../devtools/AndroidManifest.xml")
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":platform"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.maplibre.android)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
