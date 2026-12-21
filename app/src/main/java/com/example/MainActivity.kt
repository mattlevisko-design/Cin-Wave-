package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.model.CineWaveGenres
import com.example.data.model.UiState
import com.example.data.remote.CineWaveRepository
import com.example.ui.components.CineWaveBrandLogo
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.FavoritesHistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.theme.CardDark
import com.example.ui.theme.CineOrange
import com.example.ui.theme.CineOrangeDark
import com.example.ui.theme.CineWaveTheme
import com.example.ui.theme.NavBarBlack
import com.example.ui.theme.OnCineOrange
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.CineWaveViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class CineWaveTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Accueil", Icons.Rounded.Home, Icons.Outlined.Home),
    SEARCH("search", "Explorer", Icons.Rounded.Search, Icons.Outlined.Search),
    FAVORITES("favorites", "Ma liste", Icons.Rounded.Star, Icons.Outlined.StarOutline),
    PROFILE("profile", "Profil", Icons.Rounded.Person, Icons.Outlined.PersonOutline),
    ADMIN("admin", "Admin", Icons.Rounded.AdminPanelSettings, Icons.Rounded.AdminPanelSettings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkScrim = PureBlack.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(darkScrim),
            navigationBarStyle = SystemBarStyle.dark(darkScrim)
        )
        setContent {
            CineWaveTheme {
                CineWaveRoot()
            }
        }
    }
}

@Composable
private fun CineWaveRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val viewModel: CineWaveViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        CineWaveViewModel(
                            repository = CineWaveRepository(db),
                            currentUserId = user.uid,
                            userEmail = user.email
                        )
                    }
                }
            )
            CineWaveMainShell(
                viewModel = viewModel,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CineWaveMainShell(
    viewModel: CineWaveViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val catalogState by viewModel.catalogState.collectAsStateWithLifecycle()
    val catalogItems by viewModel.catalogItems.collectAsStateWithLifecycle()
    val publishedCatalog by viewModel.publishedCatalog.collectAsStateWithLifecycle()
    val mediaCollections by viewModel.mediaCollections.collectAsStateWithLifecycle()
    val publishedCollections by viewModel.publishedCollections.collectAsStateWithLifecycle()
    val recommended by viewModel.recommendedItems.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val filteredCatalog by viewModel.filteredCatalog.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedGenreFilter by viewModel.selectedGenreFilter.collectAsStateWithLifecycle()
    val selectedTypeFilter by viewModel.selectedTypeFilter.collectAsStateWithLifecycle()
    val selectedItem by viewModel.selectedItem.collectAsStateWithLifecycle()
    val selectedEpisodes by viewModel.selectedSeriesEpisodes.collectAsStateWithLifecycle()
    val activePlayback by viewModel.activePlayback.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val adminUsers by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminWatchStats by viewModel.adminWatchStats.collectAsStateWithLifecycle()

    var currentTabName by rememberSaveable { mutableStateOf(CineWaveTab.HOME.name) }
    val currentTab = CineWaveTab.entries.firstOrNull { it.name == currentTabName } ?: CineWaveTab.HOME
    var listInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var showQuickMenu by remember { mutableStateOf(false) }

    val railTabs = remember(isAdmin) {
        if (isAdmin) CineWaveTab.entries else CineWaveTab.entries.filter { it != CineWaveTab.ADMIN }
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    BackHandler(enabled = selectedItem == null && activePlayback == null && currentTab != CineWaveTab.HOME) {
        currentTabName = CineWaveTab.HOME.name
    }

    val playback = activePlayback
    if (playback != null) {
        PlayerScreen(
            request = playback,
            preferredQualityCode = userProfile?.preferredQuality ?: "AUTO",
            autoPlayNextEnabled = userProfile?.autoPlayNext ?: true,
            onPersistProgress = { pos, dur, url, quality, mins ->
                viewModel.persistProgress(playback, pos, dur, url, quality, mins)
            },
            onPlayNextEpisode = { viewModel.playNextEpisode(playback) },
            onClose = { viewModel.closePlayback() }
        )
        return
    }

    val detailItem = selectedItem
    if (detailItem != null) {
        DetailScreen(
            item = detailItem,
            episodes = selectedEpisodes,
            history = history,
            isFavorite = favoriteIds.contains(detailItem.id),
            onBack = { viewModel.closeDetail() },
            onPlayMovie = { fromStart -> viewModel.startPlayback(detailItem, forceFromStart = fromStart) },
            onPlayEpisode = { ep, all -> viewModel.startPlayback(detailItem, ep, all) },
            onToggleFavorite = { viewModel.toggleFavorite(detailItem) }
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        val useRail = maxWidth >= 600.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
            Box(modifier = contentMod) {
                when (currentTab) {
                    CineWaveTab.HOME -> HomeScreen(
                        catalog = publishedCatalog,
                        collections = publishedCollections,
                        recommended = recommended,
                        continueWatching = continueWatching,
                        favoriteIds = favoriteIds,
                        isLoading = catalogState is UiState.Loading,
                        isAdmin = isAdmin,
                        onWatchClick = { viewModel.startPlayback(it) },
                        onResumeClick = { viewModel.resumeFromHistory(it) },
                        onItemClick = { viewModel.openDetail(it.id) },
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onSearchNavigate = { currentTabName = CineWaveTab.SEARCH.name },
                        onGenreNavigate = { genre ->
                            viewModel.toggleGenreFilter(genre)
                            currentTabName = CineWaveTab.SEARCH.name
                        },
                        onAdminNavigate = { currentTabName = CineWaveTab.ADMIN.name }
                    )
                    CineWaveTab.SEARCH -> SearchScreen(
                        query = searchQuery,
                        selectedGenre = selectedGenreFilter,
                        selectedType = selectedTypeFilter,
                        favoriteIds = favoriteIds,
                        results = filteredCatalog,
                        onQueryChange = viewModel::updateSearchQuery,
                        onGenreToggle = viewModel::toggleGenreFilter,
                        onTypeSelect = viewModel::selectTypeFilter,
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onItemClick = { viewModel.openDetail(it.id) }
                    )
                    CineWaveTab.FAVORITES -> FavoritesHistoryScreen(
                        favorites = favorites,
                        history = history,
                        catalog = catalogItems,
                        favoriteIds = favoriteIds,
                        initialTab = listInitialTab,
                        onItemClick = { favItem ->
                            if (catalogItems.any { it.id == favItem.id }) {
                                viewModel.openDetail(favItem.id)
                            } else {
                                viewModel.showToast("Ce titre n'est plus disponible dans le catalogue.")
                            }
                        },
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onResumeHistory = { viewModel.resumeFromHistory(it) },
                        onDeleteHistory = { viewModel.deleteHistoryEntry(it) },
                        onClearHistory = { viewModel.clearAllHistory() },
                        onBrowseExplore = { currentTabName = CineWaveTab.SEARCH.name }
                    )
                    CineWaveTab.PROFILE -> ProfileScreen(
                        profile = userProfile,
                        userEmail = viewModel.userEmail,
                        favoritesCount = favorites.size,
                        historyCount = history.size,
                        isAdmin = isAdmin,
                        onSaveProfile = viewModel::saveProfile,
                        onOpenAdmin = { currentTabName = CineWaveTab.ADMIN.name },
                        onSignOut = {
                            signOutUser(credentialManager, scope) {
                                onSignedOut()
                            }
                        }
                    )
                    CineWaveTab.ADMIN -> if (isAdmin) {
                        AdminScreen(
                            currentUserId = viewModel.currentUserId,
                            catalog = catalogItems,
                            collections = mediaCollections,
                            users = adminUsers,
                            watchStats = adminWatchStats,
                            observeEpisodes = viewModel::observeSeriesEpisodesForAdmin,
                            onSaveItem = viewModel::saveCatalogItem,
                            onDeleteItem = viewModel::deleteCatalogItem,
                            onTogglePublished = viewModel::toggleCatalogItemPublished,
                            onSaveEpisode = viewModel::saveEpisode,
                            onDeleteEpisode = viewModel::deleteEpisode,
                            onSaveCollection = viewModel::saveCollection,
                            onDeleteCollection = viewModel::deleteCollection,
                            onToggleCollectionPublished = viewModel::toggleCollectionPublished,
                            onPreviewSource = { title, src -> viewModel.startPreviewPlayback(title, src) },
                            onToggleUserActive = viewModel::toggleUserActive,
                            onToggleUserRole = viewModel::toggleUserRole
                        )
                    } else {
                        currentTabName = CineWaveTab.HOME.name
                    }
                }
            }
        }

        Scaffold(
            containerColor = PureBlack,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            },
            bottomBar = {
                if (!useRail) {
                    CineWaveBottomNavBar(
                        currentTab = currentTab,
                        onSelectTab = { tab ->
                            if (tab == CineWaveTab.FAVORITES) listInitialTab = 0
                            currentTabName = tab.name
                        },
                        onCenterMenuClick = { showQuickMenu = true }
                    )
                }
            }
        ) { innerPadding ->
            if (useRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = NavBarBlack,
                        contentColor = Color.White,
                        header = {
                            CineWaveBrandLogo(
                                compact = true,
                                iconSize = 34.dp,
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .padding(top = 12.dp)
                            )
                            Spacer(Modifier.height(16.dp))
                        },
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        railTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTabName = tab.name },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = OnCineOrange,
                                    selectedTextColor = CineOrange,
                                    indicatorColor = CineOrange,
                                    unselectedIconColor = Color.White,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                    mainContent(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    )
                }
            } else {
                mainContent(
                    Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                )
            }
        }
    }

    // Quick Categories & Admin Menu Sheet (opened by center orange grid button)
    if (showQuickMenu) {
        ModalBottomSheet(
            onDismissRequest = { showQuickMenu = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CardDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Catégories", style = MaterialTheme.typography.titleLarge, color = Color.White)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CineWaveGenres.ALL.forEach { genre ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF242424),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    showQuickMenu = false
                                    viewModel.toggleGenreFilter(genre)
                                    currentTabName = CineWaveTab.SEARCH.name
                                }
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = OutlineSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF202020))
                        .clickable {
                            showQuickMenu = false
                            listInitialTab = 1
                            currentTabName = CineWaveTab.FAVORITES.name
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = CineOrange)
                    Spacer(Modifier.width(12.dp))
                    Text("Historique de lecture", style = MaterialTheme.typography.titleSmall, color = Color.White)
                }
                if (isAdmin) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CineOrange.copy(alpha = 0.16f))
                            .border(1.dp, CineOrange.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .clickable {
                                showQuickMenu = false
                                currentTabName = CineWaveTab.ADMIN.name
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = CineOrange)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Espace Administrateur", style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text("Catalogue, séries, sources, utilisateurs & stats", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

/**
 * Exact 5-slot bottom navigation bar matching reference design:
 * Accueil | Explorer | [Orange rounded square 3x3 grid] | Ma liste | Profil
 */
@Composable
private fun CineWaveBottomNavBar(
    currentTab: CineWaveTab,
    onSelectTab: (CineWaveTab) -> Unit,
    onCenterMenuClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(NavBarBlack)
    ) {
        HorizontalDivider(color = Color(0xFF1E1E1E), thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(66.dp)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavSlot(CineWaveTab.HOME, currentTab == CineWaveTab.HOME) { onSelectTab(CineWaveTab.HOME) }
            BottomNavSlot(CineWaveTab.SEARCH, currentTab == CineWaveTab.SEARCH) { onSelectTab(CineWaveTab.SEARCH) }

            // Signature center orange rounded square grid button
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFFF8C1A), CineOrange, CineOrangeDark)
                        )
                    )
                    .clickable(onClick = onCenterMenuClick)
                    .testTag("nav_center_menu"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = "Catégories et menu",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }

            BottomNavSlot(CineWaveTab.FAVORITES, currentTab == CineWaveTab.FAVORITES) { onSelectTab(CineWaveTab.FAVORITES) }
            BottomNavSlot(CineWaveTab.PROFILE, currentTab == CineWaveTab.PROFILE) { onSelectTab(CineWaveTab.PROFILE) }
        }
    }
}

@Composable
private fun BottomNavSlot(
    tab: CineWaveTab,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("nav_${tab.route}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.label,
            tint = if (selected) CineOrange else Color(0xFFD0D0D0),
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) CineOrange else Color(0xFFD0D0D0),
            maxLines = 1
        )
    }
}
