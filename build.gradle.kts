plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose) apply false
}

// Builds both apps, then copies them to the box with deploy.sh. Another host: ./gradlew deploy -Phost=user@host
tasks.register<Exec>("deploy") {
    group = "distribution"
    description = "Builds both apps and deploys them to the box with deploy.sh."
    dependsOn(":server:installDist", ":tv:dist")
    environment("SKIP_BUILD", "1")
    commandLine(listOfNotNull("./deploy.sh", providers.gradleProperty("host").orNull))
}
