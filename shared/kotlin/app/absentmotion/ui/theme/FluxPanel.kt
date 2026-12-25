package app.absentmotion.ui.theme

import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** FLUX glass-panel outline: a subtle 1 dp white-to-mint gradient. */
fun Modifier.fluxPanelBorder(shape: Shape = RectangleShape): Modifier =
    border(
        width = 1.dp,
        brush = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.28f),
                Am.Accent.copy(alpha = 0.48f),
                Color.White.copy(alpha = 0.10f),
            ),
        ),
        shape = shape,
    )
