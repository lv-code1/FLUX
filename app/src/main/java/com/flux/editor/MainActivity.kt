package com.flux.editor

import android.content.Intent
import android.net.Uri
import android.os.Bundle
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
            var selected by remember { mutableStateOf<Uri?>(null) }
            var selectedAudio by remember { mutableStateOf<Uri?>(null) }
            var page by remember { mutableStateOf("home") }
            val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                selectedAudio = uri
                if (uri != null) runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                selected = uri
                if (uri != null) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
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
    var exportStatus by remember { mutableStateOf("") }
    var exporting by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("FLUX", fontSize = 30.sp, color = Color.White, fontWeight = FontWeight.Bold)
            Text(if (classic) "CLASSIC" else "LIQUID GLASS", color = Accent, fontSize = 11.sp)
        }
        if (page == "home") {
            Text("Create without limits.", color = Color.LightGray)
            GlassPanel(classic) {
                Text("Новый проект", fontSize = 22.sp)
                Text("Импортируй видео и начни монтаж", color = Color.LightGray)
                Button(onClick = onPickVideo) { Text("Выбрать видео") }
            }
            GlassPanel(classic) {
                Text("Библиотека эффектов", fontSize = 19.sp)
                Text("Tracking Boxes · GlitchSync", color = Accent)
                Text("Эффекты пока находятся в разработке и не применяются к видео.", color = Color.LightGray)
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onToggleTheme, modifier = Modifier.fillMaxWidth()) {
                Text(if (classic) "Включить Liquid Glass" else "Отключить Liquid Glass")
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("МОНТАЖ", fontSize = 20.sp)
                TextButton(onClick = { onPageChange("home") }) { Text("Назад") }
            }
            GlassPanel(classic) {
                Text(selected?.lastPathSegment ?: "Клип выбран")
                if (selected != null) VideoPreview(selected)
                else Text("Выбери видео для предпросмотра", color = Color.LightGray)
                if (selected != null) {
                    Button(
                        onClick = {
                            exporting = true
                            exportStatus = "Экспортируем MP4…"
                            runCatching {
                                VideoExporter.export(
                                    exportContext,
                                    selected,
                                    onCompleted = { file ->
                                        exporting = false
                                        exportStatus = "Сохранено в галерею: ${file.lastPathSegment ?: "FLUX.mp4"}"
                                    },
                                    onError = { error ->
                                        exporting = false
                                        exportStatus = "Ошибка экспорта: ${error.message ?: "неизвестная ошибка"}"
                                    }
                                )
                            }.onFailure {
                                exporting = false
                                exportStatus = "Ошибка экспорта: ${it.message ?: "не удалось начать"}"
                            }
                        },
                        enabled = !exporting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (exporting) "Экспорт…" else "Экспорт MP4")
                    }
                    if (exportStatus.isNotBlank()) Text(exportStatus, color = Accent, fontSize = 12.sp)
                }
            }
            GlassPanel(classic) {
                Text("TIMELINE")
                Text("VIDEO  ━━━━━━━━━━━━━", color = Accent)
                Text("OVERLAY ━━━━━━━━━━━")
                Text("TEXT   ━━━━━━━━━━━━━")
                Text("AUDIO  ━━━━━━━━━━━━━")
                Text(selectedAudio?.lastPathSegment ?: "Аудио не добавлено", color = Color.LightGray)
                OutlinedButton(onClick = onPickAudio, modifier = Modifier.fillMaxWidth()) {
                    Text("Добавить музыку")
                }
            }
            GlassPanel(classic) {
                Text("ЭФФЕКТЫ")
                Text("Tracking Boxes", color = Accent)
                Text("Lucas–Kanade · до 15 трекеров · 50 px · HELP / ME / PLEASE / ?")
                Spacer(Modifier.height(8.dp))
                Text("GlitchSync", color = Accent)
                Text("Автоанализ музыки · frame shuffle · RGB · pixelate · blocks")
            }
        }
    }
}

@Composable
private fun VideoPreview(uri: Uri) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = false
        }
    }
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
        else Modifier.background(
            Brush.linearGradient(listOf(Color(0xFF252B40), Color(0xFF111522))), shape
        ).border(1.dp, Color.White.copy(alpha = 0.16f), shape)
    ).padding(18.dp)
    Column(base, verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}
