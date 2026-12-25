package flux.feature

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.*
import flux.effects.GlitchParams

enum class LayerType(val color: Color) {
    VIDEO(Color(0xFF5B8CFF)), AUDIO(Color(0xFF2EE6A6)), SHAPE(Color(0xFFB57BFF)),
    TEXT(Color(0xFFFFA43D)), ADJUST(Color(0xFFFF5C8A))
}
data class Layer(val id: Int, val name: String, val type: LayerType, val startMs: Long,
    val endMs: Long, val wave: List<Float> = emptyList(), val keys: List<Long> = emptyList(),
    val visible: Boolean = true)
data class EditorState(val title: String = "Новый проект", val timeMs: Long = 0,
    val playing: Boolean = false, val layers: List<Layer> = emptyList(),
    val selected: Int? = null, val glitch: GlitchParams = GlitchParams())
sealed interface Intent {
    data object Back : Intent; data object Undo : Intent; data object Redo : Intent
    data object Export : Intent; data object PlayPause : Intent; data object Add : Intent
    data class Seek(val ms: Long) : Intent
    data class Select(val id: Int?) : Intent
    data class ToggleVisible(val id: Int) : Intent
    data class Glitch(val p: GlitchParams) : Intent
}

fun timecode(ms: Long, fps: Int = 60) = "%02d:%02d:%02d:%02d".format(
    ms / 3_600_000, ms / 60_000 % 60, ms / 1000 % 60, ms % 1000 * fps / 1000)

val Mint = Color(0xFF00FFA8)
val Bg = Color(0xFF0B0C10)

/** Жидкое стекло: преломление краёв (Android 13+), размытие (12+), подложка на всех версиях. */
@Composable
fun Modifier.glass(back: Backdrop, radius: Dp = 24.dp, tint: Color = Color.White.copy(.08f)) =
    drawBackdrop(back, shape = { RoundedCornerShape(radius) }, effects = {
        vibrancy(); blur(8.dp.toPx()); lens(14.dp.toPx(), 28.dp.toPx())
    }, onDrawSurface = { drawRect(tint) })

/** Кнопка с пружинным «желейным» нажатием. */
@Composable
fun Tap(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    val k by animateFloatAsState(if (down) .86f else 1f, spring(.4f, 500f), label = "tap")
    val h = LocalHapticFeedback.current
    Box(modifier.graphicsLayer(scaleX = k, scaleY = k).clickable(src, null) {
        h.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick()
    }, Alignment.Center, content = content)
}
@Composable
fun Ico(i: ImageVector, tint: Color = Color.White, onClick: () -> Unit) =
    Tap(onClick, Modifier.size(48.dp)) { Icon(i, null, tint = tint) }

@Composable
fun Tile(i: ImageVector, label: String, modifier: Modifier, tint: Color = Color.White, onClick: () -> Unit = {}) =
    Tap(onClick, modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(.06f))) {
        Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(i, null, tint = tint)
            if (label.isNotEmpty()) Text(label, color = tint, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall)
        }
    }

@Composable
fun Aurora(modifier: Modifier) = Canvas(modifier.background(Bg)) {
    listOf(Triple(Color(0xFF3D5AFE), .1f, .65f), Triple(Mint, .95f, .9f), Triple(Color(0xFFB04CFF), .8f, .1f))
        .forEach { (c, x, y) ->
            val o = Offset(size.width * x, size.height * y)
            drawCircle(Brush.radialGradient(listOf(c.copy(.3f), Color.Transparent), o, size.width * .7f),
                size.width * .7f, o)
        }
}

@Composable
fun EditorScreen(s: EditorState, send: (Intent) -> Unit, preview: @Composable (Modifier) -> Unit) {
    val back = rememberLayerBackdrop()
    var adding by remember { mutableStateOf(false) }
    var effects by remember(s.selected) { mutableStateOf(false) }
    val layer = s.layers.find { it.id == s.selected }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize()) {
        Aurora(Modifier.fillMaxSize().layerBackdrop(back))
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.padding(8.dp).glass(back).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Ico(Icons.Outlined.Logout) { if (layer != null) send(Intent.Select(null)) else send(Intent.Back) }
                Column(Modifier.weight(1f)) {
                    Text(layer?.name ?: s.title, color = Color.White, maxLines = 1)
                    Text("FLUX · 1080p · 60fps", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                }
                Ico(Icons.Outlined.Settings) {}
                Ico(Icons.Outlined.IosShare, Mint) { send(Intent.Export) }
            }
            Box(Modifier.weight(1f).fillMaxWidth().clip(RectangleShape).pointerInput(Unit) {
                detectTransformGestures { _, p, z, _ -> zoom = (zoom * z).coerceIn(.5f, 6f); pan += p }
            }, Alignment.Center) {
                preview(Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    .graphicsLayer(scaleX = zoom, scaleY = zoom, translationX = pan.x, translationY = pan.y))
            }
            Row(Modifier.padding(horizontal = 8.dp).glass(back).fillMaxWidth(), Arrangement.SpaceEvenly) {
                Ico(Icons.Outlined.Undo) { send(Intent.Undo) }
                Ico(Icons.Outlined.Redo) { send(Intent.Redo) }
                Ico(Icons.Outlined.SkipPrevious) { send(Intent.Seek(0)) }
                Ico(if (s.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow) { send(Intent.PlayPause) }
                Ico(Icons.Outlined.SkipNext) { send(Intent.Seek(s.layers.maxOfOrNull { it.endMs } ?: 0)) }
                Ico(Icons.Outlined.BookmarkAdd) {}
                Ico(Icons.Outlined.Fullscreen) {}
            }
            Timeline(s, send, Modifier.weight(if (layer != null || adding) .5f else 1.1f))
            AnimatedContent(when { effects -> 3; layer != null -> 2; adding -> 1; else -> 0 }, transitionSpec = {
                (slideInVertically(spring(.75f, 380f)) { it } + fadeIn()) togetherWith fadeOut()
            }, label = "panel") { p ->
                val m = Modifier.fillMaxWidth().height(290.dp).glass(back, 28.dp)
                when (p) {
                    1 -> AddPanel(m, { adding = false }) { send(Intent.Add); adding = false }
                    2 -> LayerPanel(m) { effects = true }
                    3 -> Column(m) {
                        Ico(Icons.Outlined.ArrowBack) { effects = false }
                        EffectPanel(s.glitch) { send(Intent.Glitch(it)) }
                    }
                    else -> Spacer(Modifier.fillMaxWidth())
                }
            }
        }
        if (!adding && layer == null) Tap({ adding = true }, Modifier.align(Alignment.BottomEnd)
            .navigationBarsPadding().padding(16.dp).size(64.dp).glass(back, 32.dp, Mint.copy(.22f))) {
            Icon(Icons.Outlined.Add, "Добавить", tint = Mint, modifier = Modifier.size(34.dp))
        }
    }
}

@Composable
fun AddPanel(modifier: Modifier, close: () -> Unit, add: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    Row(modifier.padding(8.dp)) {
        Column(Modifier.weight(1f)) {
            Row {
                listOf("Фигура" to Icons.Outlined.Category, "Медиа" to Icons.Outlined.PhotoLibrary,
                    "Звук" to Icons.Outlined.MusicNote, "Объект" to Icons.Outlined.ViewInAr,
                    "Шаблон" to Icons.Outlined.Dashboard).forEachIndexed { i, (n, ic) ->
                    Tile(ic, n, Modifier.weight(1f).padding(2.dp), if (i == tab) Mint else Color.White) { tab = i }
                }
            }
            if (tab == 0) listOf("●■✚◯▲", "◔⬢✿➚⏢", "■★╱▰◣").forEach { row ->
                Row(Modifier.weight(1f)) {
                    row.forEach { c ->
                        Tap(add, Modifier.weight(1f).fillMaxHeight()) {
                            Text(c.toString(), color = Color.LightGray, fontSize = 40.sp)
                        }
                    }
                }
            } else Tap(add, Modifier.fillMaxSize()) { Text("Выбрать файл", color = Color.White) }
        }
        Column(Modifier.width(76.dp).fillMaxHeight(), Arrangement.SpaceEvenly) {
            val m = Modifier.fillMaxWidth()
            Tile(Icons.Outlined.Draw, "Свободный рисунок", m, onClick = add)
            Tile(Icons.Outlined.Timeline, "Векторный рисунок", m, onClick = add)
            Tile(Icons.Outlined.TextFields, "Текст", m, onClick = add)
            Tile(Icons.Outlined.Close, "", m, onClick = close)
        }
    }
}

@Composable
fun LayerPanel(modifier: Modifier, openEffects: () -> Unit) {
    Column(modifier.padding(12.dp), Arrangement.spacedBy(8.dp)) {
        @Composable
        fun RowScope.T(i: ImageVector, n: String, click: () -> Unit = {}) =
            Tile(i, n, Modifier.weight(1f).fillMaxHeight(), onClick = click)
        Row(Modifier.weight(.7f), Arrangement.spacedBy(8.dp)) {
            T(Icons.Outlined.Speed, ""); T(Icons.Outlined.FirstPage, ""); T(Icons.Outlined.ContentCut, "")
            T(Icons.Outlined.LastPage, ""); T(Icons.Outlined.VolumeOff, "")
        }
        Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            T(Icons.Outlined.FormatColorFill, "Цвет и заливка")
            T(Icons.Outlined.FilterNone, "Границы и тень")
            T(Icons.Outlined.Layers, "Наложение и прозрачность")
        }
        Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            T(Icons.Outlined.OpenWith, "Перемещение"); T(Icons.Outlined.TextFields, "Текст")
            T(Icons.Outlined.StarOutline, "Пресеты"); T(Icons.Outlined.AutoAwesome, "Эффекты", openEffects)
        }
    }
}

@Composable
fun Timeline(s: EditorState, send: (Intent) -> Unit, modifier: Modifier) {
    var pxMs by remember { mutableFloatStateOf(.15f) }
    val time by rememberUpdatedState(s.timeMs)
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth().pointerInput(Unit) {
        var t = 0f
        detectTransformGestures { _, pan, zoom, _ ->
            if (kotlin.math.abs(t - time) > 100) t = time.toFloat()
            pxMs = (pxMs * zoom).coerceIn(.02f, 1f)
            t = (t - pan.x / pxMs).coerceAtLeast(0f)
            send(Intent.Seek(t.toLong()))
        }
    }) {
        val half = maxWidth / 2
        fun x(ms: Long) = half + with(density) { ((ms - s.timeMs) * pxMs).toDp() }
        Canvas(Modifier.fillMaxWidth().height(20.dp)) {
            for (i in 0..600) {
                val px = size.width / 2 + (i * 100 - s.timeMs) * pxMs
                if (px in 0f..size.width) drawLine(Color.Gray, Offset(px, 0f),
                    Offset(px, size.height * if (i % 10 == 0) 1f else .4f))
            }
        }
        LazyColumn(Modifier.padding(top = 48.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(s.layers, key = { it.id }) { l ->
                Box(Modifier.fillMaxWidth().height(40.dp)) {
                    val w = with(density) { ((l.endMs - l.startMs) * pxMs).toDp() }
                    Box(Modifier.offset(x = x(l.startMs))
                        .wrapContentWidth(Alignment.Start, unbounded = true).width(w).fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp)).background(l.type.color)
                        .clickable { send(Intent.Select(l.id)) }) {
                        Canvas(Modifier.fillMaxSize()) {
                            l.wave.forEachIndexed { i, a ->
                                val wx = size.width * i / l.wave.size
                                drawLine(Color.White, Offset(wx, center.y * (1 - a)), Offset(wx, center.y * (1 + a)))
                            }
                        }
                        Text(l.name, Modifier.align(Alignment.CenterStart).padding(start = 12.dp), Bg, maxLines = 1)
                    }
                    l.keys.forEach {
                        Text("◆", Modifier.offset(x(it) - 6.dp, 20.dp), Color.White, fontSize = 12.sp)
                    }
                    Ico(if (l.visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff) {
                        send(Intent.ToggleVisible(l.id))
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.Center).width(2.dp).fillMaxHeight().background(Color.White))
        Text(timecode(s.timeMs), Modifier.align(Alignment.TopCenter).padding(top = 22.dp)
            .background(Color(0xFF2A2F45), RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 2.dp),
            Color.White)
    }
}

@Composable
fun EffectPanel(p: GlitchParams, onChange: (GlitchParams) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("glitchsync", color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Бас", "Средние", "Все").forEachIndexed { i, n ->
                FilterChip(p.band == i, { onChange(p.copy(band = i)) }, { Text(n) })
            }
        }
        @Composable fun S(name: String, v: Float, set: (Float) -> GlitchParams) {
            Text(name, color = Color.LightGray)
            Slider(v, { onChange(set(it)) })
        }
        S("Порог", p.threshold) { p.copy(threshold = it) }
        S("Интенсивность", p.intensity) { p.copy(intensity = it) }
        S("Нарезка", p.slice) { p.copy(slice = it) }
        S("RGB-сдвиг", p.rgb) { p.copy(rgb = it) }
        S("Мозаика", p.pixel) { p.copy(pixel = it) }
        S("Блоки", p.block) { p.copy(block = it) }
    }
}
