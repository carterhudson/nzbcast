package slothstream.server

import io.ktor.server.application.Application
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing

fun main() {
    embeddedServer(
        factory = CIO,
        port = 8700,
        module = Application::module,
    ).start(wait = true)
}

fun Application.module() {
    routing {
        get("/health") { call.respondText("ok") }
    }
}
