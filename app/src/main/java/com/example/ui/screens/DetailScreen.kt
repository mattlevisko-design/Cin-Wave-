package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogItem
import com.example.data.model.Episode
import com.example.data.model.HistoryEntry
import com.example.data.model.MediaType
import com.example.ui.components.PosterArtwork
import com.example.ui.components.SectionHeader
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.WaveCrimson
import com.example.ui.theme.WaveCyan
import java.util.Locale

@Composable
fun DetailScreen(
    item: CatalogItem,
    episodes: List<Episode>,
    history: List<HistoryEntry>,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onPlayMovie: (forceFromStart: Boolean) -> Unit,
    onPlayEpisode: (Episode, List<Episode>) -> Unit,
    onToggleFavorite: () -> Unit
) {
    BackHandler(onBack = onBack)

    val seasons = remember(episodes) {
        episodes.map { it.seasonNumber }.distinct().sorted()
    }
    val latestSeriesHistory = remember(history, item.id, episodes) {
        if (item.parsedType == MediaType.SERIES && episodes.isNotEmpty()) {
            history.firstOrNull { entry ->
                entry.mediaId == item.id &&
                    !entry.episodeId.isNullOrBlank() &&
                    !entry.completed &&
                    episodes.any { it.id == entry.episodeId }
            }
        } else null
    }
    val resumeEpisode = remember(episodes, latestSeriesHistory) {
        latestSeriesHistory?.let { entry -> episodes.firstOrNull { it.id == entry.episodeId } }
            ?: episodes.firstOrNull()
    }
    var selectedSeason by remember(item.id, seasons) {
        val preferredSeason = resumeEpisode?.seasonNumber?.takeIf { it in seasons }
            ?: seasons.firstOrNull()
            ?: 1L
        mutableLongStateOf(preferredSeason)
    }
    val seasonEpisodes = remember(episodes, selectedSeason) {
        episodes.filter { it.seasonNumber == selectedSeason }
    }
    val movieProgress = remember(history, item.id, item.parsedType) {
        if (item.parsedType == MediaType.MOVIE) {
            history.firstOrNull { it.mediaId == item.id && it.episodeId == null }
        } else null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 48.dp)
        ) {
            item(key = "header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                ) {
                    PosterArtwork(
                        url = item.backdropUrl.ifBlank { item.posterUrl },
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to VoidObsidian.copy(alpha = 0.6f),
                                    0.45f to Color.Transparent,
                                    1.0f to VoidObsidian
                                )
                            )
                    )
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(8.dp)
                            .background(VoidObsidian.copy(alpha = 0.6f), CircleShape)
                            .testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour", tint = Color.White)
                    }
                }
            }

            item(key = "meta") {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (item.parsedType == MediaType.SERIES) WaveCyan else WaveCrimson
                        ) {
                            Text(
                                text = item.parsedType.labelFr.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = VoidObsidian,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(item.releaseYear.toString(), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Text("·", color = TextMuted)
                        Text(item.formattedDuration, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Text("·", color = TextMuted)
                        Text(item.ageRating, style = MaterialTheme.typography.labelMedium, color = WaveCyan)
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(item.title, style = MaterialTheme.typography.displayMedium, color = Color.White)
                    Spacer(Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                String.format(Locale.US, "%.1f / 10", item.rating),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${item.viewCount} vues", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        }
                        Text(item.language, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (item.parsedType == MediaType.SERIES && resumeEpisode != null) {
                                    onPlayEpisode(resumeEpisode, episodes)
                                } else {
                                    onPlayMovie(false)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WaveCrimson,
                                contentColor = VoidObsidian
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("detail_play_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    movieProgress != null && !movieProgress.completed && movieProgress.positionMs > 0L ->
                                        "Reprendre (${movieProgress.remainingMinutes} min)"
                                    latestSeriesHistory != null && resumeEpisode != null ->
                                        "Reprendre ${resumeEpisode.codeLabel}"
                                    item.parsedType == MediaType.SERIES && resumeEpisode != null ->
                                        "Lire ${resumeEpisode.codeLabel}"
                                    else -> "Regarder"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        OutlinedButton(
                            onClick = onToggleFavorite,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = GlassSurface,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("detail_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.BookmarkAdded else Icons.Outlined.BookmarkAdd,
                                contentDescription = if (isFavorite) "Retirer de ma liste" else "Ajouter à ma liste",
                                tint = if (isFavorite) WaveCyan else Color.White
                            )
                        }
                    }

                    if (movieProgress != null && movieProgress.progressFraction > 0f && !movieProgress.completed) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { movieProgress.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = WaveCrimson,
                            trackColor = GlassSurface
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = item.synopsis.ifBlank { "Aucun synopsis renseigné." },
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )

                    Spacer(Modifier.height(14.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(item.genres) { genre ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ElevatedCard
                            ) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WaveCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (item.director.isNotBlank() || item.cast.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        if (item.director.isNotBlank()) {
                            Text(
                                text = "Réalisation : ${item.director}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        if (item.cast.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Avec : ${item.cast.joinToString(", ")}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        }
                    }

                    // Configured Video Sources Info
                    if (item.videoSources.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElevatedCard,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Hd, contentDescription = null, tint = WaveCyan)
                                Column {
                                    Text(
                                        "${item.videoSources.size} source(s) vidéo disponible(s)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White
                                    )
                                    Text(
                                        item.videoSources.joinToString(" · ") { "${it.format} (${it.quality})" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Series Seasons & Episodes Selector
            if (item.parsedType == MediaType.SERIES) {
                item(key = "episodes_header") {
                    Spacer(Modifier.height(24.dp))
                    SectionHeader(title = "Épisodes", accentColor = WaveCyan)
                    Spacer(Modifier.height(10.dp))
                    if (seasons.size > 1) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(seasons) { s ->
                                FilterChip(
                                    selected = selectedSeason == s,
                                    onClick = { selectedSeason = s },
                                    label = { Text("Saison $s") },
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
                        Spacer(Modifier.height(8.dp))
                    }
                }

                if (seasonEpisodes.isEmpty()) {
                    item(key = "no_episodes") {
                        Text(
                            text = "Aucun épisode ajouté pour cette saison. Les administrateurs peuvent en ajouter depuis l'espace Admin.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                } else {
                    items(seasonEpisodes, key = { it.id }) { ep ->
                        val epHistory = history.firstOrNull { it.mediaId == item.id && it.episodeId == ep.id }
                        EpisodeRowCard(
                            episode = ep,
                            fallbackPoster = item.backdropUrl.ifBlank { item.posterUrl },
                            progress = epHistory?.progressFraction ?: 0f,
                            onClick = { onPlayEpisode(ep, episodes) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRowCard(
    episode: Episode,
    fallbackPoster: String,
    progress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ElevatedCard)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(116.dp)
                .height(68.dp)
                .clip(RoundedCornerShape(10.dp))
        ) {
            PosterArtwork(
                url = episode.thumbnailUrl.ifBlank { fallbackPoster },
                contentDescription = episode.title,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(VoidObsidian.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Lire", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            if (progress > 0f) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp),
                    color = WaveCrimson,
                    trackColor = Color.White.copy(alpha = 0.2f)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = episode.codeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = WaveCyan,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${episode.durationMinutes} min",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = episode.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = episode.description.ifBlank { "Aucune description disponible." },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
