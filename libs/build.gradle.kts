plugins {
    kotlin("jvm")
}

dependencies {
    implementation(libs.cloudstream.library)
    implementation(libs.nicehttp)
    implementation(libs.kotlinx.serialization.json)
}

kotlin {
    jvmToolchain(21)
}
