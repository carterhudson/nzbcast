package nzbcast.server.playback

import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import org.koin.ktor.ext.inject
import nzbcast.server.respondOutcome
import nzbcast.server.sources.SourceService
import nzbcast.shared.PlayRequest
import nzbcast.shared.SourcesRequest

/** Listing a target's releases, and finding one that plays. */
fun Route.playbackRoutes() {
    // Resolved on first request, so the server starts (and /health answers) before it is configured.
    val sources by inject<SourceService>()
    val playback by inject<PlaybackService>()

    post("/sources") { call.respondOutcome(sources.sources(call.receive<SourcesRequest>().target)) }
    post("/play") { call.respond(playback.play(call.receive<PlayRequest>())) }
}
