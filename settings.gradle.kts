rootProject.name = "nzbcast"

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

include(":shared", ":server", ":ui", ":tv", ":web")

// Libraries come from Maven Central at the versions in libs.versions.toml. A checkout beside this repo (for
// example ../usenet-kotlin) replaces its published version, so library changes can be tried here before release.
listOf("usenet-kotlin", "mpv-ipc-kotlin", "linux-gamepad-kotlin", "gamestream-kotlin")
    .map { file("../$it") }
    .filter { it.resolve("settings.gradle.kts").exists() }
    .forEach { includeBuild(it) }
