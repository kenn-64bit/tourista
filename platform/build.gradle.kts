plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "ph.lakbay.platform"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        // Newer-version notices are not defects; dependency updates are reviewed by hand.
        disable += "GradleDependency"
        disable += "AndroidGradlePluginVersion"
        disable += "NewerVersionAvailable"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core"))
}
