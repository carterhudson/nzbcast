package slothstream.server.remote

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import slothstream.server.isSameOrigin
import kotlin.time.Duration.Companion.seconds

/** Longer than any search takes to type, short enough that proxies and the TV's client keep the request open. */
private val LONG_POLL = 30.seconds

/** The longest query accepted; titles are far shorter. */
private const val MAX_QUERY_LENGTH = 200

/**
 * The phone remote: a page to type or dictate a search on, and the TV's long poll for what was typed. Needs no
 * keys, so it works before the server is configured.
 */
fun Route.remoteRoutes(queries: RemoteQueries) {
    get("/remote") {
        call.respondText(
            text = REMOTE_PAGE,
            contentType = ContentType.Text.Html,
        )
    }
    post("/remote/query") {
        if (!call.isSameOrigin()) return@post call.respond(HttpStatusCode.Forbidden, "Cross-site request refused")
        queries.post(
            call.receiveText()
                .replace(Regex("\\s+"), " ")
                .take(MAX_QUERY_LENGTH),
        )
        call.respond(HttpStatusCode.NoContent)
    }
    get("/remote/query") {
        val after = call.parameters["after"]?.toLongOrNull() ?: 0
        val next = queries.next(
            after = after,
            wait = LONG_POLL,
        ) ?: return@get call.respond(HttpStatusCode.NoContent)
        call.respond(next)
    }
}
