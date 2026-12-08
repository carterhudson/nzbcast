package slothstream.tv.search

import slothstream.tv.ui.QrCode
import slothstream.tv.ui.LoadingIndicator
import slothstream.tv.ui.SlothColors
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
                    style = MaterialTheme.typography.headlineMedium,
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
                                    Key(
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
                            Key(
                                label = "Space  △",
                                wide = true,
                                onClick = onSpaceClicked,
                            )
                            Key(
                                label = "Delete  □",
                                wide = true,
                                onClick = onDeleteClicked,
                            )
                            Key(
                                label = "Clear",
                                wide = true,
                                onClick = onClearClicked,
                            )
                        }
                    }
                    PhoneRemoteHint(remoteUrl)
                }
                when (val results = state.results) {
                    SearchResults.Empty -> Unit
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

@Composable
private fun Key(
    modifier: Modifier = Modifier,
    label: String,
    wide: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    OutlinedButton(
        modifier = modifier.then(
            if (wide) Modifier.size(width = 128.dp, height = 40.dp) else Modifier.size(40.dp),
        ),
        onClick = onClick,
        interactionSource = interactionSource,
        contentPadding = PaddingValues(0.dp),
        border = BorderStroke(
            width = if (focused) 3.dp else 1.dp,
            color = if (focused) SlothColors.PaleBark else SlothColors.Lichen,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Preview
@Composable
private fun SearchScreenPreview() {
    SearchScreen(
        remoteUrl = "http://192.168.4.141:8700/remote",
        state = SearchUiState(query = "SEVER"),
        loadPoster = { null },
        onKeyClicked = {},
        onSpaceClicked = {},
        onDeleteClicked = {},
        onClearClicked = {},
        onTitleClicked = {},
    )
}

/** A QR code for the remote page, so a phone can type or dictate the search instead. */
@Composable
private fun PhoneRemoteHint(remoteUrl: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QrCode(
            modifier = Modifier.size(120.dp),
            text = remoteUrl,
        )
        Text(
            text = "Search from your phone",
            style = MaterialTheme.typography.titleMedium,
            color = SlothColors.Lichen,
        )
    }
}
