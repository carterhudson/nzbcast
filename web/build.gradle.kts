plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose)
}

// NzbCast in a browser: the same screens as the TV, compiled to WebAssembly. The server serves the build at /app.
kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser { commonWebpackConfig { outputFileName = "nzbcast.js" } }
        binaries.executable()
    }

    sourceSets {
        // js() and unsafeCast, how this app reaches the browser's APIs, are still marked experimental.
        all { languageSettings.optIn("kotlin.js.ExperimentalWasmJsInterop") }
        wasmJsMain.dependencies {
            implementation(project(":ui"))
            implementation(libs.ktor.client.js)
        }
    }
}
