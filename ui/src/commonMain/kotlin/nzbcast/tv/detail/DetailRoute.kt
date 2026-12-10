package nzbcast.tv.detail

import nzbcast.tv.player.TrackPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nzbcast.tv.player.VideoPlayer
import nzbcast.tv.data.ServerApi
import nzbcast.tv.input.PadButton
import nzbcast.tv.input.ScreenShortcut
import nzbcast.tv.input.ScreenShortcuts
import nzbcast.tv.nav.Navigator
import nzbcast.tv.nav.Screen

@Composable
fun DetailRoute(
    screen: Screen.Detail,
    viewModel: DetailViewModel,
    api: ServerApi,
    player: VideoPlayer,
    trackPreferences: TrackPreferences,
    navigator: Navigator,
    shortcuts: ScreenShortcuts,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val openSources: () -> Unit = {
        viewModel.sourcesTarget()?.let { [target, label] ->
            navigator.goTo(
                Screen.Sources(
                    title = screen.title,
                    target = target,
                    label = label,
                ),
            )
        }
    }
    ScreenShortcut(
        shortcuts = shortcuts,
        key = viewModel,
    ) { button ->
        when (button) {
            PadButton.CONFIRM_HELD -> true.also { viewModel.onToggleWatchedPressed() }
            PadButton.WEST -> true.also { openSources() }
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
                    player = player,
                )
                is DetailEffect.OpenSources -> navigator.goTo(
                    Screen.Sources(
                        title = screen.title,
                        target = effect.target,
                        label = effect.label,
                        note = effect.note,
                    ),
                )
            }
        }
    }

    DetailScreen(
        state = state,
        loadImage = api::image,
        onPlayClicked = viewModel::onPlayClicked,
        onContinueClicked = viewModel::onContinueClicked,
        onStartOverClicked = viewModel::onStartOverClicked,
        onSourcesClicked = { openSources() },
        onMyListClicked = viewModel::onMyListClicked,
        onRetryClicked = viewModel::onRetryClicked,
        onSeasonClicked = viewModel::onSeasonClicked,
        onEpisodeClicked = viewModel::onEpisodeClicked,
        onEpisodeFocusChanged = viewModel::onEpisodeFocusChanged,
        onSeasonFocusChanged = viewModel::onSeasonFocusChanged,
        onTitleClicked = { navigator.goTo(Screen.Detail(it)) },
    )
}

/** Plays until the viewer stops, reporting progress along the way and where playback stopped at the end. */
private suspend fun play(
    effect: DetailEffect.StartPlayer,
    titleKey: String,
    trackPreferences: TrackPreferences,
    viewModel: DetailViewModel,
    player: VideoPlayer,
) {
    val end = player.play(
        streamUrl = effect.streamUrl,
        title = effect.title,
        start = effect.start,
        anime = effect.anime,
        languages = effect.languages,
        // Audio and subtitles carry over from the last episode played, across releases and restarts.
        savedTracks = trackPreferences.get(titleKey),
        hasNextEpisode = effect.hasNextEpisode,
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
