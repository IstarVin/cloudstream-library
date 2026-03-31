plugins {
    kotlin("jvm")
}

dependencies {
    implementation(libs.cloudstream.library)
}

kotlin {
    jvmToolchain(21)
}
