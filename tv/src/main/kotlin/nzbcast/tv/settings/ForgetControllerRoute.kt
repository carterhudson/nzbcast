package nzbcast.tv.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import nzbcast.tv.nav.Navigator
import nzbcast.tv.nav.Screen
import nzbcast.tv.pairing.Bluetoothctl
import nzbcast.tv.ui.rememberViewModelScope

@Composable
fun ForgetControllerRoute(
    screen: Screen.ForgetController,
    navigator: Navigator,
) {
    val scope = rememberViewModelScope()
    val viewModel = remember(screen) {
        ForgetControllerViewModel(
            device = screen.device,
            bluetooth = Bluetoothctl(),
            scope = scope,
        )
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ForgetControllerViewModel.Effect.Close -> navigator.goBack()
            }
        }
    }

    ForgetControllerScreen(
        device = screen.device,
        onForgetClicked = viewModel::onForgetClicked,
        onCancelClicked = navigator::goBack,
    )
}
