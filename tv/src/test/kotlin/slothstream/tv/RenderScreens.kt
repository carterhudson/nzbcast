package slothstream.tv

import androidx.compose.runtime.Composable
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
import slothstream.tv.launcher.LauncherScreen
import slothstream.shared.MediaType
import slothstream.tv.detail.DetailScreen
import slothstream.tv.detail.DetailUiState
import slothstream.tv.detail.EpisodesState
import slothstream.tv.detail.UpNext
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
        file = File(outputDirectory, "launcher.png"),
    ) {
        LauncherScreen(
            onMoviesClicked = {},
            onGamesClicked = {},
        )
    }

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
            onSearchClicked = {},
            onSettingsClicked = {},
            onRetryClicked = {},
            onTitleClicked = {},
            onTitleFocusChanged = { _, _, _ -> },
        )
    }
    render(
        file = File(outputDirectory, "home.png"),
        content = homeScreen,
    )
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
            "-up-next" to emptyList(),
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
                        // As if the first episode just finished.
                        upNext = UpNext(
                            target = PlayTarget.Episode(
                                tmdbId = title.tmdbId,
                                season = season ?: 1,
                                episode = 2,
                            ),
                            label = "S01E02 · ${episodes?.getOrNull(1)?.name.orEmpty()}",
                        ).takeIf { suffix == "-up-next" },
                    ),
                    loadImage = api::image,
                    onPlayClicked = {},
                    onContinueClicked = {},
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
