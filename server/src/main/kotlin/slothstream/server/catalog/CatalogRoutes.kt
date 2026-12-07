package slothstream.server.catalog

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import org.koin.ktor.ext.inject
import slothstream.server.respondOutcome
import slothstream.shared.MediaType
import slothstream.shared.SeriesWatchedChange

/** Browsing: Home's rows, search, title details and episodes. */
fun Route.catalogRoutes() {
    // Resolved on first request, so the server starts (and /health answers) before it is configured.
    val catalog by inject<CatalogService>()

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

    // Through the catalog: marking a whole series needs its season list from TMDB.
    post("/watched/series") {
        call.respondOutcome(catalog.setSeriesWatched(call.receive<SeriesWatchedChange>()))
    }
}
