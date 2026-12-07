package slothstream.server

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class HealthTest {
    @Test
    fun healthReturnsOk() = testApplication {
        application { module() }
        assertEquals(
            expected = "ok",
            actual = client.get("/health").bodyAsText(),
        )
    }
}
