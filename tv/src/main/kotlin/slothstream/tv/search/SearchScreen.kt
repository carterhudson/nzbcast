package slothstream.tv.search

import slothstream.tv.ui.LoadingIndicator
import slothstream.tv.ui.SlothColors
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import slothstream.tv.ui.SlothTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import slothstream.shared.TitleSummary
import slothstream.tv.home.TitleRow

private val KEY_ROWS = listOf("1234567890", "QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM")

@Composable
fun SearchScreen(
    state: SearchUiState,
    remoteUrl: String,
    loadPoster: suspend (String) -> ImageBitmap?,
    onKeyClicked: (Char) -> Unit,
    onSpaceClicked: () -> Unit,
    onDeleteClicked: () -> Unit,
    onClearClicked: () -> Unit,
    onTitleClicked: (TitleSummary) -> Unit,
    onRecentClicked: (String) -> Unit,
) {
    val firstKey = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstKey.requestFocus() }
    SlothTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(
                    horizontal = 48.dp,
                    vertical = 27.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = state.query.ifEmpty { "Type a title…" },
                    style = MaterialTheme.typography.displaySmall,
                    color = if (state.query.isEmpty()) SlothColors.Lichen else SlothColors.PaleBark,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Centered rows of 10, 10, 9 and 7 keys stagger like a physical QWERTY keyboard.
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        KEY_ROWS.forEachIndexed { rowIndex, keys ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                keys.forEachIndexed { keyIndex, key ->
                                    SearchKey(
                                        modifier = if (rowIndex == 0 && keyIndex == 0) {
                                            Modifier.focusRequester(firstKey)
                                        } else {
                                            Modifier
                                        },
                                        label = key.toString(),
                                        onClick = { onKeyClicked(key) },
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SearchKey(
                                label = "Space  △",
                                wide = true,
                                onClick = onSpaceClicked,
                            )
                            SearchKey(
                                label = "Delete  □",
                                wide = true,
                                onClick = onDeleteClicked,
                            )
                            SearchKey(
                                label = "Clear",
                                wide = true,
                                onClick = onClearClicked,
                            )
                        }
                    }
                    PhoneRemoteHint(remoteUrl)
                }
                when (val results = state.results) {
                    SearchResults.Empty -> if (state.recent.isNotEmpty()) {
                        RecentSearchesRow(
                            recent = state.recent,
                            onRecentClicked = onRecentClicked,
                        )
                    }
                    SearchResults.Loading -> LoadingIndicator()
                    is SearchResults.Failed -> Text(results.message)
                    is SearchResults.Found -> if (results.titles.isEmpty()) {
                        Text("No matches")
                    } else {
                        TitleRow(
                            label = "Results",
                            titles = results.titles,
                            loadPoster = loadPoster,
                            onTitleClicked = onTitleClicked,
                        )
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun SearchScreenPreview() {
    SearchScreen(
        remoteUrl = "http://192.168.4.141:8700/remote",
        state = SearchUiState(
            query = "SEVER",
            recent = listOf("Frieren", "Dune"),
        ),
        loadPoster = { null },
        onKeyClicked = {},
        onSpaceClicked = {},
        onDeleteClicked = {},
        onClearClicked = {},
        onTitleClicked = {},
        onRecentClicked = {},
    )
}
