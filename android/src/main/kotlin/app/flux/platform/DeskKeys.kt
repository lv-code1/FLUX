package app.flux.platform

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import app.flux.desk.DeskMenuHost
import app.flux.desk.DeskShortcuts
import app.flux.desk.DeskTyping
import app.flux.desk.Shortcut
import app.flux.desk.ShortcutPlatform
import app.flux.editor.EditorState
import app.flux.ui.adaptive.deskLayout

object DeskKeys {
    internal fun modal(state: EditorState): Boolean =
        DeskShortcuts.blocked(state) || state.captionsOpen || state.recordOpen || state.enhanceCompare != null || !deskLayout && state.addOpen

    fun handle(state: EditorState, event: KeyEvent, close: () -> Unit): Boolean {
        if (!deskLayout && !Peripherals.keyboard) return false
        if (event.type == KeyEventType.KeyDown && DeskShortcuts.viewer?.invoke(event) == true) return true
        if (DeskTyping.active == 0 && app.flux.ui.editor.DrawingKeys.handle(state, event)) return true
        if (event.type == KeyEventType.KeyUp) return DeskTyping.active == 0 && event.key == Key.Spacebar && !ShortcutPlatform.isCommand(event) && !event.isAltPressed && !modal(state)
        if (event.type != KeyEventType.KeyDown) return false
        if (DeskTyping.active > 0 || modal(state)) return false
        val action = DeskShortcuts.find(DeskShortcuts.chord(event)) { !it.global } ?: return false
        if (state.drawing is app.flux.editor.PointMode && action !in DeskShortcuts.pointModeKeys) return false
        if (event.nativeKeyEvent.repeatCount > 0 && !action.repeats) return true
        return DeskShortcuts.run(state, action, close)
    }

    fun global(event: KeyEvent, host: DeskMenuHost): Boolean {
        if (!deskLayout || event.type != KeyEventType.KeyDown || DeskTyping.active > 0) return false
        when (DeskShortcuts.find(DeskShortcuts.chord(event)) { it.global }) {
            Shortcut.Settings -> host.openSettings()
            Shortcut.NewProject -> if (host.canStartProject) host.newProject() else return false
            else -> return false
        }
        return true
    }
}
