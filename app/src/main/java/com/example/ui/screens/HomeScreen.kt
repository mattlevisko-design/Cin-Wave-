package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogItem
import com.example.data.model.CineWaveGenres
import com.example.data.model.HistoryEntry
import com.example.data.model.MediaCollection
import com.example.data.model.MediaType
import com.example.ui.components.CineWaveBrandLogo
import com.example.ui.components.ContinueWatchingCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HeroCarouselBanner
import com.example.ui.components.PosterCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CineOrange
import com.example.ui.theme.OnCineOrange
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    catalog: List<CatalogItem>,
    collections: List<MediaCollection>,
    recommended: List<CatalogItem>,
    continueWatching: List<HistoryEntry>,
    favoriteIds: Set<String>,
    isLoading: Boolean,
    isAdmin: Boolean,
    onWatchClick: (CatalogItem) -> Unit,
    onResumeClick: (HistoryEntry) -> Unit,
    onItemClick: (CatalogItem) -> Unit,
    onToggleFavorite: (CatalogItem) -> Unit,
    onSearchNavigate: () -> Unit,
    onGenreNavigate: (String) -> Unit,
    onAdminNavigate: () -> Unit
) {
    val heroSlides = remember(catalog) {
        val featured = catalog.filter { it.featured }
        val rest = catalog.filterNot { it.featured }
        (featured + rest).take(3)
    }
    val moviesHere = remember(catalog) {
        catalog.filter { it.parsedType == MediaType.MOVIE }.ifEmpty { catalog }
    }
    val discoverSeries = remember(catalog) {
        catalog.filter { it.parsedType == MediaType.SERIES }
    }
    val toDiscover = remember(recommended, catalog) {
        recommended.ifEmpty { catalog }.take(10)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        // Consistent top header bar (matches reference design)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PureBlack)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CineWaveBrandLogo(iconSize = 30.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isAdmin) {
                    IconButton(
                        onClick = onAdminNavigate,
                        modifier = Modifier.testTag("home_admin_shortcut")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = "Espace Administrateur",
                            tint = CineOrange,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onSearchNavigate,
                    modifier = Modifier.testTag("home_search_shortcut")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Rechercher",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        if (isLoading && catalog.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CineOrange)
            }
        } else if (catalog.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStatePanel(
                    icon = Icons.Rounded.VideoLibrary,
                    title = if (isAdmin) "Votre catalogue est vide" else "Catalogue bientôt disponible",
                    subtitle = if (isAdmin) {
                        "Ajoutez vos propres films et séries directement depuis votre galerie dans l'espace administrateur."
                    } else {
                        "Les films et séries ajoutés par l'administrateur apparaîtront ici."
                    },
                    actionLabel = if (isAdmin) "Ajouter depuis ma galerie" else null,
                    onAction = if (isAdmin) onAdminNavigate else null
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_lazy_column"),
                contentPadding = PaddingValues(top = 4.dp, bottom = 100.dp)
            ) {
                // Hero Spotlight Carousel with 3 dots
                if (heroSlides.isNotEmpty()) {
                    item(key = "hero_carousel") {
                        HeroCarouselBanner(
                            items = heroSlides,
                            favoriteIds = favoriteIds,
                            onWatchClick = onWatchClick,
                            onToggleFavorite = onToggleFavorite,
                            onDetailsClick = onItemClick
                        )
                    }
                }

                // Continuer à regarder (if any active progress)
                if (continueWatching.isNotEmpty()) {
                    item(key = "continue_watching") {
                        Spacer(Modifier.height(18.dp))
                        SectionHeader(title = "Continuer à regarder", actionLabel = null)
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(continueWatching, key = { "cw_${it.id}" }) { entry ->
                                ContinueWatchingCard(
                                    entry = entry,
                                    onResumeClick = { onResumeClick(entry) }
                                )
                            }
                        }
                    }
                }

                // Section 1: Films complets à regarder ici
                if (moviesHere.isNotEmpty()) {
                    item(key = "movies_here") {
                        Spacer(Modifier.height(18.dp))
                        SectionHeader(
                            title = "Films complets à regarder ici",
                            actionLabel = "Tout voir",
                            onActionClick = onSearchNavigate
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(moviesHere, key = { "mh_${it.id}" }) { item ->
                                PosterCard(
                                    item = item,
                                    isFavorite = favoriteIds.contains(item.id),
                                    subtitleOverride = "${item.releaseYear} • Film complet libre",
                                    onToggleFavorite = { onToggleFavorite(item) },
                                    onClick = { onItemClick(item) }
                                )
                            }
                        }
                    }
                }

                // Section 2: À découvrir
                if (toDiscover.isNotEmpty()) {
                    item(key = "discover") {
                        Spacer(Modifier.height(22.dp))
                        SectionHeader(
                            title = "À découvrir",
                            actionLabel = "Tout voir",
                            onActionClick = onSearchNavigate
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(toDiscover, key = { "disc_${it.id}" }) { item ->
                                PosterCard(
                                    item = item,
                                    isFavorite = favoriteIds.contains(item.id),
                                    onToggleFavorite = { onToggleFavorite(item) },
                                    onClick = { onItemClick(item) }
                                )
                            }
                        }
                    }
                }

                // Editorial Firestore collections (/collections)
                collections.forEach { col ->
                    val colItems = col.mediaIds.mapNotNull { id -> catalog.firstOrNull { it.id == id } }
                    if (colItems.isNotEmpty()) {
                        item(key = "collection_${col.id}") {
                            Spacer(Modifier.height(22.dp))
                            SectionHeader(
                                title = col.title,
                                actionLabel = "Tout voir",
                                onActionClick = onSearchNavigate
                            )
                            Spacer(Modifier.height(10.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(colItems, key = { "col_${col.id}_${it.id}" }) { item ->
                                    PosterCard(
                                        item = item,
                                        isFavorite = favoriteIds.contains(item.id),
                                        onToggleFavorite = { onToggleFavorite(item) },
                                        onClick = { onItemClick(item) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 3: Séries à découvrir
                if (discoverSeries.isNotEmpty()) {
                    item(key = "series_discover") {
                        Spacer(Modifier.height(22.dp))
                        SectionHeader(
                            title = "Séries à découvrir",
                            actionLabel = "Tout voir",
                            onActionClick = onSearchNavigate
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(discoverSeries, key = { "ser_${it.id}" }) { item ->
                                PosterCard(
                                    item = item,
                                    isFavorite = favoriteIds.contains(item.id),
                                    onToggleFavorite = { onToggleFavorite(item) },
                                    onClick = { onItemClick(item) }
                                )
                            }
                        }
                    }
                }

                // Genre rows (Action, Romance, Comédie, Horreur, Animation, Science-fiction, Drame)
                CineWaveGenres.ALL.forEach { genre ->
                    val genreItems = catalog.filter { it.genres.any { g -> g.equals(genre, ignoreCase = true) } }
                    if (genreItems.isNotEmpty()) {
                        item(key = "genre_$genre") {
                            Spacer(Modifier.height(22.dp))
                            SectionHeader(
                                title = genre,
                                actionLabel = "Tout voir",
                                onActionClick = { onGenreNavigate(genre) }
                            )
                            Spacer(Modifier.height(10.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(genreItems, key = { "${genre}_${it.id}" }) { item ->
                                    PosterCard(
                                        item = item,
                                        isFavorite = favoriteIds.contains(item.id),
                                        onToggleFavorite = { onToggleFavorite(item) },
                                        onClick = { onItemClick(item) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
