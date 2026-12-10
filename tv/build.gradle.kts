plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
}

kotlin { jvmToolchain(17) }

compose.desktop {
    application { mainClass = "nzbcast.tv.MainKt" }
}

dependencies {
    // Both native Skia runtimes: develop on the Mac, run on the Linux box from the same dist output.
    implementation(libs.compose.desktop.macos.arm64)
    implementation(libs.compose.desktop.linux.x64)
    implementation(project(":shared"))
    implementation(libs.linux.gamepad)
    implementation(libs.mpv.ipc)
    implementation(libs.gamestream)
    implementation(libs.compose.material3)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.coroutines.swing)
    implementation(libs.zxing.core)
    testImplementation(kotlin("test"))
    testImplementation(libs.coroutines.test)
}

// Compose pulls jars from different groups under the same file name (org.jetbrains.compose.runtime and
// androidx.compose.runtime both ship runtime-desktop-1.13.0.jar), which breaks the application plugin's
// flat lib/. Prefix each jar with its group so every jar survives, and launch with `java -cp 'lib/*'`.
val dist = tasks.register<Sync>("dist") {
    val runtimeArtifacts = configurations.runtimeClasspath.get().incoming.artifacts.resolvedArtifacts
    val groupByFile = runtimeArtifacts.map { artifacts ->
        artifacts.associate { artifact ->
            val group = (artifact.id.componentIdentifier as? ModuleComponentIdentifier)?.group
            artifact.file to group
        }
    }
    from(tasks.jar)
    from(runtimeArtifacts.map { artifacts -> artifacts.map { it.file } })
    into(layout.buildDirectory.dir("dist/lib"))
    eachFile {
        val group = groupByFile.get()[file] ?: return@eachFile
        name = "$group-$name"
    }
}

// Renders screens with live server data to tv/build/screens, for design review without a TV.
tasks.register<JavaExec>("renderScreens") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "nzbcast.tv.RenderScreensKt"
    args(layout.buildDirectory.dir("screens").get().asFile.path)
    environment("NZBCAST_SERVER", System.getenv("NZBCAST_SERVER") ?: "http://192.168.4.141:8700")
}
