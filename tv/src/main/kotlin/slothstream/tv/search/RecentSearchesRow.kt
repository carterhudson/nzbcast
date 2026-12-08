package slothstream.tv.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import slothstream.tv.ui.TvButton

/** Past searches as buttons, shown while the query is empty; pressing one searches it again. */
@Composable
internal fun RecentSearchesRow(
    recent: List<String>,
    onRecentClicked: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Recent",
            style = MaterialTheme.typography.titleLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            recent.forEach { query ->
                TvButton(
                    text = query,
                    onClick = { onRecentClicked(query) },
                )
            }
        }
    }
}
