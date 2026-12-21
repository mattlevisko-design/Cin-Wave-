package com.example.data.video

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import com.example.data.model.VideoSource
import com.example.data.model.VideoSourceType
import java.io.IOException

data class ResolvedVideoSource(
    val originalUrl: String,
    val playableUrl: String,
    val mimeType: String?,
    val formatLabel: String,
    val detectedType: VideoSourceType,
    val warningMessage: String? = null
)

data class SourceValidationResult(
    val valid: Boolean,
    val messageFr: String,
    val resolved: ResolvedVideoSource? = null
)

object VideoSourceResolver {

    private val driveFileRegex = Regex("""drive\.google\.com/file/d/([a-zA-Z0-9_-]+)""")
    private val driveIdParamRegex = Regex("""drive\.google\.com/(?:open|uc)\?[^#]*id=([a-zA-Z0-9_-]+)""")
    private val archiveDetailsRegex = Regex("""archive\.org/details/([a-zA-Z0-9_.\-]+)""")

    fun resolve(source: VideoSource): ResolvedVideoSource =
        resolve(source.url, VideoSourceType.safeValueOf(source.sourceType))

    fun resolve(rawUrl: String, hintedType: VideoSourceType = VideoSourceType.DIRECT_URL): ResolvedVideoSource {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return ResolvedVideoSource(
                originalUrl = "",
                playableUrl = "",
                mimeType = null,
                formatLabel = "Inconnu",
                detectedType = hintedType,
                warningMessage = "L'URL de la source vidéo est vide."
            )
        }

        // Local imported file via Storage Access Framework / Photo Picker
        if (trimmed.startsWith("content://") || trimmed.startsWith("file://")) {
            val mime = guessMimeFromExtension(trimmed)
            return ResolvedVideoSource(
                originalUrl = trimmed,
                playableUrl = trimmed,
                mimeType = mime,
                formatLabel = formatFromMimeOrUrl(trimmed, mime),
                detectedType = VideoSourceType.LOCAL_FILE
            )
        }

        // Google Drive sharing link -> direct stream endpoint
        val driveMatch = driveFileRegex.find(trimmed) ?: driveIdParamRegex.find(trimmed)
        if (driveMatch != null) {
            val fileId = driveMatch.groupValues[1]
            val direct = "https://drive.google.com/uc?export=download&id=$fileId"
            return ResolvedVideoSource(
                originalUrl = trimmed,
                playableUrl = direct,
                mimeType = MimeTypes.VIDEO_MP4,
                formatLabel = "MP4 (Drive)",
                detectedType = VideoSourceType.GOOGLE_DRIVE,
                warningMessage = "Assurez-vous que le fichier Google Drive est partagé en « Tous les utilisateurs disposant du lien »."
            )
        }

        // Dropbox sharing link -> raw streaming link
        if (trimmed.contains("dropbox.com", ignoreCase = true)) {
            val rawLink = when {
                trimmed.contains("raw=1") -> trimmed
                trimmed.contains("dl=0") -> trimmed.replace("dl=0", "raw=1")
                trimmed.contains("dl=1") -> trimmed.replace("dl=1", "raw=1")
                trimmed.contains("?") -> "$trimmed&raw=1"
                else -> "$trimmed?raw=1"
            }
            val mime = guessMimeFromExtension(rawLink) ?: MimeTypes.VIDEO_MP4
            return ResolvedVideoSource(
                originalUrl = trimmed,
                playableUrl = rawLink,
                mimeType = mime,
                formatLabel = formatFromMimeOrUrl(rawLink, mime) + " (Dropbox)",
                detectedType = VideoSourceType.DROPBOX
            )
        }

        // Archive.org item page note
        if (archiveDetailsRegex.containsMatchIn(trimmed) && !trimmed.contains("/download/")) {
            return ResolvedVideoSource(
                originalUrl = trimmed,
                playableUrl = trimmed,
                mimeType = null,
                formatLabel = "Archive.org",
                detectedType = VideoSourceType.ARCHIVE_ORG,
                warningMessage = "Utilisez de préférence le lien direct /download/... (.mp4 ou .mkv) sur Archive.org pour une lecture fiable."
            )
        }

        val mime = guessMimeFromExtension(trimmed)
        val detected = when {
            mime == MimeTypes.APPLICATION_M3U8 -> VideoSourceType.HLS_STREAM
            mime == MimeTypes.APPLICATION_MPD -> VideoSourceType.DASH_STREAM
            trimmed.contains("archive.org/download/", ignoreCase = true) -> VideoSourceType.ARCHIVE_ORG
            else -> hintedType
        }
        return ResolvedVideoSource(
            originalUrl = trimmed,
            playableUrl = trimmed,
            mimeType = mime,
            formatLabel = formatFromMimeOrUrl(trimmed, mime),
            detectedType = detected
        )
    }

    fun validate(rawUrl: String, hintedType: VideoSourceType): SourceValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return SourceValidationResult(false, "Veuillez saisir une URL vidéo ou importer un fichier.")
        }
        val isLocal = trimmed.startsWith("content://")
        val isHttps = trimmed.startsWith("https://")
        val isHttp = trimmed.startsWith("http://")
        if (!isLocal && !isHttps) {
            return if (isHttp) {
                SourceValidationResult(
                    false,
                    "Pour la sécurité Android, seuls les liens HTTPS sécurisés ou les fichiers importés sont autorisés."
                )
            } else {
                SourceValidationResult(
                    false,
                    "Format de lien invalide. Utilisez https://… ou importez un fichier vidéo local."
                )
            }
        }
        val resolved = resolve(trimmed, hintedType)
        val msg = resolved.warningMessage
            ?: "Source ${resolved.formatLabel} détectée et prête pour l'aperçu."
        return SourceValidationResult(true, msg, resolved)
    }

    fun buildMediaItem(source: VideoSource, title: String? = null): MediaItem {
        val resolved = resolve(source)
        val builder = MediaItem.Builder()
            .setUri(Uri.parse(resolved.playableUrl))
        resolved.mimeType?.let { builder.setMimeType(it) }
        if (!title.isNullOrBlank()) {
            builder.setMediaMetadata(
                androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(title)
                    .build()
            )
        }
        return builder.build()
    }

    fun explainPlaybackError(error: PlaybackException): String {
        val cause = error.cause
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Connexion internet interrompue ou délai d'attente dépassé. Vérifiez votre réseau et réessayez."
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
                val msg = error.message.orEmpty()
                when {
                    msg.contains("403") || msg.contains("401") ->
                        "Accès refusé par l'hébergeur (401/403). Le lien est peut-être privé ou expiré."
                    msg.contains("404") ->
                        "Vidéo introuvable (404). Vérifiez l'URL ou choisissez une autre source."
                    else ->
                        "Le serveur vidéo a renvoyé une erreur HTTP. Essayez une source alternative."
                }
            }
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                "Format de fichier ou manifeste non pris en charge par cet appareil. Utilisez MP4, HLS (.m3u8) ou WebM."
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
                "Le codec vidéo n'est pas compatible avec le décodeur matériel. Essayez une qualité inférieure ou une autre source."
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                "Le fichier vidéo local est introuvable ou a été déplacé."
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED ->
                "Lien HTTP non sécurisé bloqué par Android. Utilisez une source HTTPS."
            else -> if (cause is IOException) {
                "Erreur de lecture réseau : impossible de charger ce flux vidéo."
            } else {
                "Impossible de lire cette source vidéo (${error.errorCodeName}). Essayez une autre source."
            }
        }
    }

    fun detectFormatShort(url: String): String {
        val mime = guessMimeFromExtension(url)
        return formatFromMimeOrUrl(url, mime)
    }

    private fun guessMimeFromExtension(url: String): String? {
        val lower = url.substringBefore('?').substringBefore('#').lowercase()
        return when {
            lower.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
            lower.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
            lower.endsWith(".mp4") || lower.endsWith(".m4v") -> MimeTypes.VIDEO_MP4
            lower.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
            lower.endsWith(".mkv") -> MimeTypes.VIDEO_MATROSKA
            lower.endsWith(".mov") -> MimeTypes.VIDEO_MP4
            else -> null
        }
    }

    private fun formatFromMimeOrUrl(url: String, mime: String?): String = when (mime) {
        MimeTypes.APPLICATION_M3U8 -> "HLS"
        MimeTypes.APPLICATION_MPD -> "DASH"
        MimeTypes.VIDEO_WEBM -> "WebM"
        MimeTypes.VIDEO_MATROSKA -> "MKV"
        MimeTypes.VIDEO_MP4 -> "MP4"
        else -> when {
            url.contains(".m3u8", ignoreCase = true) -> "HLS"
            url.contains(".mpd", ignoreCase = true) -> "DASH"
            url.contains(".mkv", ignoreCase = true) -> "MKV"
            url.contains(".webm", ignoreCase = true) -> "WebM"
            url.startsWith("content://") -> "Local"
            else -> "MP4"
        }
    }
}
