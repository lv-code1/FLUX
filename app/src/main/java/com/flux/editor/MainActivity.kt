package com.flux.editor

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.media.MediaMetadataRetriever
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.flux.editor.export.VideoExporter
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF080A12)
private val Panel = Color(0xFF171B27)
private val Accent = Color(0xFF9B8CFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("flux", MODE_PRIVATE)
        setContent {
            var classic by remember { mutableStateOf(prefs.getBoolean("classic", false)) }
            var welcomed by remember { mutableStateOf(prefs.getBoolean("welcome_done", false)) }
            var selected by remember { mutableStateOf(prefs.getString("last_project", null)?.let(Uri::parse)) }
            var selectedAudio by remember { mutableStateOf<Uri?>(null) }
            var page by remember { mutableStateOf("home") }
            val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) selectedAudio = uri
                if (uri != null) runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) {
                    selected = uri
                    runCatching {
                        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    prefs.edit().putString("last_project", uri.toString()).apply()
                    page = "editor"
                }
            }
            MaterialTheme(colorScheme = darkColorScheme(
                background = Ink, surface = Panel, primary = Accent,
                onBackground = Color.White, onSurface = Color.White
            )) {
                Surface(Modifier.fillMaxSize(), color = Ink) {
                    if (!welcomed) {
                        WelcomeScreen {
                            prefs.edit().putBoolean("welcome_done", true).apply()
                            welcomed = true
                        }
                    } else {
                        MainContent(
                            classic = classic,
                            selected = selected,
                            selectedAudio = selectedAudio,
                            page = page,
                            onPageChange = { page = it },
                            onPickVideo = { picker.launch(arrayOf("video/*")) },
                            onPickAudio = { audioPicker.launch(arrayOf("audio/*")) },
                            onToggleTheme = {
                                classic = !classic
                                prefs.edit().putBoolean("classic", classic).apply()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeScreen(onStart: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "flux-welcome")
    val shift by transition.animateFloat(
        initialValue = -260f,
        targetValue = 520f,
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gradient-shift"
    )
    val glow by transition.animateFloat(
        initialValue = 0.48f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "glow"
    )
    val gradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFF9B8CFF), Color(0xFF66D9FF), Color(0xFFF0A6FF),
            Color(0xFF8C7BFF), Color(0xFF9B8CFF)
        ),
        start = Offset(shift, 0f),
        end = Offset(shift + 720f, 900f)
    )

    Box(Modifier.fillMaxSize().background(
        Brush.radialGradient(
            colors = listOf(Color(0xFF20203A), Ink, Ink),
            center = Offset(520f, 520f),
            radius = 1000f
        )
    )) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.9f))
            Text(
                "CREATE  ·  FEEL  ·  FLOW",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.2.sp
            )
            Spacer(Modifier.height(28.dp))
            Text(
                "FLUX",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontSize = 76.sp,
                lineHeight = 82.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = (-4).sp,
                style = MaterialTheme.typography.displayLarge.copy(brush = gradient)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "FLUX",
                fontSize = 29.sp,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Light,
                letterSpacing = 8.sp,
                color = Color.White.copy(alpha = glow * 0.72f)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Твоя идея. Твой ритм. Твой монтаж.",
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.weight(1.1f))
            Text(
                "Создавай видео без границ",
                color = Color.White.copy(alpha = 0.42f),
                fontSize = 12.sp,
                letterSpacing = 0.5.sp
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF11121B)
                )
            ) {
                Text(
                    "Приступим.",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainContent(
    classic: Boolean,
    selected: Uri?,
    selectedAudio: Uri?,
    page: String,
    onPageChange: (String) -> Unit,
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val exportContext = LocalContext.current
    var filter by remember(selected) { mutableStateOf("Оригинал") }
    var editorTool by remember { mutableStateOf("Монтаж") }
    
    var glitchEnabled by remember(selected) { mutableStateOf(false) }
    var glitchIntensity by remember(selected) { mutableFloatStateOf(0.75f) }
    var glitchSensitivity by remember(selected) { mutableFloatStateOf(1.0f) }
    var glitchTrigger by remember(selected) { mutableFloatStateOf(1.0f) }
    var glitchAnalysis by remember(selected, selectedAudio) { mutableStateOf<com.flux.editor.effects.GlitchSyncAnalyzer.Analysis?>(null) }
    var analysisStatus by remember(selected, selectedAudio) { mutableStateOf("") }
    LaunchedEffect(glitchEnabled, selected, selectedAudio, glitchIntensity, glitchSensitivity, glitchTrigger) {
        if (glitchEnabled && selected != null) {
            analysisStatus = "Анализ музыки…"
            try {
                glitchAnalysis = withContext(Dispatchers.IO) {
                    val pcm = com.flux.editor.effects.AudioPcmDecoder.decode(exportContext, selectedAudio ?: selected)
                    com.flux.editor.effects.GlitchSyncAnalyzer(intensity = glitchIntensity, sensitivity = glitchSensitivity, triggerFrequency = glitchTrigger).analyze(pcm.samples, pcm.sampleRate)
                }
                analysisStatus = "Проанализировано кадров: ${glitchAnalysis?.frames?.size ?: 0}"
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { analysisStatus = "Ошибка анализа: ${e.message}" }
        }
    }
    var exportStatus by remember { mutableStateOf("") }
    var exporting by remember { mutableStateOf(false) }
    var duration by remember(selected) { mutableStateOf(0L) }
    var trim by remember(selected) { mutableStateOf(0f..1f) }
    LaunchedEffect(selected) {
        duration = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(exportContext, selected ?: return@withContext 0L)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                } finally { retriever.release() }
            }.getOrDefault(0L)
        }
    }
    val startMs = (duration * trim.start).toLong()
    val endMs = (duration * trim.endInclusive).toLong()
    var trackingEnabled by remember(selected) { mutableStateOf(false) }
    var trackingCorners by remember(selected) { mutableStateOf(false) }
    var trackingConnectors by remember(selected) { mutableStateOf(true) }
    var trackingTelemetry by remember(selected) { mutableStateOf(false) }
    var trackingOverlay by remember(selected, startMs, endMs) { mutableStateOf<com.flux.editor.effects.TrackingOverlay?>(null) }
    var trackingStatus by remember(selected) { mutableStateOf("") }
    LaunchedEffect(trackingEnabled, selected, startMs, endMs) {
        if (trackingEnabled && selected != null && trackingOverlay == null) {
            trackingStatus = "Подготовка трекинга…"
            kotlinx.coroutines.delay(350)
            trackingStatus = "Анализ движения…"
            try {
                trackingOverlay = withContext(Dispatchers.IO) { com.flux.editor.effects.TrackingOverlay.analyze(exportContext, selected, startMs, endMs) }
                trackingStatus = "Анализ завершён"
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { trackingStatus = "Ошибка: ${e.message}" }
        }
    }


    LaunchedEffect(trackingOverlay, trackingCorners, trackingConnectors, trackingTelemetry) {
        trackingOverlay?.updateStyle(
            com.flux.editor.effects.TrackingStyle(
                cornersOnly = trackingCorners,
                showConnectors = trackingConnectors,
                showTelemetry = trackingTelemetry
            )
        )
    }

    val auroraTransition = rememberInfiniteTransition(label = "flux-aurora")
    val auroraShift by auroraTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(18000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora-shift"
    )

    val videoEffects = remember(filter, glitchEnabled, glitchAnalysis, trackingEnabled, trackingOverlay) {
        fluxEffects(filter) +
            (if (glitchEnabled && glitchAnalysis != null) listOf(
                com.flux.editor.effects.GlitchSyncGlEffect(glitchAnalysis!!),
                com.flux.editor.effects.GlitchSyncTransform(glitchAnalysis!!)
            ) else emptyList()) +
            (if (trackingEnabled && trackingOverlay != null)
                listOf(androidx.media3.effect.OverlayEffect(listOf(trackingOverlay!!)))
            else emptyList())
    }
    Box(Modifier.fillMaxSize()) {
        if (!classic) Canvas(Modifier.fillMaxSize().blur(55.dp)) {
            val shift = auroraShift
            val blueCenter = Offset(size.width * (0.10f + 0.18f * shift), size.height * 0.20f)
            val mintCenter = Offset(size.width * (0.92f - 0.16f * shift), size.height * 0.78f)
            val violetCenter = Offset(size.width * (0.48f + 0.12f * shift), size.height * 0.48f)
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFF6254D8).copy(alpha = 0.58f), Color.Transparent), blueCenter, size.width * 0.72f),
                size.width * 0.72f, blueCenter
            )
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFF16A89A).copy(alpha = 0.42f), Color.Transparent), mintCenter, size.width * 0.62f),
                size.width * 0.62f, mintCenter
            )
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFB05DDB).copy(alpha = 0.28f), Color.Transparent), violetCenter, size.width * 0.48f),
                size.width * 0.48f, violetCenter
            )
        }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(12.dp)) {
        Column(Modifier.weight(1f).then(if (page == "editor") Modifier else Modifier.verticalScroll(rememberScrollState())).padding(8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("FLUX", fontSize = 30.sp, color = Color.White, fontWeight = FontWeight.Bold)
            Text(if (classic) "CLASSIC" else "LIQUID GLASS", color = Accent, fontSize = 11.sp)
        }
        when (page) {
            "home" -> {
                Text("Проекты", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Button(onClick = onPickVideo, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                    Icon(Icons.Default.Add, null)
                    Text("Новый проект")
                }
                if (selected != null) {
                    GlassPanel(classic) {
                        Text("Последний проект", fontWeight = FontWeight.Bold)
                        Text(selected.lastPathSegment ?: "Видео")
                        Button(onClick = { onPageChange("editor") }) { Text("Продолжить монтаж") }
                    }
                } else Text("Здесь появится последний импортированный клип.")
            }
            "templates" -> {
                Text("Шаблоны", fontSize = 32.sp)
                Text("Каталог шаблонов пока пуст.")
            }
            "news" -> {
                Text("Новости FLUX", fontSize = 32.sp)
                Text("Локальная тестовая версия редактора.")
            }
            "settings" -> {
                Text("Настройки", fontSize = 32.sp)
                GlassPanel(classic) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Liquid Glass")
                            Text("Стеклянное оформление", color = Color.LightGray)
                        }
                        Switch(checked = !classic, onCheckedChange = { onToggleTheme() })
                    }
                }
            }

            else -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onPageChange("home") }) { Icon(Icons.Default.ArrowBack, "Назад") }
                            Column {
                                Text("FLUX STUDIO", fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text(selected?.lastPathSegment ?: "Новый проект", color = Color.LightGray, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                        Button(onClick = {
                            if (selected != null) {
                                exporting = true
                                exportStatus = "Экспортируем MP4…"
                                runCatching {
                                    VideoExporter.export(exportContext, selected, startMs = startMs, videoEffects = videoEffects,
                                        endMs = if (duration > 0) endMs else Long.MAX_VALUE,
                                        onCompleted = { file -> exporting = false; exportStatus = "Сохранено: " + (file.lastPathSegment ?: "FLUX.mp4") },
                                        onError = { error -> exporting = false; exportStatus = "Ошибка: " + (error.message ?: "неизвестно") })
                                }.onFailure { exporting = false; exportStatus = "Ошибка: " + (it.message ?: "не удалось начать") }
                            }
                        }, enabled = selected != null && !exporting && (duration == 0L || endMs > startMs)) {
                            Text(if (exporting) "Экспорт…" else "Экспорт")
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF030409))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                        if (selected != null) VideoPreview(selected, startMs, if (duration > 0) endMs else Long.MAX_VALUE, videoEffects)
                        else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Movie, null, tint = Accent, modifier = Modifier.size(36.dp))
                            Text("Выбери видео", color = Color.LightGray)
                            OutlinedButton(onClick = onPickVideo) { Text("Импортировать") }
                        }
                    }
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF151925))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("ТАЙМЛАЙН", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = Color.LightGray)
                            Text((duration / 1000.0).toString() + " сек", color = Accent, fontSize = 11.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("V1", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Box(Modifier.weight(1f).height(32.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFF383254)), contentAlignment = Alignment.CenterStart) {
                                Text(selected?.lastPathSegment ?: "Видеодорожка", modifier = Modifier.padding(horizontal = 8.dp), color = Color.White, fontSize = 10.sp)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("A1", color = Color(0xFF63D6C5), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Box(Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFF17413F)), contentAlignment = Alignment.CenterStart) {
                                Text(selectedAudio?.lastPathSegment ?: "Аудио не добавлено", modifier = Modifier.padding(horizontal = 8.dp), color = Color.White, fontSize = 10.sp)
                            }
                            IconButton(onClick = onPickAudio, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.Add, "Добавить аудио", tint = Color(0xFF63D6C5)) }
                        }
                        if (duration > 0) {
                            RangeSlider(value = trim, onValueChange = { if ((it.endInclusive - it.start) * duration >= 100) trim = it }, enabled = !exporting)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(startMs.toString() + " ms", color = Color.LightGray, fontSize = 10.sp)
                                Text(endMs.toString() + " ms", color = Color.LightGray, fontSize = 10.sp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).clip(RoundedCornerShape(16.dp)).background(Color(0xFF1B2030)).padding(5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("Монтаж", "Аудио", "Текст", "Слои", "Эффекты", "Фильтры").forEach { tool ->
                            FilterChip(selected = editorTool == tool, onClick = { editorTool = tool }, label = { Text(tool, fontSize = 10.sp) }, enabled = !exporting)
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF151925))
                        .verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        when (editorTool) {
                            "Эффекты" -> {
                                Text("ЭФФЕКТЫ", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text("Цвет · Glitch · Tracking", color = Color.LightGray, fontSize = 11.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    listOf("Оригинал", "Моно", "Негатив").forEach { name ->
                                        FilterChip(selected = filter == name, onClick = { filter = name }, label = { Text(name) }, enabled = !exporting)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) { Text("Tracking Boxes"); Text("Отслеживание движения", color = Color.Gray, fontSize = 10.sp) }
                                    Switch(checked = trackingEnabled, onCheckedChange = { trackingEnabled = it }, enabled = selected != null && !exporting)
                                }
                                if (trackingEnabled) {
                                    Text(trackingStatus, color = Accent, fontSize = 10.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Угловые рамки", Modifier.weight(1f), fontSize = 11.sp)
                                        Switch(checked = trackingCorners, onCheckedChange = { trackingCorners = it }, enabled = !exporting)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Связи между объектами", Modifier.weight(1f), fontSize = 11.sp)
                                        Switch(checked = trackingConnectors, onCheckedChange = { trackingConnectors = it }, enabled = !exporting)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Телеметрия координат", Modifier.weight(1f), fontSize = 11.sp)
                                        Switch(checked = trackingTelemetry, onCheckedChange = { trackingTelemetry = it }, enabled = !exporting)
                                    }
                                }
                                Divider(color = Color.White.copy(alpha = 0.08f))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) { Text("GlitchSync"); Text("Музыкально-синхронные искажения", color = Color.Gray, fontSize = 10.sp) }
                                    Switch(checked = glitchEnabled, onCheckedChange = { glitchEnabled = it }, enabled = selected != null && !exporting)
                                }
                                if (glitchEnabled) {
                                    Text(analysisStatus, color = Accent, fontSize = 10.sp)
                                    Text("Интенсивность · ${(glitchIntensity * 100).toInt()}%", color = Color.LightGray, fontSize = 10.sp)
                                    Slider(value = glitchIntensity, onValueChange = { glitchIntensity = it }, valueRange = 0f..1f, enabled = !exporting)
                                    Text("Чувствительность · ${(glitchSensitivity * 100).toInt()}%", color = Color.LightGray, fontSize = 10.sp)
                                    Slider(value = glitchSensitivity, onValueChange = { glitchSensitivity = it }, valueRange = 0.1f..2f, enabled = !exporting)
                                    Text("Порог частоты · ${"%.1f".format(glitchTrigger)}", color = Color.LightGray, fontSize = 10.sp)
                                    Slider(value = glitchTrigger, onValueChange = { glitchTrigger = it }, valueRange = 0.2f..2f, enabled = !exporting)
                                }
                                Text("Сейчас применяются геометрические рывки, наклон и масштаб по музыкальным пикам. Перестановка кадров и локальная пикселизация ещё не подключены.", color = Color.LightGray, fontSize = 10.sp)
                            }
                            "Фильтры" -> {
                                Text("ЦВЕТОКОРРЕКЦИЯ", fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    listOf("Оригинал", "Моно", "Негатив").forEach { name ->
                                        FilterChip(selected = filter == name, onClick = { filter = name }, label = { Text(name) }, enabled = !exporting)
                                    }
                                }
                            }
                            "Аудио" -> {
                                Text("АУДИОДОРОЖКА", fontWeight = FontWeight.Bold)
                                Text(selectedAudio?.lastPathSegment ?: "Музыка не добавлена", color = Color.LightGray, fontSize = 11.sp)
                                Button(onClick = onPickAudio, enabled = !exporting) { Icon(Icons.Default.Add, null); Text("Добавить музыку") }
                                Text("Музыка используется для анализа GlitchSync.", color = Color.Gray, fontSize = 10.sp)
                            }
                            "Монтаж" -> {
                                Text("МОНТАЖ КЛИПА", fontWeight = FontWeight.Bold)
                                Text("Выбери диапазон на таймлайне для обрезки.", color = Color.LightGray, fontSize = 11.sp)
                                OutlinedButton(onClick = onPickVideo, enabled = !exporting) { Text("Заменить клип") }
                                OutlinedButton(onClick = { trim = 0f..1f }, enabled = !exporting) { Text("Сбросить обрезку") }
                            }
                            "Текст" -> {
                                Text("ТЕКСТОВЫЙ СЛОЙ", fontWeight = FontWeight.Bold)
                                Text("Добавление текста в композицию пока не подключено.", color = Color.LightGray, fontSize = 11.sp)
                            }
                            "Слои" -> {
                                Text("СЛОИ", fontWeight = FontWeight.Bold)
                                Text("V1 · Основное видео", color = Accent, fontSize = 11.sp)
                                Text(if (selectedAudio != null) "A1 · Музыка" else "A1 · Пустая аудиодорожка", color = Color(0xFF63D6C5), fontSize = 11.sp)
                                Text("Дополнительные видеослои и keyframes ещё не реализованы.", color = Color.Gray, fontSize = 10.sp)
                            }
                        }
                        if (exportStatus.isNotBlank()) Text(exportStatus, color = Accent, fontSize = 10.sp)
                    }
                }
            }
        }
        }
        if (page != "editor") {
            val shape = RoundedCornerShape(28.dp)
            NavigationBar(
                modifier = Modifier.fillMaxWidth().clip(shape).then(if (classic) Modifier else Modifier.fluxLens()).border(1.dp, Color.White.copy(alpha = if (classic) 0f else 0.18f), shape),
                containerColor = if (classic) Panel else Color(0xFF252A39).copy(alpha = 0.68f),
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0)
            ) {
                NavigationBarItem(selected = page == "home", onClick = { onPageChange("home") }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Проекты", fontSize = 10.sp) })
                NavigationBarItem(selected = page == "templates", onClick = { onPageChange("templates") }, icon = { Icon(Icons.Default.Star, null) }, label = { Text("Шаблоны", fontSize = 10.sp) })
                NavigationBarItem(selected = false, onClick = onPickVideo, icon = { Icon(Icons.Default.Add, "Создать") })
                NavigationBarItem(selected = page == "news", onClick = { onPageChange("news") }, icon = { Icon(Icons.Default.Info, null) }, label = { Text("Новости", fontSize = 10.sp) })
                NavigationBarItem(selected = page == "settings", onClick = { onPageChange("settings") }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Опции", fontSize = 10.sp) })
            }
        }
    }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun fluxEffects(filter: String): List<androidx.media3.common.Effect> = when(filter) {
    "Моно" -> listOf(androidx.media3.effect.RgbFilter.createGrayscaleFilter())
    "Негатив" -> listOf(androidx.media3.effect.RgbFilter.createInvertedFilter())
    else -> emptyList()
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VideoPreview(uri: Uri, startMs: Long, endMs: Long, effects: List<androidx.media3.common.Effect>) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = false
        }
    }
    LaunchedEffect(player, startMs, endMs) {
        kotlinx.coroutines.delay(250)
        val clip = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs)
        if (endMs != Long.MAX_VALUE && endMs > startMs) clip.setEndPositionMs(endMs)
        player.setMediaItem(MediaItem.Builder().setUri(uri).setClippingConfiguration(clip.build()).build())
        player.prepare()
    }
    LaunchedEffect(player, effects) { player.setVideoEffects(effects) }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                this.player = player
                useController = true
            }
        },
        update = { it.player = player },
        modifier = Modifier.fillMaxWidth().height(220.dp)
    )
}

@Composable
private fun GlassPanel(classic: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val base = Modifier.fillMaxWidth().then(
        if (classic) Modifier.background(Panel, shape)
        else Modifier.clip(shape).fluxLens().background(
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.035f))), shape
        ).border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.16f))), shape)
    ).padding(18.dp)
    Column(base, verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}


// AGSL lens samples the same procedural ambient field as the screen background,
// with rounded-edge refraction and chromatic dispersion. No text is distorted.
@Composable
private fun Modifier.fluxLens(): Modifier {
    if (android.os.Build.VERSION.SDK_INT < 33) return this
    val view = LocalView.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val shader = remember { android.graphics.RuntimeShader("""
        uniform float2 bounds;
        uniform float2 origin;
        uniform float2 screen;
        half3 field(float2 p) {
            float a = exp(-dot(p-screen*float2(0.12,0.22),p-screen*float2(0.12,0.22))/(screen.x*screen.x*0.35));
            float b = exp(-dot(p-screen*float2(0.95,0.83),p-screen*float2(0.95,0.83))/(screen.x*screen.x*0.28));
            return half3(0.03,0.04,0.07)+half3(0.18,0.15,0.36)*half(a)+half3(0.05,0.19,0.25)*half(b);
        }
        half4 main(float2 p) {
            float r = min(24.0,min(bounds.x,bounds.y)*0.5);
            float2 q = abs(p-bounds*0.5)-bounds*0.5+r;
            float d = length(max(q,0.0))+min(max(q.x,q.y),0.0)-r;
            float edge = exp(min(d,0.0)/18.0);
            float2 n = normalize(p-bounds*0.5+float2(0.001));
            float2 uv = origin+p-n*edge*36.0;
            half3 c = field(uv);
            c.r = field(uv+n*edge*3.0).r;
            c.b = field(uv-n*edge*3.0).b;
            return half4(c+half3(edge*0.10),1.0);
        }
    """.trimIndent()) }
    return this.onGloballyPositioned { origin = it.positionInRoot() }
        .then(Modifier.drawBehind {
            shader.setFloatUniform("bounds", size.width, size.height)
            shader.setFloatUniform("origin", origin.x, origin.y)
            shader.setFloatUniform("screen", view.width.coerceAtLeast(1).toFloat(), view.height.coerceAtLeast(1).toFloat())
            drawRect(brush = ShaderBrush(shader))
        })
}
