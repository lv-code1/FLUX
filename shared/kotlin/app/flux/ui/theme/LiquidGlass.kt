package app.flux.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import app.flux.globalState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object LiquidGlass {
    var enabled: Boolean by globalState { mutableStateOf(true) }
}

fun Modifier.liquidGlass(
    shape: Shape,
    baseColor: Color,
    enabled: Boolean = LiquidGlass.enabled,
): Modifier {
    if (!enabled) return clip(shape).background(baseColor, shape)

    val surface = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.30f),
            baseColor.copy(alpha = 0.86f),
            Am.Accent.copy(alpha = 0.10f),
            baseColor.copy(alpha = 0.92f),
        ),
    )
    val rim = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.68f),
            Am.Accent.copy(alpha = 0.30f),
            Color.White.copy(alpha = 0.18f),
        ),
    )
    return clip(shape)
        .background(surface, shape)
        .border(1.dp, rim, shape)
}
