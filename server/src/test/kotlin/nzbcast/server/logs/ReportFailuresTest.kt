package nzbcast.server.logs

import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReportFailuresTest {
    @Test
    fun `a server fault answers 500 and prints its trace, and a bad request stays 400 and quiet`() {
        val printed = ByteArrayOutputStream()
        val original = System.err
        System.setErr(PrintStream(printed, true))
        try {
            testApplication {
                application {
                    reportFailures()
                    routing {
                        get("/broken") { error("the database is gone") }
                        get("/bad") { throw BadRequestException("no id") }
                    }
                }
                assertEquals(HttpStatusCode.InternalServerError, client.get("/broken").status)
                assertEquals(HttpStatusCode.BadRequest, client.get("/bad").status)
            }
        } finally {
            System.setErr(original)
        }
        val log = printed.toString()
        assertTrue("GET /broken failed" in log)
        assertTrue("the database is gone" in log)
        assertTrue("/bad" !in log)
    }
}
