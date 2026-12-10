package nzbcast.server.browser

import nzbcast.shared.PlayInfo

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.response.respondOutputStream
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import org.koin.ktor.ext.inject

/**
 * Playback for a browser. /play/{id} serves a stream that POST /play registered, as it is or through ffmpeg;
 * /play/{id}/info says how long it is and how to seek. Both take the browser's codecs as `video` and `audio`.
 */
fun Route.browserPlayRoutes() {
    val playback by inject<BrowserPlayback>()

    get("/play-test") {
        call.respondText(
            text = PLAY_TEST_PAGE,
            contentType = ContentType.Text.Html,
        )
    }
    get("/play/{id}/info") {
        val id = call.parameters["id"].orEmpty()
        val media = playback.media(id) ?: return@get call.respond(HttpStatusCode.NotFound, "No playable stream $id")
        val plan = playback.plan(id = id, codecs = call.codecs()) ?: return@get call.respond(HttpStatusCode.NotFound)
        call.respond(
            PlayInfo(
                durationSeconds = media.durationSeconds,
                seeksByRestart = plan is PlayPlan.Convert,
            ),
        )
    }
    get("/play/{id}") {
        val id = call.parameters["id"].orEmpty()
        when (val plan = playback.plan(id = id, codecs = call.codecs())) {
            null -> call.respond(HttpStatusCode.NotFound, "No playable stream $id")
            PlayPlan.Direct -> call.respondRedirect("/stream/$id")
            is PlayPlan.Convert -> call.respondOutputStream(ContentType.Video.MP4) {
                playback.stream(
                    id = id,
                    plan = plan,
                    startSeconds = call.parameters["start"]?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                    out = this,
                )
            }
        }
    }
}

private fun ApplicationCall.codecs(): BrowserCodecs = BrowserCodecs.fromQuery(
    video = parameters["video"],
    audio = parameters["audio"],
)
