package com.example.data.video

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.VideoSource
import com.example.data.model.VideoSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToLong

data class ImportedGalleryVideo(
    val uri: String,
    val suggestedTitle: String,
    val durationMinutes: Long,
    val qualityCode: String,
    val formatLabel: String,
    val thumbnailPath: String?,
    val source: VideoSource
)

object GalleryMediaHelper {

    fun tryTakePersistableReadPermission(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
            // Some Photo Picker URIs do not expose persistable flags; read access remains valid for the granted lifecycle.
        }
    }

    suspend fun extractVideoMetadata(
        context: Context,
        uri: Uri,
        defaultLabel: String = "Vidéo de la galerie"
    ): ImportedGalleryVideo = withContext(Dispatchers.IO) {
        tryTakePersistableReadPermission(context, uri)

        val displayName = queryDisplayName(context, uri)
        val suggestedTitle = cleanTitleFromFileName(displayName)
        val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()

        var durationMinutes = 1L
        var qualityCode = "AUTO"
        var thumbnailPath: String? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)

            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            if (durationMs > 0L) {
                durationMinutes = max(1L, (durationMs / 60_000.0).roundToLong())
            }

            val width = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val minSide = minOf(width, height).takeIf { it > 0 } ?: max(width, height)
            qualityCode = when {
                minSide >= 1000 -> "1080p"
                minSide >= 680 -> "720p"
                minSide >= 420 -> "480p"
                else -> "AUTO"
            }

            val frame = retriever.getFrameAtTime(
                1_000_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            ) ?: retriever.getFrameAtTime(0L)
            if (frame != null) {
                thumbnailPath = saveThumbnail(context, uri, frame)
                frame.recycle()
            }
        } catch (_: Exception) {
            // Keep safe defaults if the provider blocks metadata retrieval.
        } finally {
            runCatching { retriever.release() }
        }

        val formatLabel = when {
            mimeType?.contains("webm", ignoreCase = true) == true -> "WebM"
            mimeType?.contains("matroska", ignoreCase = true) == true -> "MKV"
            mimeType?.contains("mp4", ignoreCase = true) == true -> "MP4"
            mimeType?.contains("quicktime", ignoreCase = true) == true -> "MOV"
            else -> VideoSourceResolver.detectFormatShort(displayName.orEmpty().ifBlank { uri.toString() })
        }

        val uriStr = uri.toString()
        val label = if (suggestedTitle.isNotBlank()) {
            "$defaultLabel · $suggestedTitle"
        } else {
            defaultLabel
        }

        val source = VideoSource(
            label = label,
            url = uriStr,
            sourceType = VideoSourceType.LOCAL_FILE.name,
            quality = qualityCode,
            format = formatLabel,
            primary = true
        )

        ImportedGalleryVideo(
            uri = uriStr,
            suggestedTitle = suggestedTitle,
            durationMinutes = durationMinutes,
            qualityCode = qualityCode,
            formatLabel = formatLabel,
            thumbnailPath = thumbnailPath,
            source = source
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    }.getOrNull()

    private fun cleanTitleFromFileName(name: String?): String {
        if (name.isNullOrBlank()) return ""
        val withoutExt = name.substringBeforeLast('.')
        return withoutExt
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun saveThumbnail(context: Context, uri: Uri, bitmap: Bitmap): String? = runCatching {
        val dir = File(context.filesDir, "gallery_posters")
        if (!dir.exists()) dir.mkdirs()
        val fileName = "thumb_${uri.toString().hashCode().toUInt()}.jpg"
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream)
        }
        "file://${outFile.absolutePath}"
    }.getOrNull()
}
