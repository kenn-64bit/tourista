import org.gradle.api.attributes.Bundling
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Every Kotlin warning is an error, in every module.
subprojects {
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions.allWarningsAsErrors.set(true)
    }
    tasks.withType<Test>().configureEach {
        testLogging {
            events("failed", "skipped")
            exceptionFormat = TestExceptionFormat.FULL
        }
    }
}

// ktlint runs through Gradle so the harness needs no separate download.
// Pass -PktlintFiles=a.kt,b.kt to check only some files.
val ktlint by configurations.creating

dependencies {
    ktlint(libs.ktlint.cli) {
        attributes {
            attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
        }
    }
}

tasks.register<JavaExec>("ktlintCheck") {
    group = "verification"
    description = "Checks Kotlin code style with ktlint."
    classpath = ktlint
    mainClass.set("com.pinterest.ktlint.Main")
    workingDir = rootDir
    val files =
        providers
            .gradleProperty("ktlintFiles")
            .map { it.split(",") }
            .orElse(listOf("**/src/**/*.kt", "**/*.gradle.kts", "!**/build/**"))
    args(listOf("--relative", "--reporter=plain") + files.get())
}

// Manual only: rewrites files to match the style. The verifier never runs this.
tasks.register<JavaExec>("ktlintFormat") {
    group = "formatting"
    description = "Fixes Kotlin code style with ktlint."
    classpath = ktlint
    mainClass.set("com.pinterest.ktlint.Main")
    workingDir = rootDir
    val files =
        providers
            .gradleProperty("ktlintFiles")
            .map { it.split(",") }
            .orElse(listOf("**/src/**/*.kt", "**/*.gradle.kts", "!**/build/**"))
    args(listOf("--relative", "-F") + files.get())
    isIgnoreExitValue = true
}
