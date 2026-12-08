package slothstream.tv.launcher

import androidx.compose.runtime.Composable
import slothstream.tv.nav.Navigator
import slothstream.tv.nav.Screen

@Composable
fun LauncherRoute(navigator: Navigator) {
    LauncherScreen(
        onMoviesClicked = { navigator.goTo(Screen.Home) },
        onGamesClicked = { navigator.goTo(Screen.Games) },
    )
}
