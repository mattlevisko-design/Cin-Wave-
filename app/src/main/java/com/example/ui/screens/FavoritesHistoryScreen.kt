package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CatalogItem
import com.example.data.model.FavoriteItem
import com.example.data.model.HistoryEntry
import com.example.ui.components.CineWaveBrandLogo
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PosterArtwork
import com.example.ui.components.PosterCard
import com.example.ui.theme.CardDark
import com.example.ui.theme.CineOrange
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WaveCrimson

@Composable
fun FavoritesHistoryScreen(
    favorites: List<FavoriteItem>,
    history: List<HistoryEntry>,
    catalog: List<CatalogItem>,
    favoriteIds: Set<String>,
    initialTab: Int = 0,
    onItemClick: (CatalogItem) -> Unit,
    onToggleFavorite: (CatalogItem) -> Unit,
    onResumeHistory: (HistoryEntry) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onBrowseExplore: () -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        // Consistent top header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CineWaveBrandLogo(iconSize = 30.dp)
            IconButton(onClick = onBrowseExplore) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Rechercher",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = if (selectedTab == 0) "Ma liste" else "Historique",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 26.sp
                    ),
                    color = Color.White
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (selectedTab == 0) "Vos prochaines séances, réunies ici." else "Reprenez là où vous vous êtes arrêté.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            if (selectedTab == 1 && history.isNotEmpty()) {
                TextButton(onClick = onClearHistory, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = CineOrange, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Effacer", color = CineOrange)
                }
            }
        }

        // Only show subtle history toggle chip when history exists or viewing history
        if (history.isNotEmpty() || selectedTab == 1) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ListModePill("Ma liste (${favorites.size})", selectedTab == 0) { selectedTab = 0 }
                ListModePill("Historique (${history.size})", selectedTab == 1) { selectedTab = 1 }
            }
        }

        if (selectedTab == 0) {
            val resolvedFavorites = remember(favorites, catalog) {
                favorites.map { fav ->
                    catalog.firstOrNull { it.id == fav.mediaId } ?: CatalogItem(
                        id = fav.mediaId,
                        title = fav.title,
                        mediaType = fav.mediaType,
                        posterUrl = fav.posterUrl,
                        genres = fav.genres,
                        releaseYear = fav.releaseYear,
                        rating = fav.rating
                    )
                }
            }
            if (resolvedFavorites.isEmpty()) {
                // Exact mockup empty state: centered orange heart outline + "Ajoutez un film depuis sa fiche."
                EmptyStatePanel(
                    icon = Icons.Outlined.FavoriteBorder,
                    title = "",
                    subtitle = "Ajoutez un film depuis sa fiche.",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 108.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(resolvedFavorites, key = { it.id }) { item ->
                        PosterCard(
                            item = item,
                            isFavorite = favoriteIds.contains(item.id),
                            onToggleFavorite = { onToggleFavorite(item) },
                            onClick = { onItemClick(item) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            if (history.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Rounded.History,
                    title = "Aucun historique",
                    subtitle = "Les films et épisodes regardés apparaîtront ici.",
                    actionLabel = "Explorer",
                    onAction = onBrowseExplore,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(history, key = { it.id }) { entry ->
                        HistoryRowCard(
                            entry = entry,
                            onResume = { onResumeHistory(entry) },
                            onDelete = { onDeleteHistory(entry.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) CineOrange else Color(0xFF222222))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color(0xFF111111) else Color(0xFFE0E0E0)
        )
    }
}

@Composable
private fun HistoryRowCard(
    entry: HistoryEntry,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardDark)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(12.dp))
            .clickable(onClick = onResume)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(104.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(10.dp))
        ) {
            PosterArtwork(
                url = entry.posterUrl,
                contentDescription = entry.title,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Reprendre", tint = Color.White, modifier = Modifier.size(28.dp))
            }
            LinearProgressIndicator(
                progress = { entry.progressFraction },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp),
                color = if (entry.completed) SuccessEmerald else CineOrange,
                trackColor = Color.White.copy(alpha = 0.2f)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!entry.subtitle.isNullOrBlank()) {
                Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = CineOrange,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (entry.completed) "Terminé" else "En cours · ${entry.remainingMinutes} min restantes",
                style = MaterialTheme.typography.bodySmall,
                color = if (entry.completed) SuccessEmerald else TextMuted
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = TextSecondary)
        }
    }
}
