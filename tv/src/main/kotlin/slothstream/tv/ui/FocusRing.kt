package slothstream.tv.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FocusRingShape = RoundedCornerShape(10.dp)

/** An ochre ring around a focused card, with a gap of background between it and the art. */
fun Modifier.focusRing(focused: Boolean): Modifier = this
    .border(
        width = 2.dp,
        color = if (focused) SlothColors.Ochre else Color.Transparent,
        shape = FocusRingShape,
    )
    .padding(4.dp)
