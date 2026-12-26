plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    api(project(":protocol"))
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
