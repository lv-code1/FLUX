package app.flux.ui.editor

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
    var dragStretch by remember { mutableFloatStateOf(0f) }
    val haptics = LocalHapticFeedback.current
    val selectedFraction by animateFloatAsState(
        targetValue = (if (dragging) dragPage else currentPage).toFloat() / (pageCount - 1).coerceAtLeast(1),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "liquid-dock-position",
    )
    BoxWithConstraints(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xB8171B20))
            .pointerInput(pageCount, maxWidth) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        dragging = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        dragStretch = 1f
                        dragPage = ((offset.x / size.width) * pageCount).toInt().coerceIn(0, pageCount - 1)
                    },
                    onDragEnd = {
                        dragging = false
                        dragStretch = 0f
                        onSelect(dragPage)
                    },
                    onDragCancel = { dragging = false; dragStretch = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragStretch = (dragStretch + kotlin.math.abs(dragAmount.x) / 18f).coerceIn(0f, 1.8f)
                        val nextPage = ((change.position.x / size.width) * pageCount).toInt().coerceIn(0, pageCount - 1)
                        if (nextPage != dragPage) {
                            dragPage = nextPage
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val centerX = size.width * (0.08f + selectedFraction * 0.84f)
            val centerY = size.height / 2f
            val radiusX = 12.dp.toPx() * (1f + if (dragging) dragStretch * 0.22f else 0f)
            val radiusY = 12.dp.toPx() * (1f + if (dragging) dragStretch * 0.08f else 0f)
            val neck = if (dragging) 1.28f else 1.08f
            val liquid = Path().apply {
                moveTo(centerX - radiusX, centerY)
                cubicTo(centerX - radiusX * 0.72f, centerY - radiusY * neck, centerX + radiusX * 0.72f, centerY - radiusY * neck, centerX + radiusX, centerY)
                cubicTo(centerX + radiusX * 0.72f, centerY + radiusY * neck, centerX - radiusX * 0.72f, centerY + radiusY * neck, centerX - radiusX, centerY)
                close()
            }
            drawPath(liquid, Color(0xFF00FFA8).copy(alpha = if (dragging) 0.34f else 0.2f))
        }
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
                    Modifier.weight(1f).height(28.dp)
                        .semantics { role = Role.Tab; selected = selected }
                        .clickable { onSelect(index) },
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
    }
}
