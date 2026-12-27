package app.flux.ui.editor.effects

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flux.R
import app.flux.editor.EditorState
import app.flux.ui.AppDialog
import app.flux.ui.editor.AiEditPlanner
import app.flux.ai.AiChatBackends
import app.flux.ai.AiChatState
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
    var thinking by remember { mutableStateOf(false) }
    val chatScope = rememberCoroutineScope()
    val runtime = remember { AiChatBackends.current }
    val idleRuntimeState = remember { MutableStateFlow(AiChatState()) }
    val runtimeState by (runtime?.state ?: idleRuntimeState).collectAsState()
    val modelErrorText = stringResource(R.string.ai_edit_chat_model_error)
    var streamingText by remember { mutableStateOf("") }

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
        if (reply.style != null) activeStyle = reply.style
        if (reply.durationMs != null) targetDurationMs = reply.durationMs
        prompt = ""
        thinking = true
        streamingText = ""
        chatScope.launch {
            try {
                if (runtime != null && runtimeState.ready) {
                    runtime.sendMessage(command) { token -> streamingText = (streamingText + token).take(5000) }
                    messages += AiEditChatEntry(user = false, text = streamingText.trim().ifEmpty { "…" })
                } else {
                    delay(520)
                    messages += AiEditChatEntry(user = false, reply = reply)
                }
            } catch (failure: Exception) {
                messages += AiEditChatEntry(
                    user = false,
                    text = failure.localizedMessage?.take(300) ?: modelErrorText,
                )
            } finally {
                streamingText = ""
                thinking = false
            }
        }
    }

    LaunchedEffect(messages.size, thinking) {
        chatScroll.animateScrollTo(chatScroll.maxValue)
    }

    AppDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AiEditAvatar(Modifier.size(54.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("FLUX AI", color = Am.OnDark, fontSize = 19.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Text(stringResource(R.string.ai_edit_chat_subtitle), color = Am.Caption, fontSize = 11.sp)
                }
            }
        },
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
                        if (thinking && streamingText.isEmpty()) AiEditThinkingRow()
                        if (thinking && streamingText.isNotEmpty()) AiEditChatBubble(AiEditChatEntry(user = false, text = streamingText))
                    }
                }
                if (runtime != null) AiLocalModelCard(
                    state = runtimeState,
                    onDownload = { chatScope.launch { runCatching { runtime.downloadModel() } } },
                    onLoad = { chatScope.launch { runCatching { runtime.loadModel() } } },
                )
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
                            .background(Color(0xFF8B5CF6))
                            .clickable(enabled = prompt.isNotBlank() && !thinking) { sendMessage() }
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
                enabled = canApply && !thinking,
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

@Composable
private fun AiLocalModelCard(state: AiChatState, onDownload: () -> Unit, onLoad: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF21172F)).border(1.dp, Color(0xFF674A91), RoundedCornerShape(14.dp)).padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        when {
            state.ready -> Text(stringResource(R.string.ai_local_model_active), color = Color(0xFFC4B5FD), fontSize = 11.sp)
            state.loading -> {
                Text(stringResource(R.string.ai_local_model_starting), color = Color(0xFFC4B5FD), fontSize = 11.sp)
                androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(0xFFA78BFA))
            }
            state.downloadProgress != null -> {
                val progress = state.downloadProgress.coerceIn(0f, 1f)
                Text(stringResource(R.string.ai_local_model_progress, (progress * 100).toInt()), color = Color(0xFFC4B5FD), fontSize = 11.sp)
                androidx.compose.material3.LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = Color(0xFFA78BFA))
            }
            state.downloaded -> Text(
                stringResource(R.string.ai_local_model_downloaded),
                color = Color(0xFFC4B5FD), fontSize = 11.sp, lineHeight = 15.sp,
            )
            else -> Text(
                stringResource(R.string.ai_local_model_download_prompt),
                color = Color(0xFFC4B5FD), fontSize = 11.sp, lineHeight = 15.sp,
            )
        }
        state.error?.let { Text(it, color = Am.Warning, fontSize = 11.sp, lineHeight = 15.sp) }
        if (!state.ready && !state.loading && state.downloadProgress == null) {
            Text(
                if (state.downloaded) stringResource(R.string.ai_local_model_start_button) else stringResource(R.string.ai_local_model_download_button),
                Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF7546B8))
                    .clickable { if (state.downloaded) onLoad() else onDownload() }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                color = Color.White, fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            )
        }
    }
}

private data class AiEditChatEntry(
    val user: Boolean,
    val text: String? = null,
    val reply: AiEditReply? = null,
)

@Composable
private fun AiEditAvatar(modifier: Modifier = Modifier, thinking: Boolean = false, animated: Boolean = true) {
    val transition = rememberInfiniteTransition()
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = if (animated || thinking) 1.06f else 1f,
        animationSpec = if (animated || thinking) infiniteRepeatable(tween(1450, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse) else tween(0),
    )
    val eyeOpen by animateFloatAsState(
        targetValue = if (thinking) 0.58f else 1f,
        animationSpec = tween(220),
    )
    Canvas(modifier) {
        val unit = minOf(size.width, size.height)
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFBFA2FF).copy(alpha = 0.42f), Color(0xFF8B5CF6).copy(alpha = 0.02f)),
                center = center,
                radius = unit * 0.53f * pulse,
            ),
            radius = unit * 0.53f * pulse,
        )
        drawCircle(Color(0xFF8B5CF6).copy(alpha = 0.26f), unit * 0.43f * pulse, center)
        drawCircle(
            brush = Brush.linearGradient(listOf(Color(0xFFC4B5FD), Color(0xFF7C3AED), Color(0xFF5B21B6))),
            radius = unit * 0.34f,
            center = center,
        )
        val eyeWidth = unit * 0.055f
        val eyeHeight = unit * 0.105f * eyeOpen
        val eyeY = center.y - unit * 0.045f
        for (direction in listOf(-1f, 1f)) {
            drawRoundRect(
                color = Color(0xFFFFFBFF),
                topLeft = Offset(center.x + direction * unit * 0.12f - eyeWidth / 2f, eyeY - eyeHeight / 2f),
                size = Size(eyeWidth, eyeHeight.coerceAtLeast(unit * 0.018f)),
                cornerRadius = CornerRadius(eyeWidth, eyeWidth),
            )
        }
        val smile = Path().apply {
            moveTo(center.x - unit * 0.09f, center.y + unit * 0.095f)
            quadraticTo(center.x, center.y + unit * 0.17f, center.x + unit * 0.09f, center.y + unit * 0.095f)
        }
        drawPath(smile, Color(0xFFFFFBFF), style = Stroke(width = unit * 0.025f, cap = StrokeCap.Round))
    }
}

@Composable
private fun AiEditThinkingRow() {
    val transition = rememberInfiniteTransition()
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), repeatMode = RepeatMode.Reverse),
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        AiEditAvatar(Modifier.size(30.dp), thinking = true)
        Row(
            Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF2A203D)).padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { index ->
                Box(Modifier.size(5.dp).clip(RoundedCornerShape(50)).background(Color(0xFFC4B5FD).copy(alpha = (pulse - index * 0.16f).coerceIn(0.2f, 1f))))
            }
        }
    }
}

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
        verticalAlignment = Alignment.Top,
        horizontalArrangement = if (entry.user) Arrangement.End else Arrangement.Start,
    ) {
        if (!entry.user) AiEditAvatar(Modifier.size(30.dp), animated = false)
        Column(
            Modifier.widthIn(max = 320.dp).padding(horizontal = if (entry.user) 0.dp else 3.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (entry.user) Color(0xFF7042C4) else Color(0xFF2A203D))
                .then(if (entry.user) Modifier else Modifier.border(1.dp, Color(0xFF604487), RoundedCornerShape(14.dp)))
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
