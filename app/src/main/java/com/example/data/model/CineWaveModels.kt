package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object CineWaveGenres {
    const val ACTION = "Action"
    const val ROMANCE = "Romance"
    const val COMEDY = "Comédie"
    const val HORROR = "Horreur"
    const val ANIMATION = "Animation"
    const val SCI_FI = "Science-fiction"
    const val DRAMA = "Drame"

    val ALL: List<String> = listOf(
        ACTION, ROMANCE, COMEDY, HORROR, ANIMATION, SCI_FI, DRAMA
    )
}

enum class MediaType(val labelFr: String) {
    MOVIE("Film"),
    SERIES("Série");

    companion object {
        fun safeValueOf(raw: String?): MediaType =
            entries.firstOrNull { it.name == raw } ?: MOVIE
    }
}

enum class VideoSourceType(val labelFr: String, val hintFr: String) {
    DIRECT_URL("Lien direct (MP4/MKV/WebM)", "https://exemple.com/film.mp4"),
    HLS_STREAM("Flux adaptatif HLS (.m3u8)", "https://exemple.com/master.m3u8"),
    DASH_STREAM("Flux adaptatif DASH (.mpd)", "https://exemple.com/manifest.mpd"),
    GOOGLE_DRIVE("Google Drive (partage)", "https://drive.google.com/file/d/ID/view"),
    DROPBOX("Dropbox (partage)", "https://www.dropbox.com/s/.../video.mp4?dl=0"),
    ARCHIVE_ORG("Archive.org", "https://archive.org/download/id/video.mp4"),
    LOCAL_FILE("Fichier importé", "content://...");

    companion object {
        fun safeValueOf(raw: String?): VideoSourceType =
            entries.firstOrNull { it.name == raw } ?: DIRECT_URL
    }
}

enum class VideoQuality(val labelFr: String, val maxHeight: Int?) {
    AUTO("Auto", null),
    Q_1080P("1080p Full HD", 1080),
    Q_720P("720p HD", 720),
    Q_480P("480p SD", 480),
    Q_360P("360p Éco", 360);

    companion object {
        fun fromCode(code: String?): VideoQuality = when (code?.uppercase()) {
            "1080P" -> Q_1080P
            "720P" -> Q_720P
            "480P" -> Q_480P
            "360P" -> Q_360P
            else -> AUTO
        }
    }

    val code: String
        get() = when (this) {
            AUTO -> "AUTO"
            Q_1080P -> "1080p"
            Q_720P -> "720p"
            Q_480P -> "480p"
            Q_360P -> "360p"
        }
}

@Keep
@IgnoreExtraProperties
data class VideoSource(
    val label: String = "Source principale",
    val url: String = "",
    val sourceType: String = VideoSourceType.DIRECT_URL.name,
    val quality: String = "AUTO",
    val format: String = "MP4",
    val primary: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "label" to label.trim().take(80),
        "url" to url.trim().take(1500),
        "sourceType" to sourceType,
        "quality" to quality,
        "format" to format,
        "primary" to primary
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): VideoSource = VideoSource(
            label = (map["label"] as? String).orEmpty().ifBlank { "Source vidéo" },
            url = (map["url"] as? String).orEmpty(),
            sourceType = (map["sourceType"] as? String) ?: VideoSourceType.DIRECT_URL.name,
            quality = (map["quality"] as? String) ?: "AUTO",
            format = (map["format"] as? String) ?: "MP4",
            primary = (map["primary"] as? Boolean) ?: false
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CatalogItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val mediaType: String = MediaType.MOVIE.name,
    val synopsis: String = "",
    val genres: List<String> = emptyList(),
    val releaseYear: Long = 2024L,
    val durationMinutes: Long = 90L,
    val rating: Double = 7.5,
    val ageRating: String = "12+",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val cast: List<String> = emptyList(),
    val director: String = "",
    val language: String = "VF / VOSTFR",
    val videoSources: List<VideoSource> = emptyList(),
    val featured: Boolean = false,
    val trending: Boolean = false,
    val recent: Boolean = false,
    val published: Boolean = true,
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: MediaType
        get() = MediaType.safeValueOf(mediaType)

    val formattedDuration: String
        get() {
            val mins = durationMinutes.coerceAtLeast(1L)
            return if (parsedType == MediaType.SERIES) {
                "${mins} min/ép."
            } else {
                val h = mins / 60
                val m = mins % 60
                if (h > 0) "${h}h ${m.toString().padStart(2, '0')}m" else "${m} min"
            }
        }

    val primarySource: VideoSource?
        get() = videoSources.firstOrNull { it.primary } ?: videoSources.firstOrNull()
}

@Keep
@IgnoreExtraProperties
data class Episode(
    @DocumentId val id: String = "",
    val seriesId: String = "",
    val seasonNumber: Long = 1L,
    val episodeNumber: Long = 1L,
    val title: String = "",
    val description: String = "",
    val durationMinutes: Long = 42L,
    val thumbnailUrl: String = "",
    val videoSources: List<VideoSource> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val codeLabel: String
        get() = "S${seasonNumber.toString().padStart(2, '0')} · E${episodeNumber.toString().padStart(2, '0')}"

    val primarySource: VideoSource?
        get() = videoSources.firstOrNull { it.primary } ?: videoSources.firstOrNull()
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val bio: String = "",
    val favoriteGenres: List<String> = emptyList(),
    val preferredQuality: String = "AUTO",
    val autoPlayNext: Boolean = true,
    val autoResume: Boolean = true,
    val role: String = "USER",
    val totalWatchMinutes: Long = 0L,
    val accountActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasAdminRole: Boolean
        get() = role == "ADMIN" || email.equals("jackakoue95@gmail.com", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class FavoriteItem(
    @DocumentId val id: String = "",
    val mediaId: String = "",
    val title: String = "",
    val mediaType: String = MediaType.MOVIE.name,
    val posterUrl: String = "",
    val genres: List<String> = emptyList(),
    val releaseYear: Long = 2024L,
    val rating: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HistoryEntry(
    @DocumentId val id: String = "",
    val mediaId: String = "",
    val episodeId: String? = null,
    val seasonNumber: Long? = null,
    val episodeNumber: Long? = null,
    val title: String = "",
    val subtitle: String? = null,
    val mediaType: String = MediaType.MOVIE.name,
    val posterUrl: String = "",
    val genres: List<String> = emptyList(),
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val completed: Boolean = false,
    val lastSourceUrl: String = "",
    val lastQuality: String = "AUTO",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val remainingMinutes: Int
        get() = if (durationMs > positionMs) (((durationMs - positionMs) / 60_000L).toInt()).coerceAtLeast(1) else 0
}

@Keep
@IgnoreExtraProperties
data class WatchStat(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mediaId: String = "",
    val mediaTitle: String = "",
    val genre: String = "",
    val mediaType: String = MediaType.MOVIE.name,
    val minutesWatched: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MediaCollection(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val mediaIds: List<String> = emptyList(),
    val published: Boolean = true,
    val sortOrder: Long = 0L,
    val ownerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PlaybackRequest(
    val mediaId: String,
    val title: String,
    val subtitle: String? = null,
    val mediaType: MediaType,
    val posterUrl: String,
    val genres: List<String>,
    val sources: List<VideoSource>,
    val episodeId: String? = null,
    val seasonNumber: Long? = null,
    val episodeNumber: Long? = null,
    val resumePositionMs: Long = 0L,
    val nextEpisode: Episode? = null,
    val allEpisodes: List<Episode> = emptyList(),
    val isPreview: Boolean = false
)
