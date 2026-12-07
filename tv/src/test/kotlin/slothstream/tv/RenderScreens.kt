package slothstream.tv

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import slothstream.tv.data.ServerApi
import slothstream.tv.home.HomeScreen
import slothstream.tv.home.HomeUiState
import java.io.File

private const val WIDTH = 1920
private const val HEIGHT = 1080

/**
 * Renders screens with live data from a server to PNGs, to review design changes without a TV.
 * Usage: ./gradlew :tv:renderScreens (server from SLOTHSTREAM_SERVER, output in tv/build/screens).
 */
fun main(args: Array<String>) = runBlocking {
    val outputDirectory = File(args.firstOrNull() ?: "build/screens").apply { mkdirs() }
    val api = ServerApi()

    val home = api.home()
    home.rows
        .flatMap { it.titles }
        .mapNotNull { it.posterUrl }
        .forEach { api.image(it) } // cached, so the screen finds them at once
    val hero = api.detail(home.rows.first().titles.first())
    hero.backdropUrl?.let { api.image(it) }

    render(
        file = File(outputDirectory, "home.png"),
    ) {
        HomeScreen(
            state = HomeUiState.Loaded(
                rows = home.rows,
                hero = hero,
            ),
            loadImage = api::image,
            onSearchClicked = {},
            onMoonlightClicked = {},
            onSettingsClicked = {},
            onRetryClicked = {},
            onTitleClicked = {},
            onTitleFocusChanged = { _, _, _ -> },
        )
    }
}

private fun render(
    file: File,
    content: @Composable () -> Unit,
) {
    // The TV lays out 960 dp across, so a 1080p frame is density 2.
    val scene = ImageComposeScene(
        width = WIDTH,
        height = HEIGHT,
        density = Density(WIDTH / 960f),
        content = content,
    )
    // Let effects run (focus, image loading) before the frame that is kept.
    var frame = scene.render(0)
    for (index in 1..30) frame = scene.render(index * 16_000_000L)
    file.writeBytes(frame.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    scene.close()
    println("Wrote ${file.path}")
}
