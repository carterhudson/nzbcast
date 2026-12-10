package nzbcast.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import nzbcast.shared.TitleDetail
import nzbcast.tv.data.ServerApi
import nzbcast.tv.detail.DetailScreen
import nzbcast.tv.detail.DetailUiState
import nzbcast.tv.nav.AppNavHost
import nzbcast.tv.nav.Navigator
import nzbcast.tv.nav.Screen
import java.io.File

/** Milliseconds after opening the title at which a frame is kept. */
private val FRAME_TIMES = listOf(0, 60, 120, 180, 240, 320, 400, 520, 800)

/**
 * Opens [hero]'s page from Home through the real navigation host and keeps frames of the transition, laid out
 * left to right, top to bottom, in one sheet: motion reviewed without a TV.
 */
internal fun renderTransition(
    file: File,
    api: ServerApi,
    hero: TitleDetail,
    homeScreen: @Composable () -> Unit,
) {
    var navigator: Navigator? = null
    val scene = ImageComposeScene(
        width = 1920,
        height = 1080,
        density = Density(2f),
    ) {
        val screenStates = rememberSaveableStateHolder()
        val nav = remember { Navigator(screenStates) }
        navigator = nav
        AppNavHost(
            navigator = nav,
            screenStates = screenStates,
        ) { screen ->
            when (screen) {
                Screen.Home -> homeScreen()
                is Screen.Detail -> DetailScreen(
                    state = DetailUiState.Loaded(
                        detail = hero,
                        selectedSeason = null,
                        episodes = null,
                    ),
                    loadImage = api::image,
                    onPlayClicked = {},
                    onContinueClicked = {},
                    onStartOverClicked = {},
                    onSourcesClicked = {},
                    onMyListClicked = {},
                    onRetryClicked = {},
                    onSeasonClicked = {},
                    onEpisodeClicked = {},
                    onEpisodeFocusChanged = { _, _ -> },
                    onSeasonFocusChanged = { _, _ -> },
                    onTitleClicked = {},
                )
                else -> Unit
            }
        }
    }

    var time = 0L
    fun advanceTo(millis: Long): Image {
        var frame = scene.render(time)
        while (time < millis * 1_000_000L) {
            time += 8_000_000L
            frame = scene.render(time)
        }
        return frame
    }

    advanceTo(100)
    val nav = checkNotNull(navigator) { "The first frame creates the navigator" }
    nav.goTo(Screen.Home)
    advanceTo(1_500)
    nav.goTo(Screen.Detail(hero.summary))
    val start = time / 1_000_000L
    val frames = FRAME_TIMES.map { advanceTo(start + it) }

    val columns = 3
    val cellWidth = 640f
    val cellHeight = 360f
    val sheet = Surface.makeRasterN32Premul(
        (cellWidth * columns).toInt(),
        (cellHeight * ((frames.size + columns - 1) / columns)).toInt(),
    )
    frames.forEachIndexed { index, frame ->
        val left = index % columns * cellWidth
        val top = index / columns * cellHeight
        sheet.canvas.drawImageRect(
            frame,
            Rect.makeXYWH(left, top, cellWidth, cellHeight),
        )
    }
    file.writeBytes(checkNotNull(sheet.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)) { "PNG encoding failed" }.bytes)
    scene.close()
    println("Wrote ${file.path}")
}
