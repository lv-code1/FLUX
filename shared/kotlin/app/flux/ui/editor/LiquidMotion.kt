package app.flux.ui.editor

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Compact liquid-style page dock. Tap a capsule to switch pages, or long-press
 * and drag across the dock to scrub between pages before releasing.
 */
@Composable
internal fun LiquidPageDock(
    pageCount: Int,
    currentPage: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pageCount <= 1) return
    var dragging by remember(pageCount) { mutableStateOf(false) }
    var dragPage by remember(pageCount) { mutableIntStateOf(currentPage) }
    BoxWithConstraints(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xB8171B20))
            .pointerInput(pageCount, maxWidth) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        dragging = true
                        dragPage = ((offset.x / size.width) * pageCount).toInt().coerceIn(0, pageCount - 1)
                    },
                    onDragEnd = {
                        dragging = false
                        onSelect(dragPage)
                    },
                    onDragCancel = { dragging = false },
                    onDrag = { change, _ ->
                        change.consume()
                        dragPage = ((change.position.x / size.width) * pageCount).toInt().coerceIn(0, pageCount - 1)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(pageCount) { index ->
                val selected = (if (dragging) dragPage else currentPage) == index
                val width by animateDpAsState(
                    targetValue = if (selected) (if (dragging) 30.dp else 22.dp) else 6.dp,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
                    label = "liquid-dock-item",
                )
                Box(
                    Modifier.weight(1f).height(28.dp).clickable { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(width, if (selected && dragging) 9.dp else 6.dp)
                            .then(if (selected) Modifier.shadow(7.dp, CircleShape, ambientColor = Color(0x8800FFA8), spotColor = Color(0x8800FFA8)) else Modifier)
                            .clip(CircleShape)
                            .background(if (selected) Color(0xFF00FFA8) else Color(0x667F8990)),
                    )
                }
            }
        }
        if (dragging) {
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = 3.dp).size(4.dp)
                    .clip(CircleShape).background(Color.White.copy(alpha = 0.85f)),
            )
        }
    }
}
