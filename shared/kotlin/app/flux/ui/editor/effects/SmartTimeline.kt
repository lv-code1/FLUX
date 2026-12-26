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
import app.flux.ui.editor.AiEditPlanner
import app.flux.ui.editor.SmartTimelinePlanner
import app.flux.ui.home.DialogPill
import app.flux.ui.theme.Am
import app.flux.ui.theme.TilePress
import app.flux.ui.theme.pressScale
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
    val welcome = stringResource(R.string.ai_edit_chat_welcome)
    val messages = remember(welcome) {
        mutableStateListOf(AiEditChatEntry(user = false, text = welcome))
    }
    val chatScroll = rememberScrollState()
    var prompt by remember { mutableStateOf("") }
    var activeStyle by remember { mutableStateOf<AiEditStyle?>(null) }
    var targetDurationMs by remember { mutableStateOf<Long?>(null) }

    val scene = state.scene
    val editableLayers = scene.layers.filterNot { it.timingLocked }
    val lockedCount = scene.layers.size - editableLayers.size
    val plan = remember(editableLayers, scene.fps, targetDurationMs) {
        if (targetDurationMs == null || editableLayers.isEmpty()) null
        else runCatching {
            SmartTimelinePlanner.sequential(editableLayers.map { it.id }, scene.fps, targetDurationMs!!)
        }.getOrNull()
    }
    val canApply = !state.lookOnly && !state.playing && plan?.placements?.isNotEmpty() == true

    fun sendMessage() {
        val command = prompt.trim()
        if (command.isEmpty()) return
        val reply = AiEditPlanner.reply(command, activeStyle, targetDurationMs)
        messages += AiEditChatEntry(user = true, text = command)
        messages += AiEditChatEntry(user = false, reply = reply)
        if (reply.style != null) activeStyle = reply.style
        if (reply.durationMs != null) targetDurationMs = reply.durationMs
        prompt = ""
    }

    LaunchedEffect(messages.size) {
        chatScroll.animateScrollTo(chatScroll.maxValue)
    }

    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_smart_timeline_title), color = Am.OnDark) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 150.dp, max = 275.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Am.Field)
                        .padding(10.dp),
                ) {
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(chatScroll),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        messages.forEach { entry -> AiEditChatBubble(entry) }
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { next -> prompt = next.take(500) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.ai_edit_chat_placeholder)) },
                    minLines = 1,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        stringResource(R.string.ai_edit_chat_send),
                        Modifier.clip(RoundedCornerShape(18.dp))
                            .background(Am.Accent)
                            .clickable(enabled = prompt.isNotBlank()) { sendMessage() }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        color = Am.OnDark,
                        fontSize = 13.sp,
                    )
                }
                when {
                    editableLayers.isEmpty() -> Text(
                        stringResource(R.string.ai_smart_timeline_empty),
                        color = Am.Warning,
                        fontSize = 12.sp,
                    )
                    plan != null -> Text(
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
                    stringResource(R.string.ai_edit_chat_scope_note),
                    color = Am.Caption,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
        },
        confirmButton = {
            DialogPill(
                stringResource(R.string.ai_smart_timeline_apply),
                enabled = canApply,
            ) {
                if (!canApply) return@DialogPill
                val activePlan = requireNotNull(plan)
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
                stringResource(R.string.ai_edit_chat_close),
                primary = false,
                editor = true,
                onClick = onDismiss,
            )
        },
        containerColor = Am.Field,
    )
}

private data class AiEditChatEntry(
    val user: Boolean,
    val text: String? = null,
    val reply: AiEditReply? = null,
)

@Composable
private fun AiEditChatBubble(entry: AiEditChatEntry) {
    val reply = entry.reply
    val content = when (reply?.kind) {
        AiEditReplyKind.Help -> stringResource(R.string.ai_edit_chat_help)
        AiEditReplyKind.Plan -> {
            val style = reply.style ?: AiEditStyle.Balanced
            val duration = reply.durationMs ?: style.defaultDurationMs
            stringResource(
                R.string.ai_edit_chat_plan_reply,
                stringResource(style.titleRes),
                stringResource(style.guidanceRes),
                formatSeconds(duration),
            )
        }
        null -> entry.text.orEmpty()
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (entry.user) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            Modifier.widthIn(max = 320.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (entry.user) Am.Accent else Am.PanelInset)
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                stringResource(if (entry.user) R.string.ai_edit_chat_you else R.string.ai_edit_chat_assistant),
                color = Am.OnDark.copy(alpha = 0.72f),
                fontSize = 9.sp,
            )
            Text(content, color = Am.OnDark, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

private fun formatSeconds(milliseconds: Long): String =
    String.format(Locale.US, "%.2f", milliseconds / 1000.0)
