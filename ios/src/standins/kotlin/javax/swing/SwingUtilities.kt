package javax.swing

object SwingUtilities {
    fun invokeLater(block: () -> Unit) = app.flux.ios.Main.post(block)
    fun isEventDispatchThread(): Boolean = app.flux.ios.Main.isMain
}
