package slothstream.tv.launcher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import slothstream.tv.AppLauncher
import slothstream.tv.nav.Navigator
import slothstream.tv.nav.Screen

/** Moonlight runs full screen over the app; this screen is there again when it exits. */
@Composable
fun LauncherRoute(
    launcher: AppLauncher,
    navigator: Navigator,
) {
    val scope = rememberCoroutineScope()

    LauncherScreen(
        onMoviesClicked = { navigator.goTo(Screen.Home) },
        onGamesClicked = { scope.launch { launcher.launchMoonlight() } },
    )
}
