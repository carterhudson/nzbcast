plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
    explicitApi()
}

dependencies {
    api(project(":usenet-core"))
    api(libs.ktor.server.core)
    testImplementation(kotlin("test"))
}
