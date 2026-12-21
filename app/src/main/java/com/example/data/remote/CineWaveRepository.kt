package com.example.data.remote

import com.example.data.model.CatalogItem
import com.example.data.model.Episode
import com.example.data.model.FavoriteItem
import com.example.data.model.HistoryEntry
import com.example.data.model.MediaCollection
import com.example.data.model.MediaType
import com.example.data.model.UserProfile
import com.example.data.model.WatchStat
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CineWaveRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Connexion Google requise avant d'accéder aux données.")

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)
            .ifBlank { UUID.randomUUID().toString().replace("-", "") }

    // --- USER PROFILE ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error -> logFlowError(error, OperationType.GET, "users/$userId", userId) }

    suspend fun ensureUserProfile(): Result<UserProfile> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Non connecté"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val email = user.email.orEmpty()
            val isBootAdmin = email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
            if (isBootAdmin) {
                ensureBootstrappedAdminRecord(uid, email)
            }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val resolvedProfile = existing ?: UserProfile(userId = uid, displayName = user.displayName ?: "Utilisateur", email = email)
                if (isBootAdmin && resolvedProfile.role != "ADMIN") {
                    runCatching {
                        docRef.update(
                            mapOf(
                                "role" to "ADMIN",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                    }
                    Result.success(resolvedProfile.copy(role = "ADMIN"))
                } else {
                    Result.success(resolvedProfile)
                }
            } else {
                val role = if (isBootAdmin) "ADMIN" else "USER"
                val displayName = (user.displayName ?: email.substringBefore('@')).ifBlank { "Cinéphile" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email.take(160),
                    "avatarUrl" to (user.photoUrl?.toString().orEmpty().take(1000)),
                    "bio" to "Amateur de cinéma & séries sur CinéWave.",
                    "favoriteGenres" to listOf("Action", "Science-fiction"),
                    "preferredQuality" to "AUTO",
                    "autoPlayNext" to true,
                    "autoResume" to true,
                    "role" to role,
                    "totalWatchMinutes" to 0L,
                    "accountActive" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(
                    UserProfile(
                        id = uid,
                        userId = uid,
                        displayName = displayName,
                        email = email,
                        avatarUrl = user.photoUrl?.toString().orEmpty(),
                        bio = "Amateur de cinéma & séries sur CinéWave.",
                        favoriteGenres = listOf("Action", "Science-fiction"),
                        role = role,
                        accountActive = true
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun ensureBootstrappedAdminRecord(uid: String, email: String) {
        val adminRef = db.collection("admins").document(uid)
        try {
            val snap = adminRef.get().await()
            if (!snap.exists()) {
                adminRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to email.take(160),
                        "grantedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admins/$uid")
        }
    }

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "jackakoue95@gmail.com"
    }

    suspend fun updateUserProfile(
        displayName: String,
        bio: String,
        favoriteGenres: List<String>,
        preferredQuality: String,
        autoPlayNext: Boolean,
        autoResume: Boolean,
        avatarUrl: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Non connecté"))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().ifBlank { "Cinéphile" }.take(80)
            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "bio" to bio.trim().take(300),
                "favoriteGenres" to favoriteGenres.distinct().take(10),
                "preferredQuality" to preferredQuality.take(20),
                "autoPlayNext" to autoPlayNext,
                "autoResume" to autoResume,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarUrl != null) {
                updates["avatarUrl"] = avatarUrl.trim().take(1000)
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CATALOG & EPISODES ---

    fun observeCatalog(isAdmin: Boolean, userId: String): Flow<List<CatalogItem>> {
        val query = if (isAdmin) {
            db.collection("catalog")
        } else {
            db.collection("catalog").whereEqualTo("published", true)
        }
        return query.snapshots()
            .map { snapshot ->
                snapshot.toObjects(CatalogItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.viewCount }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "catalog", userId) }
    }

    fun observeEpisodes(seriesId: String, userId: String): Flow<List<Episode>> =
        db.collection("catalog").document(seriesId).collection("episodes")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Episode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<Episode> { it.seasonNumber }.thenBy { it.episodeNumber })
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "catalog/$seriesId/episodes", userId) }

    suspend fun getEpisodesOnce(seriesId: String): Result<List<Episode>> {
        val path = "catalog/$seriesId/episodes"
        return try {
            val snap = db.collection("catalog").document(seriesId).collection("episodes").get().await()
            val list = snap.toObjects(Episode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedWith(compareBy<Episode> { it.seasonNumber }.thenBy { it.episodeNumber })
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun incrementViewCount(mediaId: String): Result<Unit> {
        val path = "catalog/$mediaId"
        return try {
            requireUserId()
            db.collection("catalog").document(mediaId).update(
                mapOf(
                    "viewCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCatalogItem(item: CatalogItem): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Non connecté"))
        val isNew = item.id.isBlank()
        val docId = if (isNew) {
            sanitizeId(item.title.lowercase().replace(' ', '_')) + "_" + UUID.randomUUID().toString().take(6)
        } else {
            sanitizeId(item.id)
        }
        val path = "catalog/$docId"
        return try {
            val title = item.title.trim().take(120)
            require(title.isNotBlank()) { "Le titre est obligatoire." }
            val genres = item.genres.filter { it.isNotBlank() }.distinct().take(5).ifEmpty { listOf("Drame") }
            val safeSources = item.videoSources
                .filter { it.url.isNotBlank() }
                .take(12)
                .mapIndexed { idx, src -> src.copy(primary = if (idx == 0 && item.videoSources.none { it.primary }) true else src.primary).toMap() }
            val docRef = db.collection("catalog").document(docId)
            if (isNew) {
                val payload = mapOf(
                    "title" to title,
                    "mediaType" to MediaType.safeValueOf(item.mediaType).name,
                    "synopsis" to item.synopsis.trim().take(1500),
                    "genres" to genres,
                    "releaseYear" to item.releaseYear.coerceIn(1900L, 2100L),
                    "durationMinutes" to item.durationMinutes.coerceIn(1L, 2000L),
                    "rating" to item.rating.coerceIn(0.0, 10.0),
                    "ageRating" to item.ageRating.trim().ifBlank { "12+" }.take(12),
                    "posterUrl" to item.posterUrl.trim().take(1000),
                    "backdropUrl" to item.backdropUrl.trim().ifBlank { item.posterUrl.trim() }.take(1000),
                    "cast" to item.cast.filter { it.isNotBlank() }.take(15),
                    "director" to item.director.trim().take(120),
                    "language" to item.language.trim().ifBlank { "VF / VOSTFR" }.take(40),
                    "videoSources" to safeSources,
                    "featured" to item.featured,
                    "trending" to item.trending,
                    "recent" to item.recent,
                    "published" to item.published,
                    "viewCount" to item.viewCount.coerceAtLeast(0L),
                    "likeCount" to item.likeCount.coerceAtLeast(0L),
                    "ownerId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "title" to title,
                    "mediaType" to MediaType.safeValueOf(item.mediaType).name,
                    "synopsis" to item.synopsis.trim().take(1500),
                    "genres" to genres,
                    "releaseYear" to item.releaseYear.coerceIn(1900L, 2100L),
                    "durationMinutes" to item.durationMinutes.coerceIn(1L, 2000L),
                    "rating" to item.rating.coerceIn(0.0, 10.0),
                    "ageRating" to item.ageRating.trim().ifBlank { "12+" }.take(12),
                    "posterUrl" to item.posterUrl.trim().take(1000),
                    "backdropUrl" to item.backdropUrl.trim().ifBlank { item.posterUrl.trim() }.take(1000),
                    "cast" to item.cast.filter { it.isNotBlank() }.take(15),
                    "director" to item.director.trim().take(120),
                    "language" to item.language.trim().ifBlank { "VF / VOSTFR" }.take(40),
                    "videoSources" to safeSources,
                    "featured" to item.featured,
                    "trending" to item.trending,
                    "recent" to item.recent,
                    "published" to item.published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCatalogItem(mediaId: String): Result<Unit> {
        val path = "catalog/$mediaId"
        return try {
            requireUserId()
            // Remove any child episode documents before deleting the parent series
            runCatching {
                val eps = db.collection("catalog").document(mediaId).collection("episodes").get().await()
                if (!eps.isEmpty) {
                    eps.documents.chunked(400).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { batch.delete(it.reference) }
                        batch.commit().await()
                    }
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
            }
            db.collection("catalog").document(mediaId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveEpisode(seriesId: String, episode: Episode): Result<String> {
        val isNew = episode.id.isBlank()
        val epId = if (isNew) {
            "s${episode.seasonNumber}e${episode.episodeNumber}_${UUID.randomUUID().toString().take(4)}"
        } else {
            sanitizeId(episode.id)
        }
        val path = "catalog/$seriesId/episodes/$epId"
        return try {
            requireUserId()
            val title = episode.title.trim().take(140)
            require(title.isNotBlank()) { "Le titre de l'épisode est obligatoire." }
            val safeSources = episode.videoSources.filter { it.url.isNotBlank() }.take(12).map { it.toMap() }
            val docRef = db.collection("catalog").document(seriesId).collection("episodes").document(epId)
            if (isNew) {
                val payload = mapOf(
                    "seriesId" to seriesId,
                    "seasonNumber" to episode.seasonNumber.coerceIn(1L, 50L),
                    "episodeNumber" to episode.episodeNumber.coerceIn(1L, 200L),
                    "title" to title,
                    "description" to episode.description.trim().take(1000),
                    "durationMinutes" to episode.durationMinutes.coerceIn(1L, 500L),
                    "thumbnailUrl" to episode.thumbnailUrl.trim().take(1000),
                    "videoSources" to safeSources,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "seasonNumber" to episode.seasonNumber.coerceIn(1L, 50L),
                    "episodeNumber" to episode.episodeNumber.coerceIn(1L, 200L),
                    "title" to title,
                    "description" to episode.description.trim().take(1000),
                    "durationMinutes" to episode.durationMinutes.coerceIn(1L, 500L),
                    "thumbnailUrl" to episode.thumbnailUrl.trim().take(1000),
                    "videoSources" to safeSources,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(epId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEpisode(seriesId: String, episodeId: String): Result<Unit> {
        val path = "catalog/$seriesId/episodes/$episodeId"
        return try {
            requireUserId()
            db.collection("catalog").document(seriesId).collection("episodes").document(episodeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- FAVORITES ---

    fun observeFavorites(userId: String): Flow<List<FavoriteItem>> =
        db.collection("users").document(userId).collection("favorites")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FavoriteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "users/$userId/favorites", userId) }

    suspend fun toggleFavorite(item: CatalogItem, isCurrentlyFavorite: Boolean): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Non connecté"))
        val safeId = sanitizeId(item.id)
        val path = "users/$uid/favorites/$safeId"
        return try {
            val docRef = db.collection("users").document(uid).collection("favorites").document(safeId)
            if (isCurrentlyFavorite) {
                docRef.delete().await()
                Result.success(false)
            } else {
                docRef.set(
                    mapOf(
                        "mediaId" to safeId,
                        "title" to item.title.trim().ifBlank { "Titre CinéWave" }.take(120),
                        "mediaType" to MediaType.safeValueOf(item.mediaType).name,
                        "posterUrl" to item.posterUrl.take(1000),
                        "genres" to item.genres.take(5),
                        "releaseYear" to item.releaseYear.coerceIn(1900L, 2100L),
                        "rating" to item.rating.coerceIn(0.0, 10.0),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- HISTORY & CONTINUE WATCHING ---

    fun observeHistory(userId: String): Flow<List<HistoryEntry>> =
        db.collection("users").document(userId).collection("history")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(HistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "users/$userId/history", userId) }

    suspend fun saveWatchProgress(
        mediaId: String,
        title: String,
        subtitle: String?,
        mediaType: MediaType,
        posterUrl: String,
        genres: List<String>,
        positionMs: Long,
        durationMs: Long,
        lastSourceUrl: String,
        lastQuality: String,
        episodeId: String? = null,
        seasonNumber: Long? = null,
        episodeNumber: Long? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Non connecté"))
        val entryId = sanitizeId(
            if (episodeId.isNullOrBlank()) mediaId else "${mediaId}_${episodeId}"
        )
        val path = "users/$uid/history/$entryId"
        return try {
            val safeDuration = durationMs.coerceAtLeast(0L)
            val safePosition = positionMs.coerceAtLeast(0L)
            val completed = safeDuration > 0L && (safePosition.toFloat() / safeDuration.toFloat()) >= 0.90f
            val docRef = db.collection("users").document(uid).collection("history").document(entryId)
            val existing = docRef.get().await()
            val common = mutableMapOf<String, Any>(
                "title" to title.trim().ifBlank { "Vidéo CinéWave" }.take(140),
                "posterUrl" to posterUrl.trim().take(1000),
                "genres" to genres.take(5),
                "positionMs" to safePosition,
                "durationMs" to safeDuration,
                "completed" to completed,
                "lastSourceUrl" to lastSourceUrl.take(1500),
                "lastQuality" to lastQuality.take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!episodeId.isNullOrBlank()) common["episodeId"] = sanitizeId(episodeId)
            if (seasonNumber != null) common["seasonNumber"] = seasonNumber.coerceIn(0L, 50L)
            if (episodeNumber != null) common["episodeNumber"] = episodeNumber.coerceIn(0L, 200L)
            if (!subtitle.isNullOrBlank()) common["subtitle"] = subtitle.take(160)

            if (existing.exists()) {
                docRef.update(common).await()
            } else {
                common["mediaId"] = sanitizeId(mediaId)
                common["mediaType"] = mediaType.name
                common["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(common).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHistoryEntry(entryId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Non connecté"))
        val path = "users/$uid/history/$entryId"
        return try {
            db.collection("users").document(uid).collection("history").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllHistory(entries: List<HistoryEntry>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Non connecté"))
        return try {
            val batch = db.batch()
            entries.forEach { entry ->
                if (entry.id.isNotBlank()) {
                    batch.delete(db.collection("users").document(uid).collection("history").document(entry.id))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/history")
            Result.failure(e)
        }
    }

    // --- WATCH STATS & ADMIN ---

    suspend fun recordWatchMinutes(
        mediaId: String,
        mediaTitle: String,
        genre: String,
        mediaType: MediaType,
        minutesWatched: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Non connecté"))
        val statId = "st_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val path = "watch_stats/$statId"
        return try {
            val clamped = minutesWatched.coerceIn(1L, 300L)
            db.collection("watch_stats").document(statId).set(
                mapOf(
                    "userId" to uid,
                    "mediaId" to sanitizeId(mediaId),
                    "mediaTitle" to mediaTitle.trim().ifBlank { "Titre" }.take(140),
                    "genre" to genre.trim().ifBlank { "Drame" }.take(40),
                    "mediaType" to mediaType.name,
                    "minutesWatched" to clamped,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("users").document(uid).update(
                mapOf(
                    "totalWatchMinutes" to FieldValue.increment(clamped),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAllUsers(adminUid: String): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.totalWatchMinutes }
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "users", adminUid) }

    fun observeWatchStats(adminUid: String): Flow<List<WatchStat>> =
        db.collection("watch_stats")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(WatchStat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "watch_stats", adminUid) }

    suspend fun adminToggleUserActive(targetUser: UserProfile, active: Boolean): Result<Unit> {
        val path = "users/${targetUser.userId}"
        return try {
            requireUserId()
            db.collection("users").document(targetUser.userId).update(
                mapOf(
                    "accountActive" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminToggleUserRole(targetUser: UserProfile, makeAdmin: Boolean): Result<Unit> {
        val adminUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Non connecté"))
        if (targetUser.userId == adminUid && !makeAdmin) {
            return Result.failure(IllegalArgumentException("Impossible de retirer vos propres droits administrateur."))
        }
        val path = "users/${targetUser.userId}"
        return try {
            val newRole = if (makeAdmin) "ADMIN" else "USER"
            db.collection("users").document(targetUser.userId).update(
                mapOf(
                    "role" to newRole,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val adminRef = db.collection("admins").document(targetUser.userId)
            if (makeAdmin) {
                adminRef.set(
                    mapOf(
                        "userId" to targetUser.userId,
                        "email" to targetUser.email.ifBlank { "admin@cinewave.app" }.take(160),
                        "grantedBy" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                adminRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- EDITORIAL COLLECTIONS (/collections/{collectionId}) ---

    fun observeCollections(isAdmin: Boolean, userId: String): Flow<List<MediaCollection>> {
        val query = if (isAdmin) {
            db.collection("collections")
        } else {
            db.collection("collections").whereEqualTo("published", true)
        }
        return query.snapshots()
            .map { snapshot ->
                snapshot.toObjects(MediaCollection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<MediaCollection> { it.sortOrder }.thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) })
            }
            .catch { error -> logFlowError(error, OperationType.LIST, "collections", userId) }
    }

    suspend fun saveCollection(collection: MediaCollection): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Non connecté"))
        val isNew = collection.id.isBlank()
        val docId = if (isNew) {
            sanitizeId(collection.title.lowercase().replace(' ', '_')) + "_" + UUID.randomUUID().toString().take(6)
        } else {
            sanitizeId(collection.id)
        }
        val path = "collections/$docId"
        return try {
            val cleanTitle = collection.title.trim().take(80)
            require(cleanTitle.isNotBlank()) { "Le nom de la collection est obligatoire." }
            val cleanDescription = collection.description.trim().take(400)
            val cleanMediaIds = collection.mediaIds.map { sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(30)
            val safeOrder = collection.sortOrder.coerceIn(0L, 999L)
            val docRef = db.collection("collections").document(docId)
            if (isNew) {
                docRef.set(
                    mapOf(
                        "title" to cleanTitle,
                        "description" to cleanDescription,
                        "mediaIds" to cleanMediaIds,
                        "published" to collection.published,
                        "sortOrder" to safeOrder,
                        "ownerId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "description" to cleanDescription,
                        "mediaIds" to cleanMediaIds,
                        "published" to collection.published,
                        "sortOrder" to safeOrder,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCollection(collectionId: String): Result<Unit> {
        val safeId = sanitizeId(collectionId)
        val path = "collections/$safeId"
        return try {
            requireUserId()
            db.collection("collections").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, expectedUid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: (error as? Exception)
        if (root != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(root, op, path)
        }
        throw error
    }
}
