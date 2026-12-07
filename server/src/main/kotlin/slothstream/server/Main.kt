package slothstream.server

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.serialization.kotlinx.json.json
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.inject
import org.koin.ktor.plugin.Koin
import slothstream.server.catalog.CatalogService
import slothstream.server.catalog.TmdbClient

fun main() {
    val tmdbReadToken = System.getenv("TMDB_READ_TOKEN") ?: error("TMDB_READ_TOKEN is not set")
    embeddedServer(
        factory = CIO,
        port = 8700,
    ) {
        module(appModule(tmdbReadToken))
    }.start(wait = true)
}

fun appModule(tmdbReadToken: String) = module {
    single { TmdbClient(TmdbClient.httpClient(tmdbReadToken)) }
    single { CatalogService(get()) }
}

fun Application.module(dependencies: Module) {
    install(Koin) { modules(dependencies) }
    install(ContentNegotiation) { json() }
    val catalog by inject<CatalogService>()
    routing {
        get("/health") { call.respondText("ok") }
        get("/home") { call.respondOutcome(catalog.home()) }
        get("/search") {
            val query = call.request.queryParameters["q"]?.takeIf { it.isNotBlank() }
                ?: return@get call.respond(HttpStatusCode.BadRequest, "Missing q")
            call.respondOutcome(catalog.search(query))
        }
    }
}

private suspend inline fun <reified T : Any> ApplicationCall.respondOutcome(outcome: Outcome<T>) = when (outcome) {
    is Outcome.Ok -> respond(outcome.value)
    is Outcome.Unavailable -> respond(HttpStatusCode.BadGateway, "${outcome.service}: ${outcome.reason}")
}
