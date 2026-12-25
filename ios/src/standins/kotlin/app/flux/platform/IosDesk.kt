package app.flux.platform

import androidx.compose.ui.Modifier
import app.flux.audio.AudioTake

internal fun desktopFrameReader(context: Context, uri: String): app.flux.media.DesktopFrameInput = app.flux.media.DeskFrameReader(context, uri)

internal fun startAudioTake(context: Context): AudioTake {
    val native = app.flux.ios.IosHost.native ?: throw java.io.IOException("no microphone")
    val file = java.io.File(context.cacheDir, "voice-${System.currentTimeMillis()}.m4a")
    if (!native.recordStart(file.path)) throw java.io.IOException("the microphone did not start")
    return object : AudioTake {
        override val file = file
        override val mime = "audio/mp4"
        override val peak: Float get() = native.recordPeak()
        override fun pause() {}
        override fun resume() {}
        override fun stop() = native.recordStop()
        override fun close() { try { stop() } finally { file.delete() } }
    }
}
