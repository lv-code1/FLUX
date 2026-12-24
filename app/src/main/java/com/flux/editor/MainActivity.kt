package com.flux.editor

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF090B12)
private val Panel = Color(0xFF171B27)
private val Accent = Color(0xFF8B7CFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("flux", MODE_PRIVATE)
        setContent {
            var classic by remember { mutableStateOf(prefs.getBoolean("classic", false)) }
            var selected by remember { mutableStateOf<Uri?>(null) }
            var page by remember { mutableStateOf("home") }
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                selected = uri
                if (uri != null) contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                page = "editor"
            }
            MaterialTheme(colorScheme = darkColorScheme(
                background = Ink, surface = Panel, primary = Accent,
                onBackground = Color.White, onSurface = Color.White
            )) {
                Surface(Modifier.fillMaxSize(), color = Ink) {
                    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("FLUX", fontSize = 30.sp, color = Color.White)
                            Text(if (classic) "CLASSIC" else "LIQUID GLASS", color = Accent, fontSize = 11.sp)
                        }
                        if (page == "home") {
                            Text("Create without limits.", color = Color.LightGray)
                            GlassPanel(classic) {
                                Text("Новый проект", fontSize = 22.sp)
                                Text("Импортируй видео и начни монтаж", color = Color.LightGray)
                                Button(onClick = { picker.launch(arrayOf("video/*")) }) { Text("Выбрать видео") }
                            }
                            GlassPanel(classic) {
                                Text("Библиотека эффектов", fontSize = 19.sp)
                                Text("Tracking Boxes · GlitchSync", color = Accent)
                                Text("Эффекты запланированы к реализации; пока это не рабочие фильтры.", color = Color.LightGray)
                            }
                            Spacer(Modifier.weight(1f))
                            OutlinedButton(onClick = {
                                classic = !classic
                                prefs.edit().putBoolean("classic", classic).apply()
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (classic) "Включить Liquid Glass" else "Отключить Liquid Glass")
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("МОНТАЖ", fontSize = 20.sp)
                                TextButton(onClick = { page = "home" }) { Text("Назад") }
                            }
                            GlassPanel(classic) {
                                Text(selected?.lastPathSegment ?: "Клип выбран")
                                Text("Предпросмотр и монтажный движок подключаются поэтапно.", color = Color.LightGray)
                            }
                            GlassPanel(classic) {
                                Text("TIMELINE")
                                Text("VIDEO  ━━━━━━━━━━━━━", color = Accent)
                                Text("OVERLAY ━━━━━━━━━━━")
                                Text("TEXT   ━━━━━━━━━━━━━")
                                Text("AUDIO  ━━━━━━━━━━━━━")
                            }
                            GlassPanel(classic) {
                                Text("ЭФФЕКТЫ")
                                Text("Tracking Boxes", color = Accent)
                                Text("До 15 LK-трекеров · рамки 50 px · HELP / ME / PLEASE / ?")
                                Spacer(Modifier.height(8.dp))
                                Text("GlitchSync", color = Accent)
                                Text("Автоанализ музыки · frame shuffle · RGB · pixelate · blocks")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassPanel(classic: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth()
            .background(
                if (classic) Panel else Brush.linearGradient(listOf(Color(0xFF252B40), Color(0xFF111522))),
                shape
            )
            .then(if (!classic) Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), shape) else Modifier)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}
