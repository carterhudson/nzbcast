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
import org.koin.dsl.module
import org.koin.ktor.ext.inject
import org.koin.ktor.plugin.Koin
import slothstream.server.catalog.CatalogService
import slothstream.server.catalog.OmdbClient
import slothstream.server.catalog.TmdbClient
import slothstream.shared.MediaType
import slothstream.shared.PlayRequest
import slothstream.shared.ProgressReport
import slothstream.shared.TitleSummary
import slothstream.shared.WatchedChange
import slothstream.shared.SeriesWatchedChange
import slothstream.server.library.FailedReleaseStore
import slothstream.server.library.LibraryDatabase
import slothstream.server.library.MyListStore
import slothstream.server.library.ProgressStore
import slothstream.shared.SourcesRequest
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
import io.ktor.server.request.receive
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
            language = settings.language,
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
            language = settings.language,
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
    val catalog by inject<CatalogService>()
    val sources by inject<SourceService>()
    val playback by inject<PlaybackService>()
    val progress by inject<ProgressStore>()
    val myList by inject<MyListStore>()
    routing {
        // "unconfigured" sends the TV to its Settings screen on start.
        get("/health") { call.respondText(if (settings.missing.isEmpty()) "ok" else "unconfigured") }
        settingsRoutes(settings)
        getKoin()
            .getOrNull<UsenetStreamer>()
            ?.let { streamer -> streamRoutes(streamer) }
        get("/home") { call.respondOutcome(catalog.home()) }
        get("/search") {
            val query = call.request.queryParameters["q"]?.takeIf { it.isNotBlank() }
                ?: return@get call.respond(HttpStatusCode.BadRequest, "Missing q")
            call.respondOutcome(catalog.search(query))
        }
        get("/titles/{type}/{tmdbId}") {
            val type = when (call.parameters["type"]) {
                "movie" -> MediaType.MOVIE
                "show" -> MediaType.SHOW
                else -> return@get call.respond(HttpStatusCode.NotFound, "Unknown title type")
            }
            val tmdbId = call.parameters["tmdbId"]?.toIntOrNull()
                ?: return@get call.respond(HttpStatusCode.BadRequest, "Invalid id")
            call.respondOutcome(
                catalog.detail(
                    type = type,
                    tmdbId = tmdbId,
                ),
            )
        }
        get("/shows/{tmdbId}/seasons/{season}") {
            val showId = call.parameters["tmdbId"]?.toIntOrNull()
            val season = call.parameters["season"]?.toIntOrNull()
            if (showId == null || season == null) return@get call.respond(HttpStatusCode.BadRequest, "Invalid id")
            call.respondOutcome(
                catalog.episodes(
                    showId = showId,
                    season = season,
                ),
            )
        }
        post("/sources") { call.respondOutcome(sources.sources(call.receive<SourcesRequest>().target)) }
        post("/play") { call.respond(playback.play(call.receive<PlayRequest>())) }
        put("/my-list") {
            myList.add(call.receive<TitleSummary>())
            call.respond(HttpStatusCode.NoContent)
        }
        delete("/my-list/{type}/{tmdbId}") {
            val type = call.parameters["type"]?.let { MediaType.entries.firstOrNull { entry -> entry.name == it } }
            val tmdbId = call.parameters["tmdbId"]?.toIntOrNull()
            if (type == null || tmdbId == null) return@delete call.respond(HttpStatusCode.BadRequest, "Invalid title")
            myList.remove(
                type = type,
                tmdbId = tmdbId,
            )
            call.respond(HttpStatusCode.NoContent)
        }
        post("/watched") {
            progress.setWatched(call.receive<WatchedChange>())
            call.respond(HttpStatusCode.NoContent)
        }
        post("/watched/series") {
            call.respondOutcome(catalog.setSeriesWatched(call.receive<SeriesWatchedChange>()))
        }
        delete("/continue-watching/{type}/{tmdbId}") {
            val type = call.parameters["type"]?.let { MediaType.entries.firstOrNull { entry -> entry.name == it } }
            val tmdbId = call.parameters["tmdbId"]?.toIntOrNull()
            if (type == null || tmdbId == null) return@delete call.respond(HttpStatusCode.BadRequest, "Invalid title")
            progress.hideFromContinueWatching(
                type = type,
                tmdbId = tmdbId,
            )
            call.respond(HttpStatusCode.NoContent)
        }
        post("/progress") {
            progress.record(call.receive<ProgressReport>())
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

private suspend inline fun <reified T : Any> ApplicationCall.respondOutcome(outcome: Outcome<T>) = when (outcome) {
    is Outcome.Ok -> respond(outcome.value)
    is Outcome.Unavailable -> respond(HttpStatusCode.BadGateway, "${outcome.service}: ${outcome.reason}")
}
