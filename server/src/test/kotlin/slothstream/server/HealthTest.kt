package slothstream.server

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class HealthTest {
    @Test
    fun healthSaysUnconfiguredUntilEveryRequiredValueIsSet() = testApplication {
        val settings = Settings.fromEnvironment(mapOf("HOME" to "/nonexistent", "TMDB_READ_TOKEN" to "token"))
        // Routes inject lazily, so /health needs no bindings.
        application {
            module(
                dependencies = org.koin.dsl.module {},
                settings = settings,
            )
        }
        assertEquals(
            expected = "unconfigured",
            actual = client.get("/health").bodyAsText(),
        )
        assertEquals(
            expected = listOf(
                "NEWZNAB_URL",
                "NEWZNAB_API_KEY",
                "NZBDAV_URL",
                "NZBDAV_API_KEY",
                "NZBDAV_WEBDAV_USER",
                "NZBDAV_WEBDAV_PASS",
            ),
            actual = settings.missing,
        )
    }
}
