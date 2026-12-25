package app.flux.pc.platform

import java.io.File

object DesktopPlatform {
    val windows = false
    val mac = false
    val dataDir: File get() = app.flux.ios.IosOs.dataDir
    fun assets(): File = android.content.AssetManager.root()
}
