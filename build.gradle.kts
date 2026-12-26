import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile
import org.jlleitschuh.gradle.ktlint.KtlintExtension

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ktlint) apply false
}

val ktlintVersion = libs.versions.ktlint
val composeRules = libs.ktlint.compose.rules

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    extensions.configure<KtlintExtension> {
        version.set(ktlintVersion)
        android.set(true)
    }
    dependencies.add("ktlintRuleset", composeRules)

    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            allWarningsAsErrors.set(true)
        }
    }
    tasks.withType<JavaCompile>().configureEach {
        sourceCompatibility = "17"
        targetCompatibility = "17"
    }
}

tasks.register("verify") {
    group = "verification"
    description = "Formatting, tests, lint and the debug APK."
    dependsOn(subprojects.map { "${it.path}:ktlintCheck" })
    dependsOn(":protocol:test", ":link:test")
    dependsOn(":app:testDebugUnitTest", ":app:lintDebug", ":app:assembleDebug")
}
