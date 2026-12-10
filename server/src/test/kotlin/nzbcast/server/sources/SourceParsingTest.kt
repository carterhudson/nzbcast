package nzbcast.server.sources

import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class SourceParsingTest {
    private val now = ZonedDateTime.parse("2026-12-07T00:00:00Z")

    private fun item(
        guid: String,
        title: String,
        daysOld: Long = 10,
    ) = NewznabItem(
        guid = guid,
        title = title,
        link = "https://indexer/get/$guid",
        sizeBytes = 1,
        published = now.minusDays(daysOld),
    )

    @Test
    fun `ranking prefers 1080p then newest and drops discs and puts failures last`() {
        val ranked = rankSources(
            items = listOf(
                item(guid = "uhd", title = "Movie.2021.2160p.WEB-DL.x265"),
                item(guid = "hd-old", title = "Movie.2021.1080p.BluRay.x264", daysOld = 900),
                item(guid = "hd-new", title = "Movie.2021.1080p.WEB-DL.x264", daysOld = 30),
                item(guid = "disc", title = "Movie.2021.NTSC.DVD9.DD5.1"),
                item(guid = "hd-failed", title = "Movie.2021.1080p.WEB.H264", daysOld = 1),
            ),
            failedIds = setOf("hd-failed"),
            now = now,
            language = Language.ENGLISH,
        )

        assertEquals(
            expected = listOf("hd-new", "hd-old", "uhd", "hd-failed"),
            actual = ranked.map { it.id },
        )
        assertEquals(
            expected = 2160,
            actual = ranked.first { it.id == "uhd" }.resolution,
        )
    }

    @Test
    fun `ranking drops dubs and puts multi language after English`() {
        val ranked = rankSources(
            items = listOf(
                item(guid = "multi", title = "Show.S01E02.MULTi.VFF.1080p.NF.WEB.H265", daysOld = 1),
                item(guid = "french", title = "Show.S01E02.FRENCH.1080p.WEB.H264", daysOld = 1),
                item(guid = "ita-eng", title = "Show.S01E02.1080p.ITA-ENG.WEBRip.x265", daysOld = 5),
                item(guid = "english", title = "Show.S01E02.1080p.NF.WEB-DL.x264", daysOld = 300),
            ),
            failedIds = emptySet(),
            now = now,
            language = Language.ENGLISH,
        )

        assertEquals(
            expected = listOf("ita-eng", "english", "multi"),
            actual = ranked.map { it.id },
        )
    }

    @Test
    fun `another language keeps its dubs first and drops others`() {
        val ranked = rankSources(
            items = listOf(
                item(guid = "untagged", title = "Show.S01E02.1080p.NF.WEB-DL.x264", daysOld = 1),
                item(guid = "multi", title = "Show.S01E02.MULTi.VFF.1080p.NF.WEB.H265", daysOld = 1),
                item(guid = "french", title = "Show.S01E02.FRENCH.1080p.WEB.H264", daysOld = 300),
                item(guid = "german", title = "Show.S01E02.GERMAN.1080p.WEB.H264", daysOld = 1),
                item(guid = "vostfr", title = "Show.S01E02.VOSTFR.1080p.WEB.H264", daysOld = 1),
            ),
            failedIds = emptySet(),
            now = now,
            language = Language.FRENCH,
        )

        assertEquals(
            expected = listOf("french", "multi", "untagged"),
            actual = ranked.map { it.id },
        )
    }

    @Test
    fun `Newznab results parse`() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:newznab="http://www.newznab.com/DTD/2010/feeds/attributes/"><channel>
              <item>
                <title>The.Matrix.1999.1080p.BluRay.x264</title>
                <guid isPermaLink="true">https://indexer/details/abc</guid>
                <link>https://indexer/get/abc?apikey=k</link>
                <pubDate>Thu, 03 Sep 2026 10:00:00 +0000</pubDate>
                <enclosure url="https://indexer/get/abc" length="12345" type="application/x-nzb"/>
              </item>
            </channel></rss>
        """.trimIndent()

        val items = parseNewznab(xml)

        assertEquals(
            expected = listOf("The.Matrix.1999.1080p.BluRay.x264" to 12345L),
            actual = items.map { it.title to it.sizeBytes },
        )
    }
}
