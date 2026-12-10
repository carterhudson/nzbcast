package nzbcast.tv.sources

import nzbcast.tv.ui.toFixed
import nzbcast.tv.ui.LoadingIndicator
import nzbcast.tv.ui.AppColors
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import nzbcast.tv.ui.AppTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nzbcast.shared.Source
import nzbcast.tv.ui.TvButton

private val RowShape = RoundedCornerShape(8.dp)

@Composable
fun SourcesScreen(
    label: String,
    note: String?,
    state: SourcesUiState,
    onSourceClicked: (Source) -> Unit,
    onRetryClicked: () -> Unit,
) {
    val firstItem = remember { FocusRequester() }
    LaunchedEffect(state::class) { if (state !is SourcesUiState.Loading) firstItem.requestFocus() }
    AppTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(
                    horizontal = 48.dp,
                    vertical = 27.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Sources · $label",
                    style = MaterialTheme.typography.headlineMedium,
                )
                note?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.titleMedium,
                        color = AppColors.Muted,
                    )
                }
                when (state) {
                    SourcesUiState.Loading -> LoadingIndicator()
                    is SourcesUiState.Failed -> {
                        Text(state.message)
                        TvButton(
                            modifier = Modifier.focusRequester(firstItem),
                            text = "Retry",
                            onClick = onRetryClicked,
                        )
                    }
                    is SourcesUiState.Loaded -> if (state.sources.isEmpty()) {
                        Text("No releases found")
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            // Room for the focus border at the list's ends.
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            items(
                                items = state.sources,
                                key = { it.id },
                            ) { source ->
                                SourceRow(
                                    modifier = if (source == state.sources.first()) {
                                        Modifier.focusRequester(firstItem)
                                    } else {
                                        Modifier
                                    },
                                    source = source,
                                    onClick = { onSourceClicked(source) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceRow(
    modifier: Modifier,
    source: Source,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = if (focused) AppColors.Raised else Color.Transparent,
                shape = RowShape,
            )
            .border(
                border = BorderStroke(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) AppColors.Accent else Color.Transparent,
                ),
                shape = RowShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interactionSource)
            .padding(
                horizontal = 16.dp,
                vertical = 10.dp,
            ),
    ) {
        Text(
            text = source.releaseName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = facts(source),
            style = MaterialTheme.typography.bodyMedium,
            color = if (source.previouslyFailed) MaterialTheme.colorScheme.error else AppColors.Muted,
        )
    }
}

private fun facts(source: Source): String = listOfNotNull(
    source.resolution?.let { "${it}p" },
    "${(source.sizeBytes / 1e9).toFixed(1)} GB",
    source.ageDays?.let { if (it == 1) "1 day old" else "$it days old" },
    "failed before".takeIf { source.previouslyFailed },
).joinToString("   ·   ")

@Preview
@Composable
private fun SourcesScreenPreview() {
    SourcesScreen(
        label = "Frieren · S01E01",
        note = null,
        state = SourcesUiState.Loaded(
            listOf(
                Source(
                    id = "a",
                    releaseName = "Frieren.S01E01.1080p.BluRay.x264-hallowed",
                    sizeBytes = 2_243_938_000,
                    ageDays = 2,
                    resolution = 1080,
                    previouslyFailed = false,
                ),
                Source(
                    id = "b",
                    releaseName = "Frieren.S01E01.2160p.WEB-DL.x265",
                    sizeBytes = 5_100_000_000,
                    ageDays = 300,
                    resolution = 2160,
                    previouslyFailed = true,
                ),
            ),
        ),
        onSourceClicked = {},
        onRetryClicked = {},
    )
}
