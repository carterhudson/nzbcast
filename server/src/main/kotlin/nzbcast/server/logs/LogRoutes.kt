package nzbcast.server.logs

import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/**
 * GET /logs?after=<seq>: the server's log lines after that one, or all it keeps without it. GET /logs.txt: all of
 * them as a text file to download, for sharing.
 */
fun Route.logRoutes(logs: LogBuffer) {
    get("/logs") {
        call.respond(logs.after(call.request.queryParameters["after"]?.toLongOrNull() ?: -1))
    }
    get("/logs.txt") {
        call.response.header(
            name = HttpHeaders.ContentDisposition,
            value = ContentDisposition.Attachment
                .withParameter(ContentDisposition.Parameters.FileName, "nzbcast-logs.txt")
                .toString(),
        )
        call.respondText(
            text = logs.after(-1).joinToString(separator = "") { "${it.time}  ${it.text}\n" },
            contentType = ContentType.Text.Plain,
        )
    }
}
