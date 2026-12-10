package nzbcast.tv.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nzbcast.tv.ui.AppColors
import nzbcast.tv.ui.AppTheme

/** The menu's width while closed; sections leave this much room on their left. */
val SIDE_MENU_WIDTH = 56.dp

private val OPEN_WIDTH = 190.dp
private const val MOTION_MILLIS = 220

/** The menu's entries on the TV, top to bottom, as Up and Down step through them. */
val MENU_SECTIONS: List<Screen> = listOf(Screen.Search, Screen.Home, Screen.Games, Screen.Settings)

private class Section(
    val screen: Screen,
    val label: String,
    val icon: ImageVector,
)

private val TOP_SECTIONS = listOf(
    Section(
        screen = Screen.Search,
        label = "Search",
        icon = strokeIcon("M18 11A7 7 0 1 1 4 11A7 7 0 1 1 18 11M20 20L16 16"),
    ),
    Section(
        screen = Screen.Home,
        label = "Home",
        icon = strokeIcon("M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"),
    ),
    Section(
        screen = Screen.Games,
        label = "Games",
        icon = strokeIcon("M6 8h12a4 4 0 0 1 4 4v1a4 4 0 0 1-7 2.6L14 14h-4l-1 1.6A4 4 0 0 1 2 13v-1a4 4 0 0 1 4-4zM7 11v3M5.5 12.5h3"),
    ),
)

private val SETTINGS = Section(
    screen = Screen.Settings,
    label = "Settings",
    icon = strokeIcon(
        "M15 12A3 3 0 1 1 9 12A3 3 0 1 1 15 12M12 2v3M12 19v3M2 12h3M19 12h3" +
            "M4.9 4.9l2.1 2.1M17 17l2.1 2.1M4.9 19.1L7 17M17 7l2.1-2.1",
    ),
)

/**
 * Icons down the left edge of every section. It never takes focus: Main opens it (Left at a row's start, or Back)
 * and steps [highlighted] with the pad while focus stays on the item the viewer left, so closing returns to it.
 * Open, it widens to show labels over the dimmed screen.
 */
@Composable
fun SideMenu(
    /** The entries this device shows, from [MENU_SECTIONS]. */
    sections: List<Screen>,
    current: Screen,
    open: Boolean,
    highlighted: Screen,
    onSectionClicked: (Screen) -> Unit,
) {
    val width by animateDpAsState(
        targetValue = if (open) OPEN_WIDTH else SIDE_MENU_WIDTH,
        animationSpec = tween(MOTION_MILLIS),
        label = "menu width",
    )
    val dim by animateFloatAsState(
        targetValue = if (open) 1f else 0f,
        animationSpec = tween(MOTION_MILLIS),
        label = "menu dim",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (dim > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(dim)
                    .background(AppColors.Background.copy(alpha = 0.72f))
                    .background(
                        Brush.horizontalGradient(
                            0f to AppColors.Background,
                            0.25f to AppColors.Background.copy(alpha = 0.6f),
                            0.5f to Color.Transparent,
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier
                .width(width)
                .fillMaxHeight()
                .padding(
                    start = 10.dp,
                    top = 36.dp,
                    bottom = 32.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TOP_SECTIONS.filter { it.screen in sections }.forEach { section ->
                MenuItem(
                    section = section,
                    open = open,
                    current = section.screen == current,
                    highlighted = open && section.screen == highlighted,
                    onClick = { onSectionClicked(section.screen) },
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            MenuItem(
                section = SETTINGS,
                open = open,
                current = SETTINGS.screen == current,
                highlighted = open && SETTINGS.screen == highlighted,
                onClick = { onSectionClicked(SETTINGS.screen) },
            )
        }
    }
}

/** Closed, the current section's icon sits in an accent pill; open, the highlighted entry has it instead. */
@Composable
private fun MenuItem(
    section: Section,
    open: Boolean,
    current: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val accented = if (open) highlighted else current
    val fill by animateColorAsState(
        targetValue = when {
            accented -> AppColors.Accent
            open && current -> AppColors.Raised
            else -> Color.Transparent
        },
        animationSpec = tween(MOTION_MILLIS),
        label = "menu item fill",
    )
    val ink = when {
        accented -> AppColors.Background
        open -> AppColors.Text
        else -> AppColors.Muted
    }

    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(fill)
            // A tap, not clickable: clickable would make the entry focusable.
            .pointerInput(onClick) { detectTapGestures { onClick() } }
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            modifier = Modifier.size(14.dp),
            imageVector = section.icon,
            contentDescription = section.label,
            tint = ink,
        )
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(MOTION_MILLIS)) + expandHorizontally(tween(MOTION_MILLIS)),
            exit = fadeOut(tween(MOTION_MILLIS)) + shrinkHorizontally(tween(MOTION_MILLIS)),
        ) {
            Text(
                modifier = Modifier.padding(end = 8.dp),
                text = section.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                color = ink,
            )
        }
    }
}

/** A 24-unit outline icon from SVG path data, so the app ships its few icons without an icon library. */
internal fun strokeIcon(pathData: String): ImageVector = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).addPath(
    pathData = PathParser().parsePathString(pathData).toNodes(),
    fill = null,
    stroke = SolidColor(Color.White),
    strokeLineWidth = 2f,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
).build()

@Preview
@Composable
private fun SideMenuOpenPreview() {
    AppTheme {
        SideMenu(
            sections = MENU_SECTIONS,
            current = Screen.Home,
            open = true,
            highlighted = Screen.Games,
            onSectionClicked = {},
        )
    }
}
