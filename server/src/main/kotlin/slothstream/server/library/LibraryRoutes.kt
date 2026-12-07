package slothstream.server.library

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import org.koin.ktor.ext.inject
import slothstream.server.titleParameters
import slothstream.shared.ProgressReport
import slothstream.shared.TitleSummary
import slothstream.shared.WatchedChange

/** The user's own data: My List, watched marks, progress and Continue watching. */
fun Route.libraryRoutes() {
    // Resolved on first request, so the server starts (and /health answers) before it is configured.
    val progress by inject<ProgressStore>()
    val myList by inject<MyListStore>()

    put("/my-list") {
        myList.add(call.receive<TitleSummary>())
        call.respond(HttpStatusCode.NoContent)
    }

    delete("/my-list/{type}/{tmdbId}") {
        val (type, tmdbId) = call.titleParameters()
            ?: return@delete call.respond(HttpStatusCode.BadRequest, "Invalid title")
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

    delete("/continue-watching/{type}/{tmdbId}") {
        val (type, tmdbId) = call.titleParameters()
            ?: return@delete call.respond(HttpStatusCode.BadRequest, "Invalid title")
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
