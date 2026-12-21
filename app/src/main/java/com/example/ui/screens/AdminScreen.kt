package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CatalogItem
import com.example.data.model.CineWaveGenres
import com.example.data.model.Episode
import com.example.data.model.MediaCollection
import com.example.data.model.MediaType
import com.example.data.model.UserProfile
import com.example.data.model.VideoSource
import com.example.data.model.WatchStat
import com.example.data.video.GalleryMediaHelper
import com.example.data.video.ImportedGalleryVideo
import com.example.ui.components.PosterArtwork
import com.example.ui.components.genreAccentColor
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.WaveCrimson
import com.example.ui.theme.WaveCyan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Composable
fun AdminScreen(
    currentUserId: String,
    catalog: List<CatalogItem>,
    collections: List<MediaCollection>,
    users: List<UserProfile>,
    watchStats: List<WatchStat>,
    observeEpisodes: (String) -> Flow<List<Episode>>,
    onSaveItem: (CatalogItem, () -> Unit) -> Unit,
    onDeleteItem: (String) -> Unit,
    onTogglePublished: (CatalogItem) -> Unit,
    onSaveEpisode: (String, Episode, () -> Unit) -> Unit,
    onDeleteEpisode: (String, String) -> Unit,
    onSaveCollection: (MediaCollection, () -> Unit) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onToggleCollectionPublished: (MediaCollection) -> Unit,
    onPreviewSource: (String, VideoSource) -> Unit,
    onToggleUserActive: (UserProfile, Boolean) -> Unit,
    onToggleUserRole: (UserProfile, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingItem by remember { mutableStateOf<CatalogItem?>(null) }
    var showNewItemDialog by remember { mutableStateOf(false) }
    var showAddChooser by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<CatalogItem?>(null) }
    var pendingDeleteEpisode by remember { mutableStateOf<Episode?>(null) }
    var editingCollection by remember { mutableStateOf<MediaCollection?>(null) }
    var showNewCollectionDialog by remember { mutableStateOf(false) }
    var pendingDeleteCollection by remember { mutableStateOf<MediaCollection?>(null) }
    var pendingMediaType by remember { mutableStateOf<MediaType?>(null) }
    var preloadedCatalogVideo by remember { mutableStateOf<ImportedGalleryVideo?>(null) }

    val seriesList = remember(catalog) { catalog.filter { it.parsedType == MediaType.SERIES } }
    var selectedSeriesId by remember(seriesList) { mutableStateOf(seriesList.firstOrNull()?.id) }
    var editingEpisode by remember { mutableStateOf<Episode?>(null) }
    var showNewEpisodeDialog by remember { mutableStateOf(false) }
    var preloadedEpisodeVideo by remember { mutableStateOf<ImportedGalleryVideo?>(null) }
    var isReadingGallery by remember { mutableStateOf(false) }

    // Zero-permission Photo Picker to import a movie or series directly from the Android gallery
    val catalogGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isReadingGallery = true
            scope.launch {
                val imported = GalleryMediaHelper.extractVideoMetadata(
                    context = context,
                    uri = uri,
                    defaultLabel = "Galerie"
                )
                isReadingGallery = false
                preloadedCatalogVideo = imported
                editingItem = null
                showNewItemDialog = true
            }
        }
    }

    // Zero-permission Photo Picker to import a series episode directly from the Android gallery
    val episodeGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && selectedSeriesId != null) {
            isReadingGallery = true
            scope.launch {
                val imported = GalleryMediaHelper.extractVideoMetadata(
                    context = context,
                    uri = uri,
                    defaultLabel = "Galerie"
                )
                isReadingGallery = false
                preloadedEpisodeVideo = imported
                editingEpisode = null
                showNewEpisodeDialog = true
            }
        }
    }

    val launchCatalogGallery: (MediaType) -> Unit = { type ->
        pendingMediaType = type
        catalogGalleryPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    val launchEpisodeGallery: () -> Unit = {
        episodeGalleryPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    // Zero-permission file browser fallback (for .mkv / Downloads outside default gallery albums)
    val catalogFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            isReadingGallery = true
            scope.launch {
                val imported = GalleryMediaHelper.extractVideoMetadata(
                    context = context,
                    uri = uri,
                    defaultLabel = "Fichier local"
                )
                isReadingGallery = false
                preloadedCatalogVideo = imported
                editingItem = null
                showNewItemDialog = true
            }
        }
    }

    Scaffold(
        containerColor = VoidObsidian,
        floatingActionButton = {
            if (selectedTab == 1 || (selectedTab == 2 && selectedSeriesId != null) || selectedTab == 3) {
                FloatingActionButton(
                    onClick = {
                        when (selectedTab) {
                            1 -> showAddChooser = true
                            2 -> launchEpisodeGallery()
                            3 -> {
                                editingCollection = null
                                showNewCollectionDialog = true
                            }
                        }
                    },
                    containerColor = WaveCrimson,
                    contentColor = VoidObsidian,
                    modifier = Modifier
                        .padding(bottom = 84.dp)
                        .testTag("admin_fab_add")
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = if (selectedTab == 3) "Nouvelle collection" else "Ajouter depuis la galerie"
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Tableau de bord Admin", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                Surface(shape = RoundedCornerShape(8.dp), color = WaveCyan.copy(alpha = 0.2f)) {
                    Text(
                        "ADMIN",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = WaveCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 8.dp,
                containerColor = VoidObsidian,
                contentColor = Color.White,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = WaveCrimson
                    )
                }
            ) {
                listOf("Stats", "Catalogue", "Séries", "Collections", "Utilisateurs").forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("admin_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                0 -> AdminStatsTab(
                    catalog = catalog,
                    users = users,
                    watchStats = watchStats,
                    isImportingGallery = isReadingGallery,
                    onImportMovieFromGallery = { launchCatalogGallery(MediaType.MOVIE) },
                    onImportSeriesFromGallery = { launchCatalogGallery(MediaType.SERIES) }
                )
                1 -> AdminCatalogTab(
                    catalog = catalog,
                    isImportingGallery = isReadingGallery,
                    onImportMovieFromGallery = { launchCatalogGallery(MediaType.MOVIE) },
                    onImportSeriesFromGallery = { launchCatalogGallery(MediaType.SERIES) },
                    onEdit = {
                        preloadedCatalogVideo = null
                        pendingMediaType = null
                        editingItem = it
                    },
                    onTogglePublished = onTogglePublished,
                    onDeleteRequest = { pendingDeleteItem = it },
                    onPreview = { item ->
                        item.primarySource?.let { onPreviewSource(item.title, it) }
                    }
                )
                2 -> {
                    val activeSeriesId = selectedSeriesId
                    val episodes by remember(activeSeriesId) {
                        if (activeSeriesId != null) observeEpisodes(activeSeriesId)
                        else kotlinx.coroutines.flow.flowOf(emptyList())
                    }.collectAsStateWithLifecycle(initialValue = emptyList())
                    AdminSeriesTab(
                        seriesList = seriesList,
                        selectedSeriesId = activeSeriesId,
                        episodes = episodes,
                        isImportingGallery = isReadingGallery,
                        onImportEpisodeFromGallery = launchEpisodeGallery,
                        onSelectSeries = { selectedSeriesId = it },
                        onEditEpisode = {
                            preloadedEpisodeVideo = null
                            editingEpisode = it
                        },
                        onDeleteEpisodeRequest = { ep -> pendingDeleteEpisode = ep }
                    )
                }
                3 -> AdminCollectionsTab(
                    collections = collections,
                    catalog = catalog,
                    onAddClick = {
                        editingCollection = null
                        showNewCollectionDialog = true
                    },
                    onEdit = { editingCollection = it },
                    onTogglePublished = onToggleCollectionPublished,
                    onDeleteRequest = { pendingDeleteCollection = it }
                )
                4 -> AdminUsersTab(
                    currentUserId = currentUserId,
                    users = users,
                    onToggleActive = onToggleUserActive,
                    onToggleRole = onToggleUserRole
                )
            }
        }
    }

    if (showNewItemDialog || editingItem != null) {
        MediaEditorDialog(
            initial = editingItem,
            initialMediaType = pendingMediaType,
            preloadedVideo = preloadedCatalogVideo,
            onDismiss = {
                showNewItemDialog = false
                editingItem = null
                pendingMediaType = null
                preloadedCatalogVideo = null
            },
            onPreviewSource = onPreviewSource,
            onSave = { item ->
                onSaveItem(item) {
                    showNewItemDialog = false
                    editingItem = null
                    pendingMediaType = null
                    preloadedCatalogVideo = null
                }
            }
        )
    }

    val seriesIdForDialog = selectedSeriesId
    if ((showNewEpisodeDialog || editingEpisode != null) && seriesIdForDialog != null) {
        EpisodeEditorDialog(
            seriesId = seriesIdForDialog,
            initial = editingEpisode,
            preloadedVideo = preloadedEpisodeVideo,
            onDismiss = {
                showNewEpisodeDialog = false
                editingEpisode = null
                preloadedEpisodeVideo = null
            },
            onPreviewSource = onPreviewSource,
            onSave = { ep ->
                onSaveEpisode(seriesIdForDialog, ep) {
                    showNewEpisodeDialog = false
                    editingEpisode = null
                    preloadedEpisodeVideo = null
                }
            }
        )
    }

    if (showAddChooser) {
        AlertDialog(
            onDismissRequest = { showAddChooser = false },
            containerColor = ElevatedCard,
            title = { Text("Ajouter au catalogue", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Choisissez une vidéo directement dans votre galerie pour l'importer automatiquement :",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Button(
                        onClick = {
                            showAddChooser = false
                            launchCatalogGallery(MediaType.MOVIE)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WaveCrimson,
                            contentColor = VoidObsidian
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Film depuis ma galerie", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            showAddChooser = false
                            launchCatalogGallery(MediaType.SERIES)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GlassSurface,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Tv, contentDescription = null, tint = WaveCrimson, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Série depuis ma galerie", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            showAddChooser = false
                            pendingMediaType = MediaType.MOVIE
                            catalogFilePicker.launch(arrayOf("video/*"))
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GlassSurface,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = WaveCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Choisir dans Mes Fichiers")
                    }
                    TextButton(
                        onClick = {
                            showAddChooser = false
                            preloadedCatalogVideo = null
                            pendingMediaType = null
                            editingItem = null
                            showNewItemDialog = true
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.AddLink, contentDescription = null, tint = WaveCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ajouter par lien vidéo (MP4, HLS, Drive…)", color = WaveCyan)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddChooser = false }, modifier = Modifier.height(48.dp)) {
                    Text("Fermer", color = TextSecondary)
                }
            }
        )
    }

    val itemToDelete = pendingDeleteItem
    if (itemToDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            containerColor = ElevatedCard,
            title = { Text("Retirer ce titre ?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Voulez-vous vraiment supprimer « ${itemToDelete.title} » du catalogue CinéWave ?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = itemToDelete.id
                        pendingDeleteItem = null
                        onDeleteItem(id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WaveCrimson,
                        contentColor = VoidObsidian
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Supprimer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }, modifier = Modifier.height(48.dp)) {
                    Text("Annuler", color = TextSecondary)
                }
            }
        )
    }

    val episodeToDelete = pendingDeleteEpisode
    if (episodeToDelete != null && seriesIdForDialog != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteEpisode = null },
            containerColor = ElevatedCard,
            title = { Text("Supprimer cet épisode ?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Voulez-vous retirer « ${episodeToDelete.codeLabel} · ${episodeToDelete.title} » ?",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val epId = episodeToDelete.id
                        pendingDeleteEpisode = null
                        onDeleteEpisode(seriesIdForDialog, epId)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WaveCrimson,
                        contentColor = VoidObsidian
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Supprimer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEpisode = null }, modifier = Modifier.height(48.dp)) {
                    Text("Annuler", color = TextSecondary)
                }
            }
        )
    }

    if (showNewCollectionDialog || editingCollection != null) {
        CollectionEditorDialog(
            initial = editingCollection,
            catalog = catalog,
            onDismiss = {
                showNewCollectionDialog = false
                editingCollection = null
            },
            onSave = { col ->
                onSaveCollection(col) {
                    showNewCollectionDialog = false
                    editingCollection = null
                }
            }
        )
    }

    val colToDelete = pendingDeleteCollection
    if (colToDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteCollection = null },
            containerColor = ElevatedCard,
            title = { Text("Supprimer cette collection ?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Voulez-vous vraiment supprimer la collection « ${colToDelete.title} » ? Les films et séries resteront dans le catalogue.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = colToDelete.id
                        pendingDeleteCollection = null
                        onDeleteCollection(id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WaveCrimson,
                        contentColor = VoidObsidian
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Supprimer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCollection = null }, modifier = Modifier.height(48.dp)) {
                    Text("Annuler", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun AdminGalleryImportCard(
    title: String,
    subtitle: String,
    isImporting: Boolean,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ElevatedCard)
            .border(1.dp, WaveCrimson.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(WaveCrimson.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                if (isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = WaveCrimson,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.VideoLibrary,
                        contentDescription = null,
                        tint = WaveCrimson,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onPrimaryClick,
                enabled = !isImporting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = WaveCrimson,
                    contentColor = VoidObsidian
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("admin_gallery_primary_button")
            ) {
                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(primaryLabel, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            if (secondaryLabel != null && onSecondaryClick != null) {
                Button(
                    onClick = onSecondaryClick,
                    enabled = !isImporting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GlassSurface,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_gallery_secondary_button")
                ) {
                    Icon(Icons.Rounded.Tv, contentDescription = null, tint = WaveCrimson, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(secondaryLabel, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun AdminStatsTab(
    catalog: List<CatalogItem>,
    users: List<UserProfile>,
    watchStats: List<WatchStat>,
    isImportingGallery: Boolean,
    onImportMovieFromGallery: () -> Unit,
    onImportSeriesFromGallery: () -> Unit
) {
    val totalViews = remember(catalog) { catalog.sumOf { it.viewCount } }
    val moviesCount = remember(catalog) { catalog.count { it.parsedType == MediaType.MOVIE } }
    val seriesCount = remember(catalog) { catalog.count { it.parsedType == MediaType.SERIES } }
    val totalMinutes = remember(watchStats, users) {
        watchStats.sumOf { it.minutesWatched }.takeIf { it > 0L } ?: users.sumOf { it.totalWatchMinutes }
    }

    val viewsByGenre = remember(catalog) {
        CineWaveGenres.ALL.map { g ->
            g to catalog.filter { it.genres.contains(g) }.sumOf { it.viewCount }
        }
    }
    val maxGenreViews = remember(viewsByGenre) { viewsByGenre.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiTile(Icons.Rounded.Movie, "$moviesCount / $seriesCount", "Films / Séries", WaveCrimson, Modifier.weight(1f))
                AdminKpiTile(Icons.Rounded.Visibility, totalViews.toString(), "Vues totales", WaveCyan, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminKpiTile(Icons.Rounded.People, users.size.toString(), "Utilisateurs", SuccessEmerald, Modifier.weight(1f))
                AdminKpiTile(Icons.Rounded.Tv, "$totalMinutes min", "Temps regardé", Color(0xFFF5B942), Modifier.weight(1f))
            }
        }

        // Compose Canvas Bar Chart by Genre
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ElevatedCard)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text("Audience par catégorie (vues)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(Modifier.height(14.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val count = viewsByGenre.size
                    val barSpacing = 12.dp.toPx()
                    val barWidth = (size.width - barSpacing * (count - 1)) / count
                    viewsByGenre.forEachIndexed { idx, (genre, views) ->
                        val ratio = (views.toFloat() / maxGenreViews.toFloat()).coerceIn(0.06f, 1f)
                        val barH = size.height * ratio
                        val x = idx * (barWidth + barSpacing)
                        drawRoundRect(
                            color = genreAccentColor(genre),
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    viewsByGenre.forEach { (g, _) ->
                        Text(
                            text = g.take(4),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Top 5 titles
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ElevatedCard)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Titres les plus regardés", style = MaterialTheme.typography.titleMedium, color = Color.White)
                if (catalog.isEmpty()) {
                    Text(
                        "Aucun titre pour le moment.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                } else {
                    catalog.sortedByDescending { it.viewCount }.take(5).forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "#${idx + 1}  ${item.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text("${item.viewCount} vues", style = MaterialTheme.typography.labelMedium, color = WaveCyan)
                        }
                    }
                }
            }
        }

        // Direct gallery import card on Stats Dashboard
        item {
            AdminGalleryImportCard(
                title = "Ajouter depuis ma galerie",
                subtitle = "Sélectionnez une vidéo locale : titre, durée, qualité et vignette sont remplis automatiquement.",
                isImporting = isImportingGallery,
                primaryLabel = "Film (galerie)",
                onPrimaryClick = onImportMovieFromGallery,
                secondaryLabel = "Série (galerie)",
                onSecondaryClick = onImportSeriesFromGallery
            )
        }
    }
}

@Composable
private fun AdminKpiTile(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ElevatedCard)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(8.dp))
        Text(value, style = MaterialTheme.typography.headlineMedium, color = Color.White)
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

@Composable
private fun AdminCatalogTab(
    catalog: List<CatalogItem>,
    isImportingGallery: Boolean,
    onImportMovieFromGallery: () -> Unit,
    onImportSeriesFromGallery: () -> Unit,
    onEdit: (CatalogItem) -> Unit,
    onTogglePublished: (CatalogItem) -> Unit,
    onDeleteRequest: (CatalogItem) -> Unit,
    onPreview: (CatalogItem) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "catalog_gallery_import") {
            AdminGalleryImportCard(
                title = "Importer films et séries",
                subtitle = "Ajoutez vos vidéos et affiches directement depuis la galerie de votre appareil.",
                isImporting = isImportingGallery,
                primaryLabel = "+ Film",
                onPrimaryClick = onImportMovieFromGallery,
                secondaryLabel = "+ Série",
                onSecondaryClick = onImportSeriesFromGallery
            )
        }
        if (catalog.isEmpty()) {
            item(key = "catalog_empty") {
                Text(
                    "Aucun film ni série pour le moment. Appuyez sur + Film ou + Série ci-dessus pour ajouter vos vidéos depuis votre galerie.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp)
                )
            }
        }
        items(catalog, key = { it.id }) { item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ElevatedCard)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PosterArtwork(
                        url = item.posterUrl,
                        contentDescription = item.title,
                        modifier = Modifier
                            .size(width = 56.dp, height = 78.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${item.parsedType.labelFr} · ${item.releaseYear} · ${if (item.published) "Publié" else "Masqué"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (item.published) SuccessEmerald else Color(0xFFF5B942)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${item.videoSources.size} source(s) · ${item.viewCount} vues",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onTogglePublished(item) }) {
                        Icon(
                            imageVector = if (item.published) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = if (item.published) "Masquer du catalogue" else "Publier",
                            tint = if (item.published) SuccessEmerald else Color(0xFFF5B942)
                        )
                    }
                    if (item.primarySource != null) {
                        IconButton(onClick = { onPreview(item) }) {
                            Icon(Icons.Rounded.PlayCircleOutline, contentDescription = "Aperçu", tint = WaveCyan)
                        }
                    }
                    IconButton(onClick = { onEdit(item) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Modifier", tint = Color.White)
                    }
                    IconButton(onClick = { onDeleteRequest(item) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = WaveCrimson)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSeriesTab(
    seriesList: List<CatalogItem>,
    selectedSeriesId: String?,
    episodes: List<Episode>,
    isImportingGallery: Boolean,
    onImportEpisodeFromGallery: () -> Unit,
    onSelectSeries: (String) -> Unit,
    onEditEpisode: (Episode) -> Unit,
    onDeleteEpisodeRequest: (Episode) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (seriesList.isEmpty()) {
            Text(
                "Aucune série dans le catalogue. Ajoutez une série dans l'onglet Catalogue.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(20.dp)
            )
            return
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(seriesList, key = { it.id }) { s ->
                FilterChip(
                    selected = s.id == selectedSeriesId,
                    onClick = { onSelectSeries(s.id) },
                    label = { Text(s.title) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = WaveCyan,
                        selectedLabelColor = VoidObsidian,
                        containerColor = GlassSurface,
                        labelColor = Color.White
                    ),
                    border = null,
                    modifier = Modifier.height(48.dp)
                )
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedSeriesId != null) {
                item(key = "series_gallery_import") {
                    AdminGalleryImportCard(
                        title = "Épisode depuis ma galerie",
                        subtitle = "Importez directement un fichier vidéo de votre galerie dans cette série.",
                        isImporting = isImportingGallery,
                        primaryLabel = "+ Épisode (galerie)",
                        onPrimaryClick = onImportEpisodeFromGallery
                    )
                }
            }
            if (episodes.isEmpty()) {
                item {
                    Text(
                        "Aucun épisode pour cette série. Appuyez sur + pour en ajouter un.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }
            items(episodes, key = { it.id }) { ep ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ElevatedCard)
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ep.codeLabel, style = MaterialTheme.typography.labelSmall, color = WaveCyan, fontWeight = FontWeight.Bold)
                        Text(ep.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text("${ep.durationMinutes} min · ${ep.videoSources.size} source(s)", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                    IconButton(onClick = { onEditEpisode(ep) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Modifier", tint = Color.White)
                    }
                    IconButton(onClick = { onDeleteEpisodeRequest(ep) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = WaveCrimson)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    currentUserId: String,
    users: List<UserProfile>,
    onToggleActive: (UserProfile, Boolean) -> Unit,
    onToggleRole: (UserProfile, Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(users, key = { it.userId }) { user ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ElevatedCard)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.displayName.ifBlank { "Utilisateur" }, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(user.email, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${user.totalWatchMinutes} min vues", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (user.role == "ADMIN") WaveCyan.copy(alpha = 0.2f) else GlassSurface
                    ) {
                        Text(
                            user.role,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (user.role == "ADMIN") WaveCyan else TextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Actif", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = user.accountActive,
                            enabled = user.userId != currentUserId,
                            onCheckedChange = { onToggleActive(user, it) }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Admin", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = user.role == "ADMIN",
                            enabled = user.userId != currentUserId,
                            onCheckedChange = { onToggleRole(user, it) }
                        )
                    }
                }
            }
        }
    }
}
