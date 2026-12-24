package com.flux.editor.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
object VideoExporter {
    data class ExportHandle(val transformer: Transformer, val outputFile: File)

    fun export(
        context: Context,
        source: Uri,
        onCompleted: (Uri) -> Unit,
        onError: (Throwable) -> Unit,
        startMs: Long = 0,
        endMs: Long = Long.MAX_VALUE,
        videoEffects: List<androidx.media3.common.Effect> = emptyList()
    ): ExportHandle {
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            ?: File(context.filesDir, "exports")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("Cannot create export directory")
        }
        val output = File(directory, "FLUX_${System.currentTimeMillis()}.mp4")
        val appContext = context.applicationContext
        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                runCatching { publishToGallery(appContext, output) }
                    .onSuccess { onCompleted(it) }
                    .onFailure(onError)
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                onError(exportException)
            }
        }
        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .addListener(listener)
            .build()
        val clipping = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs)
        if (endMs != Long.MAX_VALUE) clipping.setEndPositionMs(endMs)
        val item = MediaItem.Builder().setUri(source).setClippingConfiguration(clipping.build()).build()
        val edited = EditedMediaItem.Builder(item).setEffects(androidx.media3.transformer.Effects(emptyList(), videoEffects)).build()
        transformer.start(edited, output.absolutePath)
        return ExportHandle(transformer, output)
    }

    private fun publishToGallery(context: Context, file: File): Uri {
        if (Build.VERSION.SDK_INT < 29) return Uri.fromFile(file)
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/FLUX")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Gallery did not accept the exported video")
        try {
            resolver.openOutputStream(uri, "w")!!.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            }
            val ready = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            resolver.update(uri, ready, null, null)
            file.delete()
            return uri
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    }
}
