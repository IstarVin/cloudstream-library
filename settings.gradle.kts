@file:Suppress("UnstableApiUsage")

rootProject.name = "cloudstream"

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}

include(":server")
include(":library")
include(":libs")