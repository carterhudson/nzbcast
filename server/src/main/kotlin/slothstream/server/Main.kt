package slothstream.server

import slothstream.server.settings.settingsRoutes
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.routing.get
import org.koin.core.module.Module
import slothstream.server.remote.RemoteQueries
import slothstream.server.remote.remoteRoutes
import org.koin.dsl.module
import org.koin.ktor.plugin.Koin
import slothstream.server.catalog.CatalogService
import slothstream.server.catalog.OmdbClient
import slothstream.server.catalog.TmdbClient
import slothstream.server.library.FailedReleaseStore
import slothstream.server.library.LibraryDatabase
import slothstream.server.library.MyListStore
import slothstream.server.library.ProgressStore
import slothstream.server.playback.NzbDavClient
import slothstream.server.playback.PlaybackService
import slothstream.server.sources.NewznabClient
import slothstream.server.sources.SourceService
import slothstream.server.usenet.NntpConnection
import slothstream.server.usenet.NntpPool
import slothstream.server.usenet.UsenetStreamer
import slothstream.server.usenet.streamRoutes
import org.koin.ktor.ext.getKoin
import io.ktor.client.HttpClient
import slothstream.server.catalog.catalogRoutes
import slothstream.server.library.libraryRoutes
import slothstream.server.playback.playbackRoutes
import kotlinx.serialization.json.Json

/** The TV app and mpv run on the same box, so streams are served to them on loopback. */
const val SERVER_PORT = 8700

fun main() {
    embeddedServer(
        factory = CIO,
        port = SERVER_PORT,
    ) {
        val settings = Settings.fromEnvironment()
        module(
            dependencies = appModule(settings),
            settings = settings,
        )
    }.start(wait = true)
}

fun appModule(settings: Settings) = module {
    single { TmdbClient(TmdbClient.httpClient(settings.tmdbReadToken)) }
    single { LibraryDatabase.open(settings.libraryFile) }
    single { ProgressStore(get()) }
    single { MyListStore(get()) }
    single { FailedReleaseStore(get()) }
    single {
        CatalogService(
            tmdb = get(),
            omdb = settings.omdbApiKey?.let { OmdbClient(it) },
            progress = get(),
            myList = get(),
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
    settings.usenet?.let { provider ->
        single {
            UsenetStreamer(
                NntpPool(
                    size = provider.connections,
                    connect = {
                        NntpConnection.connect(
                            host = provider.host,
                            port = provider.port,
                            user = provider.user,
                            password = provider.password,
                        )
                    },
                ),
            )
        }
    }
    single {
        PlaybackService(
            sources = get(),
            nzbDav = NzbDavClient(
                http = get(),
                baseUrl = settings.nzbDavUrl,
                apiKey = settings.nzbDavApiKey,
                webDavUser = settings.nzbDavWebDavUser,
                webDavPassword = settings.nzbDavWebDavPassword,
            ),
            languages = settings.languages,
            usenet = getOrNull(),
            streamBaseUrl = "http://127.0.0.1:$SERVER_PORT",
        )
    }
}

fun Application.module(
    dependencies: Module,
    settings: Settings,
) {
    install(Koin) { modules(dependencies) }
    install(ContentNegotiation) { json() }
    routing {
        // "unconfigured" sends the TV to its Settings screen on start.
        get("/health") { call.respondText(if (settings.missing.isEmpty()) "ok" else "unconfigured") }
        settingsRoutes(settings)
        remoteRoutes(RemoteQueries())
        getKoin()
            .getOrNull<UsenetStreamer>()
            ?.let { streamer -> streamRoutes(streamer) }
        catalogRoutes()
        libraryRoutes()
        playbackRoutes()
    }
}
