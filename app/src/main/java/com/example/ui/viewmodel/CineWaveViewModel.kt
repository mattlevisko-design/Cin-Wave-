package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CatalogItem
import com.example.data.model.CineWaveGenres
import com.example.data.model.Episode
import com.example.data.model.FavoriteItem
import com.example.data.model.HistoryEntry
import com.example.data.model.MediaCollection
import com.example.data.model.MediaType
import com.example.data.model.PlaybackRequest
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VideoSource
import com.example.data.model.WatchStat
import com.example.data.remote.CineWaveRepository
import com.example.data.remote.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CineWaveViewModel(
    private val repository: CineWaveRepository,
    val currentUserId: String,
    val userEmail: String?
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedGenreFilter = MutableStateFlow<String?>(null)
    val selectedGenreFilter: StateFlow<String?> = _selectedGenreFilter.asStateFlow()

    private val _selectedTypeFilter = MutableStateFlow<MediaType?>(null)
    val selectedTypeFilter: StateFlow<MediaType?> = _selectedTypeFilter.asStateFlow()

    private val _selectedMediaId = MutableStateFlow<String?>(null)
    val selectedMediaId: StateFlow<String?> = _selectedMediaId.asStateFlow()

    private val _activePlayback = MutableStateFlow<PlaybackRequest?>(null)
    val activePlayback: StateFlow<PlaybackRequest?> = _activePlayback.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile().onFailure { err ->
                Log.w(TAG, "Profile ensure warning: ${err.message}")
            }
        }
    }

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error -> unwrapOrRethrow(error, "profile") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val isAdmin: StateFlow<Boolean> = userProfile
        .map { profile ->
            profile?.hasAdminRole == true ||
                userEmail.equals("jackakoue95@gmail.com", ignoreCase = true)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            userEmail.equals("jackakoue95@gmail.com", ignoreCase = true)
        )

    private val rawCatalogState: StateFlow<UiState<List<CatalogItem>>> = isAdmin
        .flatMapLatest { admin ->
            repository.observeCatalog(isAdmin = admin, userId = currentUserId)
                .map<List<CatalogItem>, UiState<List<CatalogItem>>> { UiState.Success(it) }
                .catch { error ->
                    val root = unwrapOrRethrow(error, "catalog")
                    emit(UiState.Error(friendlyFirestoreMessage(root)))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val catalogState: StateFlow<UiState<List<CatalogItem>>> = rawCatalogState

    val catalogItems: StateFlow<List<CatalogItem>> = catalogState
        .map { if (it is UiState.Success) it.data else emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val publishedCatalog: StateFlow<List<CatalogItem>> = catalogItems
        .map { list -> list.filter { it.published } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val mediaCollections: StateFlow<List<MediaCollection>> = isAdmin
        .flatMapLatest { admin ->
            repository.observeCollections(isAdmin = admin, userId = currentUserId)
                .catch { error -> unwrapOrRethrow(error, "collections") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val publishedCollections: StateFlow<List<MediaCollection>> = mediaCollections
        .map { list -> list.filter { it.published } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val favorites: StateFlow<List<FavoriteItem>> = repository.observeFavorites(currentUserId)
        .catch { error -> unwrapOrRethrow(error, "favorites") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val favoriteIds: StateFlow<Set<String>> = favorites
        .map { list -> list.map { it.mediaId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptySet())

    val history: StateFlow<List<HistoryEntry>> = repository.observeHistory(currentUserId)
        .catch { error -> unwrapOrRethrow(error, "history") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val continueWatching: StateFlow<List<HistoryEntry>> = history
        .map { entries -> entries.filter { !it.completed && it.positionMs > 0L }.take(12) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val recommendedItems: StateFlow<List<CatalogItem>> = combine(
        publishedCatalog,
        userProfile,
        history,
        favorites
    ) { catalog, profile, hist, favs ->
        val preferredGenres = mutableMapOf<String, Int>()
        profile?.favoriteGenres?.forEach { g -> preferredGenres[g] = (preferredGenres[g] ?: 0) + 4 }
        hist.forEach { h -> h.genres.forEach { g -> preferredGenres[g] = (preferredGenres[g] ?: 0) + 2 } }
        favs.forEach { f -> f.genres.forEach { g -> preferredGenres[g] = (preferredGenres[g] ?: 0) + 3 } }
        val watchedIds = hist.filter { it.completed }.map { it.mediaId }.toSet()
        catalog.sortedByDescending { item ->
            var score = item.rating * 1.5
            item.genres.forEach { g -> score += (preferredGenres[g] ?: 0) * 1.8 }
            if (item.trending) score += 2.0
            if (item.id in watchedIds) score -= 5.0
            score
        }.take(10)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val filteredCatalog: StateFlow<List<CatalogItem>> = combine(
        publishedCatalog,
        searchQuery,
        selectedGenreFilter,
        selectedTypeFilter
    ) { catalog, query, genre, type ->
        val q = query.trim().lowercase()
        catalog.filter { item ->
            val matchType = type == null || item.parsedType == type
            val matchGenre = genre == null || item.genres.any { it.equals(genre, ignoreCase = true) }
            val matchQuery = q.isBlank() ||
                item.title.lowercase().contains(q) ||
                item.synopsis.lowercase().contains(q) ||
                item.director.lowercase().contains(q) ||
                item.genres.any { it.lowercase().contains(q) } ||
                item.cast.any { it.lowercase().contains(q) }
            matchType && matchGenre && matchQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val selectedItem: StateFlow<CatalogItem?> = combine(
        catalogItems,
        selectedMediaId
    ) { catalog, id ->
        if (id == null) null else catalog.firstOrNull { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val selectedSeriesEpisodes: StateFlow<List<Episode>> = selectedItem
        .flatMapLatest { item ->
            if (item == null || item.parsedType != MediaType.SERIES) {
                flowOf(emptyList())
            } else {
                repository.observeEpisodes(item.id, currentUserId)
                    .catch { error -> unwrapOrRethrow(error, "episodes") }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    // --- ADMIN STREAMS (gated behind isAdmin == true) ---
    val adminUsers: StateFlow<List<UserProfile>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else repository.observeAllUsers(currentUserId)
                .catch { error -> unwrapOrRethrow(error, "admin_users") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val adminWatchStats: StateFlow<List<WatchStat>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(emptyList())
            else repository.observeWatchStats(currentUserId)
                .catch { error -> unwrapOrRethrow(error, "watch_stats") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    // --- ACTIONS ---

    fun clearToast() { _toastMessage.value = null }
    fun showToast(msg: String) { _toastMessage.value = msg }

    fun updateSearchQuery(q: String) { _searchQuery.value = q }
    fun toggleGenreFilter(genre: String?) {
        _selectedGenreFilter.value = if (_selectedGenreFilter.value == genre) null else genre
    }
    fun selectTypeFilter(type: MediaType?) { _selectedTypeFilter.value = type }

    fun openDetail(mediaId: String) { _selectedMediaId.value = mediaId }
    fun closeDetail() { _selectedMediaId.value = null }

    fun toggleFavorite(item: CatalogItem) {
        val isFav = favoriteIds.value.contains(item.id)
        viewModelScope.launch {
            repository.toggleFavorite(item, isFav)
                .onSuccess { added ->
                    _toastMessage.value = if (added) "Ajouté à Ma liste" else "Retiré de Ma liste"
                }
                .onFailure { err -> _toastMessage.value = friendlyFirestoreMessage(err) }
        }
    }

    fun startPlayback(
        item: CatalogItem,
        episode: Episode? = null,
        allEpisodes: List<Episode> = emptyList(),
        forceFromStart: Boolean = false
    ) {
        val sources = episode?.videoSources?.takeIf { it.isNotEmpty() } ?: item.videoSources
        if (sources.isEmpty()) {
            _toastMessage.value = "Aucune source vidéo configurée pour ce titre."
            return
        }
        val autoResume = userProfile.value?.autoResume ?: true
        val savedEntry = if (!forceFromStart && autoResume) {
            history.value.firstOrNull { entry ->
                if (episode != null) entry.mediaId == item.id && entry.episodeId == episode.id
                else entry.mediaId == item.id && entry.episodeId == null
            }
        } else null
        val resumeMs = if (savedEntry != null && !savedEntry.completed) savedEntry.positionMs else 0L

        val nextEp = if (episode != null && allEpisodes.isNotEmpty()) {
            val idx = allEpisodes.indexOfFirst { it.id == episode.id }
            if (idx in 0 until allEpisodes.lastIndex) allEpisodes[idx + 1] else null
        } else null

        val subtitle = episode?.let { "${it.codeLabel} · ${it.title}" }
        _activePlayback.value = PlaybackRequest(
            mediaId = item.id,
            title = item.title,
            subtitle = subtitle,
            mediaType = item.parsedType,
            posterUrl = episode?.thumbnailUrl?.ifBlank { item.backdropUrl } ?: item.backdropUrl.ifBlank { item.posterUrl },
            genres = item.genres,
            sources = sources,
            episodeId = episode?.id,
            seasonNumber = episode?.seasonNumber,
            episodeNumber = episode?.episodeNumber,
            resumePositionMs = resumeMs,
            nextEpisode = nextEp,
            allEpisodes = allEpisodes,
            isPreview = false
        )

        viewModelScope.launch {
            repository.incrementViewCount(item.id)
        }
    }

    fun resumeFromHistory(entry: HistoryEntry) {
        val item = catalogItems.value.firstOrNull { it.id == entry.mediaId }
        if (item == null) {
            _toastMessage.value = "Ce titre n'est plus disponible dans le catalogue."
            return
        }
        if (entry.mediaType == MediaType.SERIES.name && !entry.episodeId.isNullOrBlank()) {
            viewModelScope.launch {
                val eps = repository.getEpisodesOnce(item.id).getOrNull().orEmpty()
                val ep = eps.firstOrNull { it.id == entry.episodeId }
                startPlayback(item, ep, eps, forceFromStart = false)
            }
        } else {
            startPlayback(item, forceFromStart = false)
        }
    }

    fun startPreviewPlayback(title: String, source: VideoSource) {
        _activePlayback.value = PlaybackRequest(
            mediaId = "preview",
            title = title.ifBlank { "Aperçu vidéo" },
            subtitle = "Aperçu avant publication · ${source.format}",
            mediaType = MediaType.MOVIE,
            posterUrl = "drawable://img_hero_nebula",
            genres = listOf(CineWaveGenres.DRAMA),
            sources = listOf(source),
            isPreview = true
        )
    }

    fun playNextEpisode(current: PlaybackRequest) {
        val next = current.nextEpisode ?: return
        val item = catalogItems.value.firstOrNull { it.id == current.mediaId } ?: return
        startPlayback(item, next, current.allEpisodes, forceFromStart = true)
    }

    fun closePlayback() {
        _activePlayback.value = null
    }

    fun persistProgress(
        request: PlaybackRequest,
        positionMs: Long,
        durationMs: Long,
        sourceUrl: String,
        quality: String,
        sessionMinutesDelta: Long = 0L
    ) {
        if (request.isPreview) return
        viewModelScope.launch {
            repository.saveWatchProgress(
                mediaId = request.mediaId,
                title = request.title,
                subtitle = request.subtitle,
                mediaType = request.mediaType,
                posterUrl = request.posterUrl,
                genres = request.genres,
                positionMs = positionMs,
                durationMs = durationMs,
                lastSourceUrl = sourceUrl,
                lastQuality = quality,
                episodeId = request.episodeId,
                seasonNumber = request.seasonNumber,
                episodeNumber = request.episodeNumber
            )
            if (sessionMinutesDelta >= 1L) {
                repository.recordWatchMinutes(
                    mediaId = request.mediaId,
                    mediaTitle = request.title,
                    genre = request.genres.firstOrNull() ?: "Drame",
                    mediaType = request.mediaType,
                    minutesWatched = sessionMinutesDelta
                )
            }
        }
    }

    fun deleteHistoryEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteHistoryEntry(entryId)
                .onSuccess { _toastMessage.value = "Entrée supprimée de l'historique." }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun clearAllHistory() {
        val current = history.value
        if (current.isEmpty()) return
        viewModelScope.launch {
            repository.clearAllHistory(current)
                .onSuccess { _toastMessage.value = "Historique effacé." }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun saveProfile(
        displayName: String,
        bio: String,
        favoriteGenres: List<String>,
        preferredQuality: String,
        autoPlayNext: Boolean,
        autoResume: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateUserProfile(
                displayName = displayName,
                bio = bio,
                favoriteGenres = favoriteGenres,
                preferredQuality = preferredQuality,
                autoPlayNext = autoPlayNext,
                autoResume = autoResume
            ).onSuccess {
                _toastMessage.value = "Profil mis à jour."
            }.onFailure {
                _toastMessage.value = friendlyFirestoreMessage(it)
            }
            _isBusy.value = false
        }
    }

    // --- ADMIN ACTIONS ---

    fun saveCatalogItem(item: CatalogItem, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCatalogItem(item)
                .onSuccess {
                    _toastMessage.value = if (item.id.isBlank()) "Titre ajouté au catalogue." else "Titre mis à jour."
                    onSuccess()
                }
                .onFailure { err ->
                    _toastMessage.value = friendlyFirestoreMessage(err)
                }
            _isBusy.value = false
        }
    }

    fun deleteCatalogItem(mediaId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteCatalogItem(mediaId)
                .onSuccess { _toastMessage.value = "Titre supprimé définitivement." }
                .onFailure { err -> _toastMessage.value = friendlyFirestoreMessage(err) }
            _isBusy.value = false
        }
    }

    fun toggleCatalogItemPublished(item: CatalogItem) {
        val nextPublished = !item.published
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCatalogItem(item.copy(published = nextPublished))
                .onSuccess {
                    _toastMessage.value = if (nextPublished) "Titre publié et visible." else "Titre retiré de l'accueil (masqué)."
                }
                .onFailure { err -> _toastMessage.value = friendlyFirestoreMessage(err) }
            _isBusy.value = false
        }
    }

    fun saveEpisode(seriesId: String, episode: Episode, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveEpisode(seriesId, episode)
                .onSuccess {
                    _toastMessage.value = if (episode.id.isBlank()) "Épisode ajouté." else "Épisode mis à jour."
                    onSuccess()
                }
                .onFailure { err ->
                    _toastMessage.value = friendlyFirestoreMessage(err)
                }
            _isBusy.value = false
        }
    }

    fun deleteEpisode(seriesId: String, episodeId: String) {
        viewModelScope.launch {
            repository.deleteEpisode(seriesId, episodeId)
                .onSuccess { _toastMessage.value = "Épisode supprimé." }
                .onFailure { err -> _toastMessage.value = friendlyFirestoreMessage(err) }
        }
    }

    fun observeSeriesEpisodesForAdmin(seriesId: String) =
        repository.observeEpisodes(seriesId, currentUserId)
            .catch { error -> unwrapOrRethrow(error, "admin_episodes") }

    fun toggleUserActive(target: UserProfile, active: Boolean) {
        viewModelScope.launch {
            repository.adminToggleUserActive(target, active)
                .onSuccess {
                    _toastMessage.value = if (active) "Compte réactivé." else "Compte suspendu."
                }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun toggleUserRole(target: UserProfile, makeAdmin: Boolean) {
        viewModelScope.launch {
            repository.adminToggleUserRole(target, makeAdmin)
                .onSuccess {
                    _toastMessage.value = if (makeAdmin) "Promu administrateur." else "Droits administrateur retirés."
                }
                .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
        }
    }

    fun saveCollection(collection: MediaCollection, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCollection(collection)
                .onSuccess {
                    _toastMessage.value = if (collection.id.isBlank()) "Collection créée." else "Collection mise à jour."
                    onSuccess()
                }
                .onFailure { err ->
                    _toastMessage.value = friendlyFirestoreMessage(err)
                }
            _isBusy.value = false
        }
    }

    fun deleteCollection(collectionId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteCollection(collectionId)
                .onSuccess { _toastMessage.value = "Collection supprimée." }
                .onFailure { err -> _toastMessage.value = friendlyFirestoreMessage(err) }
            _isBusy.value = false
        }
    }

    fun toggleCollectionPublished(collection: MediaCollection) {
        val nextPublished = !collection.published
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCollection(collection.copy(published = nextPublished))
                .onSuccess {
                    _toastMessage.value = if (nextPublished) "Collection publiée sur l'accueil." else "Collection masquée."
                }
                .onFailure { err -> _toastMessage.value = friendlyFirestoreMessage(err) }
            _isBusy.value = false
        }
    }

    private fun unwrapOrRethrow(error: Throwable, tag: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Stream error [$tag]: ${root.message}", root)
        return root
    }

    private companion object {
        const val TAG = "CineWaveVM"
        const val STOP_TIMEOUT = 5000L
    }
}
