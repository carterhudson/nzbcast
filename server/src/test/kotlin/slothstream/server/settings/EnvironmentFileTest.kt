package slothstream.server.settings

import kotlin.io.path.createTempDirectory
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals

class EnvironmentFileTest {
    @Test
    fun rewriteKeepsOtherLinesInPlaceAndAppendsNewValues() {
        val file = createTempDirectory().resolve("server.env")
        file.writeText("# keys\nTMDB_READ_TOKEN=old\nSLOTHSTREAM_DATA_DIR=/data\n")
        val values = readEnvironment(file) + mapOf("TMDB_READ_TOKEN" to "new", "NZBDAV_URL" to "http://nas:3000")
        writeEnvironment(
            file = file,
            values = values,
        )
        assertEquals(
            expected = "# keys\nTMDB_READ_TOKEN=new\nSLOTHSTREAM_DATA_DIR=/data\nNZBDAV_URL=http://nas:3000\n",
            actual = file.readText(),
        )
    }
}
