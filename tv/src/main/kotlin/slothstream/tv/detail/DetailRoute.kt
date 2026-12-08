package slothstream.tv.detail

import slothstream.shared.PlayTarget
import slothstream.tv.player.TrackPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import slothstream.tv.AppLauncher
import slothstream.tv.data.ServerApi
import slothstream.tv.input.PadButton
import slothstream.tv.input.ScreenShortcut
import slothstream.tv.input.ScreenShortcuts
import slothstream.tv.nav.Navigator
import slothstream.tv.nav.Screen

@Composable
fun DetailRoute(
    screen: Screen.Detail,
    viewModel: DetailViewModel,
    api: ServerApi,
    launcher: AppLauncher,
    trackPreferences: TrackPreferences,
    navigator: Navigator,
    shortcuts: ScreenShortcuts,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ScreenShortcut(
        shortcuts = shortcuts,
        key = viewModel,
    ) { button ->
        when (button) {
            PadButton.CONFIRM_HELD -> true.also { viewModel.onToggleWatchedPressed() }
            PadButton.WEST -> true.also {
                viewModel.sourcesTarget()?.let { (target, label) ->
                    navigator.goTo(
                        Screen.Sources(
                            title = screen.title,
                            target = target,
                            label = label,
                        ),
                    )
                }
            }
            else -> false
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is DetailEffect.StartPlayer -> play(
                    effect = effect,
                    titleKey = "${screen.title.type}-${screen.title.tmdbId}",
                    trackPreferences = trackPreferences,
                    viewModel = viewModel,
                    launcher = launcher,
                )
            }
        }
    }

    DetailScreen(
        state = state,
        loadImage = api::image,
        onPlayClicked = viewModel::onPlayClicked,
        onContinueClicked = viewModel::onContinueClicked,
        onUpNextPlayClicked = viewModel::onUpNextPlayClicked,
        onUpNextCancelClicked = viewModel::onUpNextCancelClicked,
        onMyListClicked = viewModel::onMyListClicked,
        onRetryClicked = viewModel::onRetryClicked,
        onSeasonClicked = viewModel::onSeasonClicked,
        onEpisodeClicked = viewModel::onEpisodeClicked,
        onEpisodeFocusChanged = viewModel::onEpisodeFocusChanged,
        onSeasonFocusChanged = viewModel::onSeasonFocusChanged,
        onTitleClicked = { navigator.goTo(Screen.Detail(it)) },
    )
}

/** Runs mpv until it exits, reporting progress along the way and where playback stopped at the end. */
private suspend fun play(
    effect: DetailEffect.StartPlayer,
    titleKey: String,
    trackPreferences: TrackPreferences,
    viewModel: DetailViewModel,
    launcher: AppLauncher,
) {
    val end = launcher.launchPlayer(
        streamUrl = effect.streamUrl,
        title = effect.title,
        start = effect.start,
        anime = effect.anime,
        languageCodes = effect.languageCodes,
        // Audio and subtitles carry over from the last episode played, across releases and restarts.
        savedTracks = trackPreferences.get(titleKey),
        hasNextEpisode = effect.target is PlayTarget.Episode,
        onTracks = {
            trackPreferences.save(
                titleKey = titleKey,
                choice = it,
            )
        },
        onProgress = { position ->
            viewModel.onPlaybackProgress(
                target = effect.target,
                sourceId = effect.sourceId,
                position = position,
            )
        },
    )
    val stoppedAt = end.position ?: return

    if (end.nextRequested) {
        viewModel.onNextEpisodeRequested(
            target = effect.target,
            sourceId = effect.sourceId,
            position = stoppedAt,
        )
    } else if (end.stalled) {
        viewModel.onPlaybackStalled(
            target = effect.target,
            sourceId = effect.sourceId,
            label = effect.title,
            position = stoppedAt,
        )
    } else {
        viewModel.onPlaybackEnded(
            target = effect.target,
            sourceId = effect.sourceId,
            position = stoppedAt,
        )
    }
}
