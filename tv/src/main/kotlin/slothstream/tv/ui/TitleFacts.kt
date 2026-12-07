package slothstream.tv.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import slothstream.shared.MediaType
import slothstream.shared.TitleDetail

/** Year, length and ratings on one line, spaced apart rather than joined by separators. */
@Composable
fun TitleFacts(
    detail: TitleDetail,
    modifier: Modifier = Modifier,
) {
    val regularSeasons = detail.seasons.count { it.number > 0 }
    val facts = listOfNotNull(
        detail.summary.year?.toString(),
        when (detail.summary.type) {
            MediaType.MOVIE -> detail.runtimeMinutes?.let { "${it / 60}h ${it % 60}m" }
            MediaType.SHOW -> regularSeasons.takeIf { it > 0 }?.let { if (it == 1) "1 season" else "$it seasons" }
        },
        detail.ratings.rottenTomatoesPercent?.let { "Critics $it%" },
        detail.ratings.imdbRating?.let { "IMDb $it" },
        detail.ratings.tmdbPercent?.let { "Audience $it%" },
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        facts.forEach { fact ->
            Text(
                text = fact,
                style = MaterialTheme.typography.titleMedium,
                color = SlothColors.Lichen,
            )
        }
    }
}
