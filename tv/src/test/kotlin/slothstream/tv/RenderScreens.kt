package slothstream.tv

import slothstream.tv.pairing.BluetoothDevice
import slothstream.tv.settings.AudioChoice
import slothstream.tv.settings.SettingsScreen
import slothstream.tv.settings.SettingsUiState
import androidx.compose.runtime.Composable
import slothstream.tv.nav.Screen
import slothstream.tv.nav.SideMenu
import slothstream.tv.nav.SIDE_MENU_WIDTH
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import slothstream.tv.data.ServerApi
import slothstream.tv.home.HomeScreen
import slothstream.tv.home.HomeUiState
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import java.io.File
import slothstream.tv.search.SearchScreen
import slothstream.tv.search.SearchUiState
import slothstream.shared.MediaType
import slothstream.tv.detail.DetailScreen
import slothstream.tv.detail.DetailUiState
import slothstream.tv.detail.EpisodesState
import slothstream.shared.PlayTarget

private const val WIDTH = 1920
private const val HEIGHT = 1080

/**
 * Renders screens with live data from a server to PNGs, to review design changes without a TV.
 * Usage: ./gradlew :tv:renderScreens (server from SLOTHSTREAM_SERVER, output in tv/build/screens).
 */
fun main(args: Array<String>) = runBlocking {
    val outputDirectory = File(args.firstOrNull() ?: "build/screens").apply { mkdirs() }
    val api = ServerApi()

    render(
        file = File(outputDirectory, "search.png"),
    ) {
        SearchScreen(
            state = SearchUiState(recent = listOf("Frieren", "Severance", "Dune")),
            remoteUrl = "http://192.168.4.141:8700/remote",
            loadPoster = api::image,
            onKeyClicked = {},
            onSpaceClicked = {},
            onDeleteClicked = {},
            onClearClicked = {},
            onTitleClicked = {},
            onRecentClicked = {},
        )
    }

    val home = api.home()
    home.rows
        .flatMap { it.titles }
        .mapNotNull { it.posterUrl }
        .forEach { api.image(it) } // cached, so the screen finds them at once
    val hero = api.detail(home.rows.first().titles.first())
    hero.backdropUrl?.let { api.image(it) }

    val homeScreen: @Composable () -> Unit = {
        HomeScreen(
            state = HomeUiState.Loaded(
                rows = home.rows,
                hero = hero,
            ),
            loadImage = api::image,
            onRetryClicked = {},
            onTitleClicked = {},
            onTitleFocusChanged = { _, _, _ -> },
        )
    }
    val settingsScreen: @Composable () -> Unit = {
        Box(modifier = Modifier.padding(start = SIDE_MENU_WIDTH)) {
            SettingsScreen(
                state = SettingsUiState(
                    settingsUrl = "http://192.168.4.141:8700/settings",
                    audio = AudioChoice.SURROUND_51,
                    controllers = listOf(
                        BluetoothDevice(
                            address = "A0:5A:5C:00:00:01",
                            name = "DualSense Wireless Controller",
                            connected = true,
                        ),
                    ),
                ),
                onAudioClicked = {},
                onThemeClicked = {},
                onControllerClicked = {},
                onPairControllerClicked = {},
            )
        }
    }
    render(
        file = File(outputDirectory, "settings.png"),
        content = settingsScreen,
    )
    render(
        file = File(outputDirectory, "settings-appearance.png"),
        moves = listOf(
            FocusDirection.Down,
            FocusDirection.Down,
        ),
        content = settingsScreen,
    )
    render(
        file = File(outputDirectory, "home.png"),
        content = homeScreen,
    )
    render(
        file = File(outputDirectory, "home-menu.png"),
    ) {
        Box(modifier = Modifier.padding(start = SIDE_MENU_WIDTH)) { homeScreen() }
        SideMenu(
            current = Screen.Home,
            open = true,
            highlighted = Screen.Games,
            onSectionClicked = {},
        )
    }
    // Two rows down: the focused row should sit whole at the top of the rows.
    render(
        file = File(outputDirectory, "home-scrolled.png"),
        moves = listOf(
            FocusDirection.Down,
            FocusDirection.Down,
        ),
        content = homeScreen,
    )

    renderTransition(
        file = File(outputDirectory, "transition-home-to-title.png"),
        api = api,
        hero = hero,
        homeScreen = homeScreen,
    )

    val titles = home.rows.flatMap { it.titles }
    listOf(
        titles.first { it.type == MediaType.MOVIE },
        titles.first { it.type == MediaType.SHOW },
    ).forEach { title ->
        val detail = api.detail(title)
        detail.backdropUrl?.let { api.image(it) }
        val season = detail.seasons.firstOrNull { it.number > 0 }?.number
        val episodes = season?.let {
            api.episodes(
                showId = title.tmdbId,
                season = it,
            )
        }
        episodes?.mapNotNull { it.stillUrl }?.forEach { api.image(it) }
        // Down far enough to reach More like this: past the buttons, season tabs and episodes.
        listOf(
            "" to emptyList(),
            "-scrolled" to List(3) { FocusDirection.Down },
        ).forEach { (suffix, moves) ->
            render(
                moves = moves,
                file = File(outputDirectory, "detail-${title.type.name.lowercase()}$suffix.png"),
            ) {
                DetailScreen(
                    state = DetailUiState.Loaded(
                        detail = detail,
                        selectedSeason = season,
                        episodes = episodes?.let { EpisodesState.Loaded(it) },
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
            }
        }
    }
}

private fun render(
    file: File,
    moves: List<FocusDirection> = emptyList(),
    content: @Composable () -> Unit,
) {
    var focusManager: FocusManager? = null
    // The TV lays out 960 dp across, so a 1080p frame is density 2.
    val scene = ImageComposeScene(
        width = WIDTH,
        height = HEIGHT,
        density = Density(WIDTH / 960f),
    ) {
        focusManager = LocalFocusManager.current
        content()
    }
    // Let effects run (focus, image loading) before the frame that is kept.
    var time = 0L
    var frame = scene.render(time)
    fun settle() = repeat(60) {
        time += 16_000_000L
        frame = scene.render(time)
    }

    settle()
    moves.forEach { direction ->
        focusManager?.moveFocus(direction)
        settle()
    }
    file.writeBytes(frame.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    scene.close()
    println("Wrote ${file.path}")
}
