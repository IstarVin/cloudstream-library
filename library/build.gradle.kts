plugins {
    kotlin("jvm")
    alias(libs.plugins.kotlin.plugin.serialization)
}

dependencies {
    implementation(libs.cloudstream.library)

    implementation(libs.nicehttp)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
}

kotlin {
    jvmToolchain(21)
}
