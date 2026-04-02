plugins {
    kotlin("jvm")
    alias(libs.plugins.kotlin.plugin.serialization)

    id("maven-publish")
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

group = "com.istarvin.cloudstream"
version = "0.1.0"

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])

            pom {
                name.set("Cloudstream Plugin Manager Library")
                description.set("Library for managing Cloudstream plugins")
                url.set("https://github.com/IstarVin/cloudstream-library")
            }
        }
    }
}
