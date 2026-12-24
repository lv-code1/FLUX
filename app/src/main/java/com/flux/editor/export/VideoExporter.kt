package com.flux.editor.export

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File

object VideoExporter {
    data class ExportHandle(val transformer: Transformer, val outputFile: File)

    fun export(
        context: Context,
        source: Uri,
        onCompleted: (File) -> Unit,
        onError: (Throwable) -> Unit
    ): ExportHandle {
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            ?: File(context.filesDir, "exports")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("Cannot create export directory")
        }
        val output = File(directory, "FLUX_${System.currentTimeMillis()}.mp4")
        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                onCompleted(output)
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
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(source)).build()
        transformer.start(edited, output.absolutePath)
        return ExportHandle(transformer, output)
    }
}
