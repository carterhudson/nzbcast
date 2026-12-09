rootProject.name = "slothstream"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}

include(":shared", ":server", ":tv")

// The streaming library, from its own repository checked out beside this one. Swap for the Maven Central
// coordinates in libs.versions.toml once it is published.
includeBuild("../usenet-kotlin")
