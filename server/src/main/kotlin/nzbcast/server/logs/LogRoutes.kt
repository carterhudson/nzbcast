package nzbcast.server.logs

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** GET /logs?after=<seq>: the server's log lines after that one, or all it keeps without it. */
fun Route.logRoutes(logs: LogBuffer) {
    get("/logs") {
        call.respond(logs.after(call.request.queryParameters["after"]?.toLongOrNull() ?: -1))
    }
}
