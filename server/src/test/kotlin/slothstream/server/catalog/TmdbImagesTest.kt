package slothstream.server.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TmdbImagesTest {
    @Test
    fun englishLogoWinsOverOneWithoutLanguage() {
        val images = TmdbImages(
            logos = listOf(
                TmdbImage(filePath = "/plain.png"),
                TmdbImage(filePath = "/english.png", language = "en"),
            ),
        )

        assertEquals(expected = "/english.png", actual = images.logoPath())
    }

    @Test
    fun logoWithoutLanguageServesWhenThereIsNoEnglishOne() {
        assertEquals(expected = "/plain.png", actual = TmdbImages(listOf(TmdbImage(filePath = "/plain.png"))).logoPath())
    }

    @Test
    fun svgLogoIsAskedForAsPng() {
        assertEquals(expected = "/vector.png", actual = TmdbImages(listOf(TmdbImage(filePath = "/vector.svg"))).logoPath())
    }

    @Test
    fun noLogos() {
        assertNull(TmdbImages().logoPath())
    }
}
