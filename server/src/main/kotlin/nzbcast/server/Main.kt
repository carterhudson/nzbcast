package nzbcast.server

import kotlinx.coroutines.launch
import nzbcast.server.logs.LogBuffer
import nzbcast.server.playback.reportBlockUsage
import nzbcast.server.logs.captureOutput
import nzbcast.server.logs.logRoutes
import nzbcast.server.logs.reportFailures
import nzbcast.server.settings.settingsRoutes
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.routing.get
import io.ktor.server.http.content.staticResources
import org.koin.core.module.Module
import nzbcast.server.remote.RemoteQueries
import nzbcast.server.remote.remoteRoutes
import org.koin.dsl.module
import org.koin.ktor.plugin.Koin
import nzbcast.server.catalog.CatalogService
import nzbcast.server.catalog.OmdbClient
import nzbcast.server.catalog.TmdbClient
import nzbcast.server.library.FailedReleaseStore
import nzbcast.server.library.UnavailableStore
import nzbcast.server.library.LibraryDatabase
import nzbcast.server.library.MyListStore
import nzbcast.server.library.ProgressStore
import nzbcast.server.playback.PlaybackService
import nzbcast.server.sources.NewznabClient
import nzbcast.server.sources.SourceService
import io.github.carterhudson.usenet.UsenetClient
import io.github.carterhudson.usenet.ktor.StreamRegistry
import nzbcast.server.browser.BrowserPlayback
import nzbcast.server.browser.browserPlayRoutes
import io.github.carterhudson.usenet.ktor.streamRoutes
import org.koin.ktor.ext.getKoin
import io.ktor.client.HttpClient
import nzbcast.server.catalog.catalogRoutes
import nzbcast.server.library.libraryRoutes
import nzbcast.server.playback.playbackRoutes
import kotlinx.serialization.json.Json

/** The TV app and mpv run on the same box, so streams are served to them on loopback. */
const val SERVER_PORT = 8700

fun main() {
    // Ktor and Exposed write to SLF4J, which has no backend here; failed requests reach the log through
    // StatusPages instead. This hides SLF4J's warning that it drops everything.
    System.setProperty("slf4j.internal.verbosity", "ERROR")
    val settings = Settings.fromEnvironment()
    val logs = LogBuffer(settings.libraryFile.resolveSibling("server.log"))
    captureOutput(logs)
    embeddedServer(
        factory = CIO,
        port = SERVER_PORT,
    ) {
        module(
            dependencies = module {
                includes(appModule(settings))
                single { logs }
            },
            settings = settings,
        )
    }.start(wait = true)
}

fun appModule(settings: Settings) = module {
    single { TmdbClient(TmdbClient.httpClient(settings.tmdbReadToken)) }
    single { LibraryDatabase.open(settings.libraryFile) }
    single { ProgressStore(get()) }
    single { MyListStore(get()) }
    single {
        // Saving settings rewrites server.env and restarts the server; failures from before then get another try.
        FailedReleaseStore(
            database = get(),
            forgetBefore = settings.environmentFile.toFile().lastModified(),
        )
    }
    single {
        UnavailableStore(
            database = get(),
            forgetBefore = settings.environmentFile.toFile().lastModified(),
        )
    }
    single {
        CatalogService(
            tmdb = get(),
            omdb = settings.omdbApiKey?.let { OmdbClient(it) },
            progress = get(),
            myList = get(),
            unavailable = get(),
        )
    }
    single {
        HttpClient(io.ktor.client.engine.cio.CIO) {
            expectSuccess = true
            install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                json(
                    json = Json { ignoreUnknownKeys = true },
                    contentType = ContentType.Any,
                )
            }
        }
    }
    single {
        SourceService(
            tmdb = get(),
            indexer = NewznabClient(
                http = get(),
                baseUrl = settings.newznabUrl,
                apiKey = settings.newznabApiKey,
            ),
            language = settings.languages.audio,
            failedReleases = get(),
        )
    }
    single {
        UsenetClient(
            server = settings.usenet,
            fallbacks = settings.usenetBlocks,
        )
    }
    single { StreamRegistry() }
    single {
        PlaybackService(
            sources = get(),
            languages = settings.languages,
            usenet = get(),
            streams = get(),
            streamBaseUrl = "http://127.0.0.1:$SERVER_PORT",
            usenetServers = 1 + settings.usenetBlocks.size,
            unavailable = get(),
        )
    }
    single {
        BrowserPlayback(
            streams = get(),
            streamBaseUrl = "http://127.0.0.1:$SERVER_PORT",
            audioLanguages = settings.languages.audio.trackCodes,
        )
    }
}

fun Application.module(
    dependencies: Module,
    settings: Settings,
) {
    install(Koin) { modules(dependencies) }
    install(ContentNegotiation) { json() }
    reportFailures()
    routing {
        // "unconfigured" sends the TV to its Settings screen on start.
        get("/health") { call.respondText(if (settings.missing.isEmpty()) "ok" else "unconfigured") }
        settingsRoutes(settings)
        remoteRoutes(RemoteQueries())
        getKoin()
            .getOrNull<UsenetClient>()
            ?.let { client ->
                streamRoutes(registry = getKoin().get(), client = client)
                if (settings.usenetBlocks.isNotEmpty()) {
                    launch {
                        reportBlockUsage(
                            client = client,
                            blocks = settings.usenetBlocks,
                        )
                    }
                }
            }
        catalogRoutes()
        libraryRoutes()
        playbackRoutes()
        browserPlayRoutes()
        getKoin().getOrNull<LogBuffer>()?.let { logRoutes(it) }
        // The browser app. It loads its files relative to its own address, so that address needs its last slash.
        get("/") { call.respondRedirect("/app/") }
        get("/app") { call.respondRedirect("/app/") }
        staticResources("/app/", "web")
    }
}
