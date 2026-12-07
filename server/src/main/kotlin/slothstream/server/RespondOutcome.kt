package slothstream.server

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import slothstream.shared.MediaType

/** Sends the value, or 502 naming the upstream service that failed. */
internal suspend inline fun <reified T : Any> ApplicationCall.respondOutcome(outcome: Outcome<T>) = when (outcome) {
    is Outcome.Ok -> respond(outcome.value)
    is Outcome.Unavailable -> respond(HttpStatusCode.BadGateway, "${outcome.service}: ${outcome.reason}")
}

/** The {type} (MOVIE or SHOW) and {tmdbId} path parameters; null when either is missing or invalid. */
internal fun ApplicationCall.titleParameters(): Pair<MediaType, Int>? {
    val type = parameters["type"]?.let { name -> MediaType.entries.firstOrNull { it.name == name } }
    val tmdbId = parameters["tmdbId"]?.toIntOrNull()
    if (type == null || tmdbId == null) return null

    return type to tmdbId
}
