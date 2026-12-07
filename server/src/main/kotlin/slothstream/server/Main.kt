package slothstream.server

import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.routing.get
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.inject
import org.koin.ktor.plugin.Koin
import slothstream.server.catalog.CatalogService
import slothstream.server.catalog.OmdbClient
import slothstream.server.catalog.TmdbClient
import slothstream.shared.MediaType

fun main() {
    val tmdbReadToken = System.getenv("TMDB_READ_TOKEN") ?: error("TMDB_READ_TOKEN is not set")
    embeddedServer(
        factory = CIO,
        port = 8700,
    ) {
        module(
            appModule(
                tmdbReadToken = tmdbReadToken,
                omdbApiKey = System.getenv("OMDB_API_KEY")?.takeIf { it.isNotBlank() },
            ),
        )
    }.start(wait = true)
}

fun appModule(
    tmdbReadToken: String,
    omdbApiKey: String?,
) = module {
    single { TmdbClient(TmdbClient.httpClient(tmdbReadToken)) }
    single {
        CatalogService(
            tmdb = get(),
            omdb = omdbApiKey?.let { OmdbClient(it) },
        )
    }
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
    }
}

private suspend inline fun <reified T : Any> ApplicationCall.respondOutcome(outcome: Outcome<T>) = when (outcome) {
    is Outcome.Ok -> respond(outcome.value)
    is Outcome.Unavailable -> respond(HttpStatusCode.BadGateway, "${outcome.service}: ${outcome.reason}")
}
