@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.flux.ai

import app.flux.ios.*
import app.flux.ios.engine.*

internal object BackgroundRemovalJni {
    fun nativeLoad(path: String): Long = jni { Java_app_flux_ai_BackgroundRemoval_nativeLoad(jniEnv, null, s(path)) }
    fun nativeMatte(handle: Long, rgb: ByteArray, width: Int, height: Int): ByteArray = jni { jniBytes(Java_app_flux_ai_BackgroundRemoval_nativeMatte(jniEnv, null, handle, b(rgb), width, height)) ?: ByteArray(0) }
    fun nativeRelease(handle: Long): Unit = jni { Java_app_flux_ai_BackgroundRemoval_nativeRelease(jniEnv, null, handle) }
}
