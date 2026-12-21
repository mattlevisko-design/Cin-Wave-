package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CatalogItem
import com.example.data.model.CineWaveGenres
import com.example.data.model.MediaType
import com.example.ui.components.CineWaveBrandLogo
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PosterCard
import com.example.ui.theme.ChipDark
import com.example.ui.theme.CineOrange
import com.example.ui.theme.OnCineOrange
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun SearchScreen(
    query: String,
    selectedGenre: String?,
    selectedType: MediaType?,
    favoriteIds: Set<String>,
    results: List<CatalogItem>,
    onQueryChange: (String) -> Unit,
    onGenreToggle: (String?) -> Unit,
    onTypeSelect: (MediaType?) -> Unit,
    onToggleFavorite: (CatalogItem) -> Unit,
    onItemClick: (CatalogItem) -> Unit
) {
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
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "Explorer",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp
                ),
                color = Color.White
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Trouvez votre prochain coup de cœur.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Titre, genre...", color = TextMuted) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = CineOrange)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Effacer", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF1F1F1F),
                    unfocusedContainerColor = Color(0xFF1C1C1C),
                    focusedBorderColor = CineOrange,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_input")
            )
        }

        // Combined single-row filter pills matching mockup ("Tout", "Films", "Séries", "Action", "Science-fiction", ...)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                val selected = selectedType == null && selectedGenre == null
                ExploreChipPill(
                    label = "Tout",
                    selected = selected,
                    onClick = {
                        onTypeSelect(null)
                        onGenreToggle(null)
                    }
                )
            }
            item {
                ExploreChipPill(
                    label = "Films",
                    selected = selectedType == MediaType.MOVIE,
                    onClick = {
                        onTypeSelect(if (selectedType == MediaType.MOVIE) null else MediaType.MOVIE)
                    }
                )
            }
            item {
                ExploreChipPill(
                    label = "Séries",
                    selected = selectedType == MediaType.SERIES,
                    onClick = {
                        onTypeSelect(if (selectedType == MediaType.SERIES) null else MediaType.SERIES)
                    }
                )
            }
            items(CineWaveGenres.ALL) { genre ->
                val selected = selectedGenre == genre
                ExploreChipPill(
                    label = genre,
                    selected = selected,
                    onClick = { onGenreToggle(genre) }
                )
            }
        }

        if (results.isEmpty()) {
            val hasFilters = query.isNotBlank() || selectedGenre != null || selectedType != null
            EmptyStatePanel(
                icon = Icons.Rounded.MovieFilter,
                title = if (hasFilters) "Aucun résultat" else "Catalogue vide",
                subtitle = if (hasFilters) {
                    "Essayez un autre mot-clé ou réinitialisez vos filtres."
                } else {
                    "Aucun film ni série disponible pour le moment."
                },
                actionLabel = if (hasFilters) "Réinitialiser" else null,
                onAction = if (hasFilters) {
                    {
                        onQueryChange("")
                        onGenreToggle(null)
                        onTypeSelect(null)
                    }
                } else null,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 108.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("search_results_grid")
            ) {
                items(results, key = { it.id }) { item ->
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
    }
}

@Composable
private fun ExploreChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) CineOrange else ChipDark)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) OnCineOrange else Color(0xFFE0E0E0)
        )
    }
}
