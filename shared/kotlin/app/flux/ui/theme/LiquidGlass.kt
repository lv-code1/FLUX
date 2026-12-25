package app.flux.ui.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight

@Composable
fun rememberLiquidGlassBackdrop(): LayerBackdrop = rememberLayerBackdrop()

fun Modifier.captureLiquidGlass(backdrop: LayerBackdrop): Modifier = layerBackdrop(backdrop)

/**
 * Draws the real Backdrop liquid-glass effect (blur, vibrancy, lens refraction
 * and highlight) over the content recorded by [backdrop].
 */
fun Modifier.liquidGlassPanel(
    backdrop: Backdrop,
    shape: Shape,
    surfaceColor: Color,
): Modifier = drawBackdrop(
    backdrop = backdrop,
    shape = { shape },
    effects = {
        vibrancy()
        blur(20f.dp.toPx())
        lens(12f.dp.toPx(), 18f.dp.toPx())
    },
    highlight = { Highlight.Default.copy(alpha = 0.68f) },
    onDrawSurface = { drawRect(surfaceColor) },
)

/** A clickable glass control using the same Backdrop treatment as the dock. */
@Composable
fun LiquidGlassButton(
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    surfaceColor: Color,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .liquidGlassPanel(backdrop, shape, surfaceColor)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
