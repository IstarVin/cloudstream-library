plugins {
    kotlin("jvm")
    alias(libs.plugins.kotlin.plugin.serialization)
}

dependencies {
    implementation(libs.cloudstream.library)

    implementation(libs.dex2jar.reader)
    implementation(libs.dex2jar.tools)
    implementation(libs.dex2jar.translator)

    implementation(libs.nicehttp)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    implementation(project(":libs"))

    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

kotlin {
    jvmToolchain(21)
}
