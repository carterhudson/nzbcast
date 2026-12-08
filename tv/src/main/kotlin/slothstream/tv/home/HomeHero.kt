package slothstream.tv.home

import androidx.compose.ui.unit.DpSize
import slothstream.tv.ui.TitleHeading
import slothstream.tv.ui.rememberImage
import androidx.compose.runtime.getValue
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import slothstream.shared.TitleDetail
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.TitleFacts
import slothstream.tv.ui.backdropKey
import slothstream.tv.ui.factsKey
import slothstream.tv.ui.fadeWithScreen
import slothstream.tv.ui.sharedBetweenScreens

/** Room for the focused title's name, facts and two lines of synopsis, so the rows do not jump as focus moves. */
private val HERO_HEIGHT = 180.dp

/** The focused title's name, facts and synopsis; blank until its details arrive. */
@Composable
internal fun HeroText(
    hero: TitleDetail?,
    loadImage: suspend (String) -> ImageBitmap?,
) {
    Column(
        modifier = Modifier
            .height(HERO_HEIGHT)
            .padding(top = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (hero == null) return@Column

        TitleHeading(
            summary = hero.summary,
            logoUrl = hero.logoUrl,
            loadImage = loadImage,
            logoSize = DpSize(width = 340.dp, height = 52.dp),
            maxLines = 1,
        )
        TitleFacts(
            detail = hero,
            modifier = Modifier.sharedBetweenScreens(factsKey(hero.summary)),
        )
        Text(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fadeWithScreen(),
            // TMDB synopses sometimes carry blank lines, which would spend one of the two lines on nothing.
            text = hero.overview
                .replace(Regex("\\s+"), " ")
                .trim(),
            style = MaterialTheme.typography.bodyLarge,
            color = SlothColors.Text.copy(alpha = 0.85f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The focused title's backdrop in the top right, fading into the canopy toward the text and the rows. A new
 * backdrop crossfades in slowly: the screen's one piece of motion that the user did not ask for.
 */
@Composable
internal fun BoxScope.HeroBackdrop(
    url: String?,
    loadImage: suspend (String) -> ImageBitmap?,
) {
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .fillMaxWidth(0.66f)
            .aspectRatio(16f / 9f)
            // The image and its fades move as one, so the edges stay soft as it grows into the title's page.
            .then(
                if (url != null) {
                    Modifier.sharedBetweenScreens(
                        key = backdropKey(url),
                        inFront = false,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        Crossfade(
            targetState = url,
            animationSpec = tween(durationMillis = 700),
        ) { backdropUrl ->
            val backdrop by rememberImage(
                url = backdropUrl,
                loadImage = loadImage,
            )
            backdrop?.let { image ->
                Image(
                    modifier = Modifier.fillMaxSize(),
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to SlothColors.Background,
                        0.35f to SlothColors.Background.copy(alpha = 0.7f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.4f to Color.Transparent,
                        1f to SlothColors.Background,
                    ),
                ),
        )
        // Keeps the top bar's Search and Settings readable over a bright backdrop.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to SlothColors.Background.copy(alpha = 0.8f),
                        0.3f to Color.Transparent,
                    ),
                ),
        )
    }
}
