package app.flux.ui.editor.effects

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flux.R
import app.flux.editor.EditorState
import app.flux.ui.AppDialog
import app.flux.ui.editor.SmartTimelinePlanner
import app.flux.ui.home.DialogPill
import app.flux.ui.theme.Am
import app.flux.ui.theme.TilePress
import app.flux.ui.theme.pressScale
import kotlin.math.roundToLong
import java.util.Locale

@Composable
internal fun SmartTimelineTile(state: EditorState) {
    var showDialog by remember { mutableStateOf(false) }
    val editableCount = state.scene.layers.count { !it.timingLocked }
    val enabled = !state.lookOnly

    Column(Modifier.width(100.dp).padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val press = remember { MutableInteractionSource() }
        Column(
            Modifier
                .pressScale(press, TilePress)
                .alpha(if (enabled) 1f else 0.35f)
                .clickable(
                    press,
                    LocalIndication.current,
                    enabled = enabled,
                    role = Role.Button,
                ) { showDialog = true },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AiBackdrop(Modifier.size(93.dp).clip(RoundedCornerShape(5.dp)), app.flux.ai.AiAction.Split)
            Text(
                stringResource(R.string.ai_smart_timeline_title),
                Modifier.fillMaxWidth().height(26.dp).padding(top = 4.dp),
                color = Am.OnDark,
                fontSize = 8.sp,
                lineHeight = 9.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
            )
        }
        Text(
            stringResource(R.string.ai_smart_timeline_layers, editableCount),
            Modifier.fillMaxWidth().height(16.dp),
            color = Am.OnDark.copy(alpha = 0.7f),
            fontSize = 8.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 1,
        )
    }

    if (showDialog) SmartTimelineDialog(state) { showDialog = false }
}

@Composable
private fun SmartTimelineDialog(state: EditorState, onDismiss: () -> Unit) {
    var durationText by remember { mutableStateOf("0.1") }
    val scene = state.scene
    val editableLayers = scene.layers.filterNot { it.timingLocked }
    val lockedCount = scene.layers.size - editableLayers.size
    val durationMs = parseDurationMs(durationText)
    val plan = remember(editableLayers, scene.fps, durationMs) {
        if (durationMs == null || editableLayers.isEmpty()) null
        else runCatching {
            SmartTimelinePlanner.sequential(editableLayers.map { it.id }, scene.fps, durationMs)
        }.getOrNull()
    }
    val canApply = !state.lookOnly && !state.playing && plan?.placements?.isNotEmpty() == true

    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_smart_timeline_title), color = Am.OnDark) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.ai_smart_timeline_description),
                    color = Am.OnDark,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { next ->
                        val clean = next.filter { it.isDigit() || it == '.' || it == ',' }
                        if (clean.count { it == '.' || it == ',' } <= 1 && clean.length <= 7) durationText = clean
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.ai_smart_timeline_duration)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                when {
                    editableLayers.isEmpty() -> Text(
                        stringResource(R.string.ai_smart_timeline_empty),
                        color = Am.Warning,
                        fontSize = 12.sp,
                    )
                    plan == null -> Text(
                        stringResource(R.string.ai_smart_timeline_invalid),
                        color = Am.Warning,
                        fontSize = 12.sp,
                    )
                    else -> Text(
                        stringResource(
                            R.string.ai_smart_timeline_preview,
                            plan.placements.size,
                            plan.framesPerLayer,
                            formatSeconds(plan.totalDurationMs),
                        ),
                        color = Am.Accent,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
                if (lockedCount > 0) Text(
                    stringResource(R.string.ai_smart_timeline_locked, lockedCount),
                    color = Am.Warning,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
                if (state.playing) Text(
                    stringResource(R.string.ai_smart_timeline_pause),
                    color = Am.Warning,
                    fontSize = 12.sp,
                )
                Text(
                    stringResource(R.string.ai_smart_timeline_note),
                    color = Am.Caption,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        },
        confirmButton = {
            DialogPill(
                stringResource(R.string.ai_smart_timeline_apply),
                Modifier.alpha(if (canApply) 1f else 0.45f),
            ) {
                if (!canApply) return@DialogPill
                val activePlan = plan ?: return@DialogPill
                val placements = activePlan.placements.associateBy { it.layerId }
                state.edit { current ->
                    current.updateAll(placements.keys) { layer ->
                        val placement = placements[layer.id] ?: return@updateAll layer
                        layer.withTimes(
                            current.frameStart(placement.startFrame),
                            current.frameEnd(placement.endFrame),
                        )
                    }
                }
                state.effectBrowserOpen = false
                onDismiss()
            }
        },
        dismissButton = {
            DialogPill(
                stringResource(R.string.cancel),
                primary = false,
                editor = true,
                onClick = onDismiss,
            )
        },
        containerColor = Am.Field,
    )
}

private fun parseDurationMs(text: String): Long? {
    val seconds = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    if (!seconds.isFinite() || seconds <= 0.0 || seconds > 60.0) return null
    return (seconds * 1000.0).roundToLong().coerceAtLeast(1L)
}

private fun formatSeconds(milliseconds: Long): String =
    String.format(Locale.US, "%.2f", milliseconds / 1000.0)
