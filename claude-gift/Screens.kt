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


@Composable
private fun Page(content: @Composable ColumnScope.(Backdrop) -> Unit) {
    val back = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        Aurora(Modifier.fillMaxSize().layerBackdrop(back))
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),
            Arrangement.spacedBy(16.dp)) { content(back) }
    }
}
@Composable private fun Title(t: String) = Text(t, color = Color.White, style = MaterialTheme.typography.titleLarge)

@Composable
fun HomeScreen(projects: List<String>, open: (String) -> Unit, create: () -> Unit) = Page { back ->
    Text("FLUX", Modifier.fillMaxWidth(), Color.White, textAlign = TextAlign.Center,
        style = MaterialTheme.typography.headlineMedium)
    Title("Новые шаблоны")
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp)) {
        listOf("Для вас", "Аниме", "Чиби", "Авто").forEach {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(76.dp).border(3.dp, Mint, CircleShape).glass(back, 38.dp))
                Text(it, color = Color.White)
            }
        }
    }
    Title("Последние проекты")
    Tap(create, Modifier.fillMaxWidth().height(80.dp).glass(back)) { Text("⊕  Создать новый проект", color = Mint) }
    LazyColumn(Modifier.weight(1f)) {
        items(projects) { Text(it, Modifier.fillMaxWidth().clickable { open(it) }.padding(14.dp), Color.White) }
    }
    Row(Modifier.fillMaxWidth().glass(back, 32.dp).padding(8.dp), Arrangement.SpaceEvenly) {
        Ico(Icons.Outlined.Home, Mint) {}; Ico(Icons.Outlined.School) {}
        Ico(Icons.Outlined.AddCircle, Mint, create)
        Ico(Icons.Outlined.VideoLibrary) {}; Ico(Icons.Outlined.Dashboard) {}
    }
}

@Composable
private fun Choice(items: List<String>, sel: Int, set: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        items.forEachIndexed { i, t ->
            Tap({ set(i) }, Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp))
                .background(if (i == sel) Mint else Color.White.copy(.08f))) {
                Text(t, color = if (i == sel) Bg else Color.White)
            }
        }
    }

@Composable
fun NewProjectScreen(create: (name: String, ratio: Int, res: Int, fps: Int) -> Unit, close: () -> Unit) = Page { _ ->
    var name by remember { mutableStateOf("Новый проект") }
    var ratio by remember { mutableIntStateOf(0) }
    var res by remember { mutableIntStateOf(1) }
    var fps by remember { mutableIntStateOf(1) }
    Ico(Icons.Outlined.Close, onClick = close)
    TextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true)
    Choice(listOf("16:9", "9:16", "4:5", "1:1", "4:3"), ratio) { ratio = it }
    Title("Разрешение"); Choice(listOf("720p", "1080p", "4K"), res) { res = it }
    Title("Частота кадров"); Choice(listOf("24", "30", "60"), fps) { fps = it }
    Spacer(Modifier.weight(1f))
    Choice(listOf("Создать проект"), 0) { create(name, ratio, res, fps) }
}

@Composable
fun ExportScreen(export: (Int) -> Unit, close: () -> Unit) = Page { back ->
    var sel by remember { mutableIntStateOf(0) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Ico(Icons.Outlined.Close, onClick = close); Title("Экспортировать и поделиться")
    }
    listOf("Видео · MP4", "Текущий кадр как PNG", "Последовательность изображений").forEachIndexed { i, t ->
        Tap({ sel = i }, Modifier.fillMaxWidth().height(72.dp).glass(back)) {
            Text((if (i == sel) "◉  " else "○  ") + t, color = if (i == sel) Mint else Color.White)
        }
    }
    Spacer(Modifier.weight(1f))
    Choice(listOf("Экспорт"), 0) { export(sel) }
}
