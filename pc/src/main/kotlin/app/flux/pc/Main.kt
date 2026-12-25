package app.flux.pc

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.util.prefs.Preferences
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.flux.model.Scene
import app.flux.pc.engine.DesktopEngine
import app.flux.pc.platform.DesktopPlatform
import app.flux.desk.DeskApp
import app.flux.desk.DeskAppState
import app.flux.desk.DeskBack
import app.flux.desk.DeskFiles
import app.flux.desk.DeskExportMini
import app.flux.desk.DeskInstance
import app.flux.desk.DeskOpen
import app.flux.desk.DeskOs
import app.flux.desk.DeskTaskbar
import app.flux.desk.DeskTyping
import app.flux.desk.DeskWindow
import app.flux.export.DeskExports
import app.flux.export.ExportRun
import app.flux.desk.DeskKeys
import app.flux.desk.DeskMenus
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.roundToInt

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    System.getProperty("am.startMarker")?.let { runCatching { File(it).delete() } }
    if (args.firstOrNull() == app.flux.engine.GpuGuard.PROBE) { app.flux.engine.GpuGuard.probeChild(); return }
    if (args.firstOrNull() == app.flux.export.EncoderGuard.PROBE) { app.flux.export.EncoderGuard.probeChild(); return }
    app.flux.desk.DeskMemory.tune()
    System.setProperty("apple.awt.application.appearance", "system")
    app.flux.ui.home.localFeed()?.let { app.flux.ui.home.Updates.source = it }
    app.flux.ui.home.localCommunity()?.let { app.flux.library.CommunityFeed.source = it }
    when (args.firstOrNull()) {
        "--warmup" -> { warmup(); return }
        "--scene-check" -> { sceneCheck(); return }
        "--render-check" -> { renderCheck(); return }
        "--render" -> {
            val source = File(args[1])
            DesktopEngine(DesktopPlatform.assets(), System.getProperty("am.repo")?.let(::File)).use { engine ->
                val scene = Scene.parse(source.readText())
                engine.setScene(scene, source.parentFile)
                val scale = minOf(1.0, 1200.0 / maxOf(scene.width, scene.height))
                ImageIO.write(engine.render(args.getOrNull(3)?.toIntOrNull() ?: 0, (scene.width * scale).roundToInt(), (scene.height * scale).roundToInt()), "png", File(args[2]))
                println("Effects loaded: ${engine.definitions.size - engine.loadErrors.size}; failures: ${engine.loadErrors}")
            }
            return
        }
    }
    java.util.Locale.setDefault(app.flux.desk.Strings.locale)
    val files = DeskOpen.fromArguments(args)
    if (!DeskInstance.claim(files)) return
    runCatching { app.flux.engine.GpuGuard.start() }
    runCatching { app.flux.export.EncoderGuard.start() }
    DeskOpen.offer(files)
    DeskOpen.listenForFiles()
    DeskInstance.serve { DeskOpen.offer(it); DeskOpen.raise() }
    Runtime.getRuntime().addShutdownHook(Thread { DeskOs.stopTools() })
    app.flux.Tier.hashCode()
    app.flux.desk.DeskWrap.install()
    application {
        val prefs = remember { Preferences.userNodeForPackage(DesktopPlatform::class.java) }
        val placed = remember {
            val saved = if (prefs.getInt("windowWidth", 0) > 0) java.awt.Rectangle(prefs.getInt("windowX", 0), prefs.getInt("windowY", 0), prefs.getInt("windowWidth", 0), prefs.getInt("windowHeight", 0)) else null
            val (screens, primary) = DeskWindow.screens()
            DeskWindow.place(saved, screens, primary, 800, 560)
        }
        val state = rememberWindowState(
            placement = if (prefs.getBoolean("windowMaximized", false)) WindowPlacement.Maximized else WindowPlacement.Floating,
            position = WindowPosition(placed.x.dp, placed.y.dp), width = placed.width.dp, height = placed.height.dp,
        )
        val desk = remember { DeskAppState() }
        val scope = rememberCoroutineScope()
        remember { desk.quitNow = { app.flux.ui.home.UpdateInstall.rearm(); exitApplication() } }
        LaunchedEffect(desk.settings.discordStatus) { DiscordPresence.enable(desk.settings.discordStatus) }
        LaunchedEffect(desk.settings.dragPastEdge) { app.flux.desk.DeskWrap.edges.on = desk.settings.dragPastEdge && app.flux.platform.PlatformFeatures.dragPastEdge }
        LaunchedEffect(DeskOpen.raised.intValue) { if (DeskOpen.raised.intValue > 0) desk.hidden = false }
        DisposableEffect(Unit) {
            val platform = runCatching { java.awt.Desktop.getDesktop().takeIf { java.awt.Desktop.isDesktopSupported() && it.isSupported(java.awt.Desktop.Action.APP_QUIT_HANDLER) } }.getOrNull()
            platform?.setQuitHandler { _, response ->
                if (ExportRun.running) { response.cancelQuit(); desk.requestQuit() }
                else scope.launch { if (desk.shutdown()) { app.flux.ui.home.UpdateInstall.rearm(); response.performQuit() } else { response.cancelQuit(); desk.afterClose = desk.quitNow } }
            }
            val reopen = object : java.awt.desktop.AppReopenedListener { override fun appReopened(e: java.awt.desktop.AppReopenedEvent) { desk.hidden = false } }
            val events = runCatching { java.awt.Desktop.getDesktop().takeIf { java.awt.Desktop.isDesktopSupported() && it.isSupported(java.awt.Desktop.Action.APP_EVENT_REOPENED) } }.getOrNull()
            events?.addAppEventListener(reopen)
            onDispose { runCatching { platform?.setQuitHandler(null) }; runCatching { events?.removeAppEventListener(reopen) } }
        }
        LaunchedEffect(DeskExports.running, (DeskExports.fraction * 100).toInt()) { DeskTaskbar.progress(if (DeskExports.running) (DeskExports.fraction * 100).toInt() else null) }
        if (desk.hidden) Window(onCloseRequest = desk::requestQuit, title = "FLUX", state = rememberWindowState(position = WindowPosition(Alignment.Center), width = 460.dp, height = 220.dp), resizable = false) {
            remember(window) { DeskWindow.secondary(window) }
            DeskExportMini(desk)
        }
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.window.LocalWindowExceptionHandlerFactory provides app.flux.pc.engine.NativeLoad.errors) { Window(onCloseRequest = desk::requestQuit, visible = !desk.hidden, title = "FLUX", state = state,
            onPreviewKeyEvent = { it.type == KeyEventType.KeyDown && it.key == Key.Escape && DeskTyping.active == 0 && DeskBack.back() || DeskKeys.handle(desk, it) },
            onKeyEvent = { it.type == KeyEventType.KeyDown && it.key == Key.Escape && DeskTyping.active > 0 && DeskBack.back() || app.flux.desk.DeskGlobalKeys.handle(desk, it) }) {
            DeskFiles.window = window
            LaunchedEffect(window, app.flux.desk.DeskScale.percent) {
                val factor = app.flux.desk.DeskScale.percent / 100f
                window.minimumSize = java.awt.Dimension((820 * factor).roundToInt(), (560 * factor).roundToInt())
            }
            remember(window) { DeskWindow.attach(window) }
            LaunchedEffect(window) { app.flux.desk.copyDrops(window) }
            if (DeskOs.mac) DeskMenus(desk)
            DisposableEffect(window) {
                val listener = object : ComponentAdapter() {
                    private fun save() {
                        if (!window.isShowing || window.extendedState != java.awt.Frame.NORMAL) return
                        prefs.putInt("windowWidth", window.width); prefs.putInt("windowHeight", window.height)
                        prefs.putInt("windowX", window.x); prefs.putInt("windowY", window.y)
                    }
                    override fun componentMoved(e: ComponentEvent) = save()
                    override fun componentResized(e: ComponentEvent) = save()
                }
                val maximized = java.awt.event.WindowStateListener { prefs.putBoolean("windowMaximized", it.newState and java.awt.Frame.MAXIMIZED_BOTH == java.awt.Frame.MAXIMIZED_BOTH) }
                window.addComponentListener(listener)
                window.addWindowStateListener(maximized)
                onDispose { window.removeComponentListener(listener); window.removeWindowStateListener(maximized) }
            }
            app.flux.ui.theme.ThemeFadeHost { app.flux.ui.theme.FollowSystemTheme(desk.settings); app.flux.ui.theme.UiFontHost(desk.settings) { DeskApp(desk) } }
        } }
    }
}
