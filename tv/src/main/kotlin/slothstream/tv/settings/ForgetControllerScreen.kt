package slothstream.tv.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import slothstream.tv.pairing.BluetoothDevice
import slothstream.tv.ui.SlothColors
import slothstream.tv.ui.SlothTheme
import slothstream.tv.ui.TvButton

/** A confirm dialog for unpairing [device]. Focus starts on Cancel, so a stray press forgets nothing. */
@Composable
fun ForgetControllerScreen(
    device: BluetoothDevice,
    onForgetClicked: () -> Unit,
    onCancelClicked: () -> Unit,
) {
    val cancel = remember { FocusRequester() }
    LaunchedEffect(Unit) { cancel.requestFocus() }
    SlothTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .background(
                            color = SlothColors.Understory,
                            shape = RoundedCornerShape(24.dp),
                        )
                        .padding(40.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = "Forget ${device.name}?",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "It stops reconnecting to this box. To use it again, pair it like a new controller.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SlothColors.Lichen,
                    )
                    Row(
                        modifier = Modifier.padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        TvButton(
                            modifier = Modifier.focusRequester(cancel),
                            text = "Cancel",
                            onClick = onCancelClicked,
                        )
                        TvButton(
                            text = "Forget",
                            onClick = onForgetClicked,
                        )
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun ForgetControllerScreenPreview() {
    ForgetControllerScreen(
        device = BluetoothDevice(
            address = "A0:5A:5C:00:00:01",
            name = "DualSense Wireless Controller",
            connected = true,
        ),
        onForgetClicked = {},
        onCancelClicked = {},
    )
}
