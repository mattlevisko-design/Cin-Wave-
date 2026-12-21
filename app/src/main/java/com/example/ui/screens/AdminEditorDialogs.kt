package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogItem
import com.example.data.model.CineWaveGenres
import com.example.data.model.Episode
import com.example.data.model.MediaType
import com.example.data.model.VideoQuality
import com.example.data.model.VideoSource
import com.example.data.model.VideoSourceType
import com.example.data.video.GalleryMediaHelper
import com.example.data.video.ImportedGalleryVideo
import com.example.data.video.VideoSourceResolver
import com.example.ui.components.PosterArtwork
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.WaveCrimson
import com.example.ui.theme.WaveCyan
import kotlinx.coroutines.launch

private val BUNDLED_POSTERS = listOf(
    "drawable://img_hero_nebula" to "Nébula",
    "drawable://img_poster_action" to "Cyber",
    "drawable://img_poster_romance" to "Paris",
    "drawable://img_poster_horror" to "Phare"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaEditorDialog(
    initial: CatalogItem?,
    initialMediaType: MediaType? = null,
    preloadedVideo: ImportedGalleryVideo? = null,
    onDismiss: () -> Unit,
    onPreviewSource: (String, VideoSource) -> Unit,
    onSave: (CatalogItem) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val defaultPoster = "drawable://img_hero_nebula"
    var title by remember {
        mutableStateOf(initial?.title?.ifBlank { preloadedVideo?.suggestedTitle.orEmpty() } ?: preloadedVideo?.suggestedTitle.orEmpty())
    }
    var mediaType by remember {
        mutableStateOf(initial?.parsedType ?: initialMediaType ?: MediaType.MOVIE)
    }
    var synopsis by remember { mutableStateOf(initial?.synopsis.orEmpty()) }
    var yearStr by remember { mutableStateOf((initial?.releaseYear ?: 2025L).toString()) }
    var durationStr by remember {
        mutableStateOf((initial?.durationMinutes ?: preloadedVideo?.durationMinutes ?: 90L).toString())
    }
    var ratingStr by remember { mutableStateOf((initial?.rating ?: 8.0).toString()) }
    var ageRating by remember { mutableStateOf(initial?.ageRating ?: "12+") }
    var director by remember { mutableStateOf(initial?.director.orEmpty()) }
    var posterUrl by remember {
        mutableStateOf(
            initial?.posterUrl?.takeIf { it.isNotBlank() }
                ?: preloadedVideo?.thumbnailPath
                ?: defaultPoster
        )
    }
    var featured by remember { mutableStateOf(initial?.featured ?: false) }
    var trending by remember { mutableStateOf(initial?.trending ?: true) }
    var published by remember { mutableStateOf(initial?.published ?: true) }
    val selectedGenres = remember {
        mutableStateListOf<String>().apply {
            addAll(initial?.genres?.ifEmpty { listOf(CineWaveGenres.ACTION) } ?: listOf(CineWaveGenres.ACTION))
        }
    }
    val sources = remember {
        mutableStateListOf<VideoSource>().apply {
            addAll(initial?.videoSources.orEmpty())
            if (preloadedVideo != null && none { it.url == preloadedVideo.source.url }) {
                add(preloadedVideo.source.copy(primary = isEmpty()))
            }
        }
    }

    var newSourceLabel by remember { mutableStateOf("") }
    var newSourceUrl by remember { mutableStateOf("") }
    var newSourceType by remember { mutableStateOf(VideoSourceType.DIRECT_URL) }
    var newSourceQuality by remember { mutableStateOf(VideoQuality.AUTO) }
    var isImportingVideo by remember { mutableStateOf(false) }
    var sourceFeedback by remember {
        mutableStateOf<Pair<Boolean, String>?>(
            if (preloadedVideo != null) {
                true to "Vidéo importée depuis la galerie (${preloadedVideo.formatLabel} · ${preloadedVideo.durationMinutes} min · ${preloadedVideo.qualityCode})."
            } else null
        )
    }

    fun handleImportedUri(uri: android.net.Uri, originLabel: String) {
        isImportingVideo = true
        sourceFeedback = null
        scope.launch {
            val imported = GalleryMediaHelper.extractVideoMetadata(
                context = context,
                uri = uri,
                defaultLabel = originLabel
            )
            isImportingVideo = false
            val src = imported.source.copy(primary = sources.isEmpty())
            sources.add(src)
            if (title.isBlank() && imported.suggestedTitle.isNotBlank()) {
                title = imported.suggestedTitle
            }
            if ((durationStr.isBlank() || durationStr == "90") && imported.durationMinutes > 0L) {
                durationStr = imported.durationMinutes.toString()
            }
            if (posterUrl == defaultPoster && imported.thumbnailPath != null) {
                posterUrl = imported.thumbnailPath
            }
            sourceFeedback = true to "Vidéo ajoutée (${imported.formatLabel} · ${imported.durationMinutes} min · ${imported.qualityCode})."
        }
    }

    // Zero-permission Android Photo Picker for poster image
    val posterPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            GalleryMediaHelper.tryTakePersistableReadPermission(context, uri)
            posterUrl = uri.toString()
        }
    }

    // Zero-permission Android Photo Picker for gallery videos (films / séries)
    val galleryVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handleImportedUri(uri, "Galerie")
        }
    }

    // Zero-permission SAF OpenDocument for external file folders
    val videoFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            handleImportedUri(uri, "Fichier local")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedCard,
        title = {
            Text(
                when {
                    initial != null -> "Modifier : ${initial.title}"
                    preloadedVideo != null -> "Importer depuis la galerie"
                    else -> "Ajouter un titre"
                },
                color = Color.White
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Type toggle (Film / Série)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MediaType.entries.forEach { t ->
                        FilterChip(
                            selected = mediaType == t,
                            onClick = { mediaType = t },
                            label = { Text(t.labelFr, fontWeight = if (mediaType == t) FontWeight.Bold else FontWeight.Normal) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WaveCrimson,
                                selectedLabelColor = VoidObsidian
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titre *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = synopsis,
                    onValueChange = { synopsis = it },
                    label = { Text("Synopsis") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = yearStr,
                        onValueChange = { yearStr = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Année") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationStr,
                        onValueChange = { durationStr = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ratingStr,
                        onValueChange = { ratingStr = it.take(4) },
                        label = { Text("Note") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = director,
                        onValueChange = { director = it },
                        label = { Text("Réalisateur") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ageRating,
                        onValueChange = { ageRating = it.take(8) },
                        label = { Text("Âge") },
                        singleLine = true,
                        modifier = Modifier.width(82.dp)
                    )
                }

                // Genres
                Text("Genres (1 à 5)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CineWaveGenres.ALL.forEach { g ->
                        val active = g in selectedGenres
                        FilterChip(
                            selected = active,
                            onClick = {
                                if (active && selectedGenres.size > 1) selectedGenres.remove(g)
                                else if (!active && selectedGenres.size < 5) selectedGenres.add(g)
                            },
                            label = { Text(g) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WaveCyan,
                                selectedLabelColor = VoidObsidian
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                // Poster Picker with live preview
                Text("Affiche", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PosterArtwork(
                        url = posterUrl,
                        contentDescription = "Aperçu de l'affiche",
                        modifier = Modifier
                            .size(width = 56.dp, height = 78.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, OutlineSubtle, RoundedCornerShape(8.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                posterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GlassSurface,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("editor_pick_poster_gallery")
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = WaveCrimson, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Affiche depuis la galerie", maxLines = 1)
                        }
                    }
                }
                OutlinedTextField(
                    value = posterUrl,
                    onValueChange = { posterUrl = it },
                    label = { Text("URL affiche ou drawable") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BUNDLED_POSTERS.forEach { (res, label) ->
                        FilterChip(
                            selected = posterUrl == res,
                            onClick = { posterUrl = res },
                            label = { Text(label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                // Flags
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Publié (visible)", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = published, onCheckedChange = { published = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Tendance", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = trending, onCheckedChange = { trending = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("À la une (bannière)", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = featured, onCheckedChange = { featured = it })
                }

                // Multi-source Video Manager
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GlassSurface.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Sources vidéo (${sources.size})", style = MaterialTheme.typography.titleSmall, color = WaveCyan)

                        // Quick import from Android Gallery (VideoOnly) or File Browser
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    galleryVideoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                enabled = !isImportingVideo,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WaveCrimson,
                                    contentColor = VoidObsidian
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("editor_pick_video_gallery")
                            ) {
                                if (isImportingVideo) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = VoidObsidian,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Galerie", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { videoFilePicker.launch(arrayOf("video/*")) },
                                enabled = !isImportingVideo,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("editor_pick_video_file")
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Fichiers", maxLines = 1)
                            }
                        }

                        Text(
                            "Les vidéos importées depuis la galerie se lisent immédiatement sur cet appareil. Ajoutez aussi un lien HTTPS, Drive, Dropbox ou HLS pour la diffusion multi-appareils.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )

                        sources.forEachIndexed { idx, src ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(VoidObsidian.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(src.label, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
                                    Text("${src.format} · ${src.quality}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                }
                                IconButton(onClick = { onPreviewSource(title.ifBlank { "Aperçu vidéo" }, src) }) {
                                    Icon(Icons.Rounded.PlayCircleOutline, contentDescription = "Aperçu", tint = WaveCyan)
                                }
                                IconButton(onClick = { sources.removeAt(idx) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Retirer", tint = WaveCrimson)
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(
                                VideoSourceType.DIRECT_URL to "MP4/MKV",
                                VideoSourceType.HLS_STREAM to "HLS",
                                VideoSourceType.DASH_STREAM to "DASH",
                                VideoSourceType.GOOGLE_DRIVE to "Drive",
                                VideoSourceType.DROPBOX to "Dropbox",
                                VideoSourceType.ARCHIVE_ORG to "Archive"
                            ).forEach { (type, short) ->
                                FilterChip(
                                    selected = newSourceType == type,
                                    onClick = { newSourceType = type },
                                    label = { Text(short) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = newSourceLabel,
                            onValueChange = { newSourceLabel = it },
                            label = { Text("Nom de la source") },
                            placeholder = { Text("Ex: Serveur Principal HD") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newSourceUrl,
                            onValueChange = {
                                newSourceUrl = it
                                sourceFeedback = null
                            },
                            label = { Text("Lien vidéo ou partage") },
                            placeholder = { Text(newSourceType.hintFr) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (sourceFeedback != null) {
                            val (ok, msg) = sourceFeedback!!
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ok) SuccessEmerald else WaveCrimson
                            )
                        }

                        Button(
                            onClick = {
                                val check = VideoSourceResolver.validate(newSourceUrl, newSourceType)
                                sourceFeedback = check.valid to check.messageFr
                                if (check.valid && check.resolved != null) {
                                    val src = VideoSource(
                                        label = newSourceLabel.trim().ifBlank { "Source ${sources.size + 1} (${check.resolved.formatLabel})" },
                                        url = check.resolved.originalUrl,
                                        sourceType = check.resolved.detectedType.name,
                                        quality = newSourceQuality.code,
                                        format = check.resolved.formatLabel,
                                        primary = sources.isEmpty()
                                    )
                                    sources.add(src)
                                    newSourceLabel = ""
                                    newSourceUrl = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WaveCyan, contentColor = VoidObsidian),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ajouter le lien vidéo", fontWeight = FontWeight.Bold)
                        }

                        if (newSourceUrl.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    val check = VideoSourceResolver.validate(newSourceUrl, newSourceType)
                                    sourceFeedback = check.valid to check.messageFr
                                    if (check.valid && check.resolved != null) {
                                        onPreviewSource(
                                            title.ifBlank { "Aperçu vidéo" },
                                            VideoSource(
                                                label = "Aperçu",
                                                url = check.resolved.originalUrl,
                                                sourceType = check.resolved.detectedType.name,
                                                quality = newSourceQuality.code,
                                                format = check.resolved.formatLabel,
                                                primary = true
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.PlayCircleOutline, contentDescription = null, tint = WaveCyan)
                                Spacer(Modifier.width(6.dp))
                                Text("Aperçu avant publication", color = WaveCyan)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val saved = (initial ?: CatalogItem()).copy(
                        title = title.trim(),
                        mediaType = mediaType.name,
                        synopsis = synopsis.trim(),
                        genres = selectedGenres.toList(),
                        releaseYear = yearStr.toLongOrNull() ?: 2025L,
                        durationMinutes = durationStr.toLongOrNull()?.coerceAtLeast(1L) ?: 90L,
                        rating = ratingStr.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 10.0) ?: 7.5,
                        ageRating = ageRating.ifBlank { "12+" },
                        director = director.trim(),
                        posterUrl = posterUrl.trim(),
                        backdropUrl = posterUrl.trim(),
                        videoSources = sources.toList(),
                        featured = featured,
                        trending = trending,
                        published = published
                    )
                    onSave(saved)
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WaveCrimson,
                    contentColor = VoidObsidian
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Enregistrer", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Annuler", color = TextSecondary)
            }
        }
    )
}

@Composable
fun EpisodeEditorDialog(
    seriesId: String,
    initial: Episode?,
    preloadedVideo: ImportedGalleryVideo? = null,
    onDismiss: () -> Unit,
    onPreviewSource: (String, VideoSource) -> Unit,
    onSave: (Episode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var seasonStr by remember { mutableStateOf((initial?.seasonNumber ?: 1L).toString()) }
    var episodeStr by remember { mutableStateOf((initial?.episodeNumber ?: 1L).toString()) }
    var title by remember {
        mutableStateOf(initial?.title?.ifBlank { preloadedVideo?.suggestedTitle.orEmpty() } ?: preloadedVideo?.suggestedTitle.orEmpty())
    }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var durationStr by remember {
        mutableStateOf((initial?.durationMinutes ?: preloadedVideo?.durationMinutes ?: 20L).toString())
    }
    var sourceUrl by remember {
        mutableStateOf(initial?.primarySource?.url ?: preloadedVideo?.uri.orEmpty())
    }
    var sourceQuality by remember {
        mutableStateOf(initial?.primarySource?.quality ?: preloadedVideo?.qualityCode ?: "AUTO")
    }
    var thumbnailUrl by remember {
        mutableStateOf(initial?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: preloadedVideo?.thumbnailPath.orEmpty())
    }
    var isImporting by remember { mutableStateOf(false) }
    var feedback by remember {
        mutableStateOf<Pair<Boolean, String>?>(
            if (preloadedVideo != null) {
                true to "Épisode importé depuis la galerie (${preloadedVideo.formatLabel} · ${preloadedVideo.durationMinutes} min)."
            } else null
        )
    }

    fun handleEpisodeVideoUri(uri: android.net.Uri, originLabel: String) {
        isImporting = true
        feedback = null
        scope.launch {
            val imported = GalleryMediaHelper.extractVideoMetadata(
                context = context,
                uri = uri,
                defaultLabel = originLabel
            )
            isImporting = false
            sourceUrl = imported.uri
            sourceQuality = imported.qualityCode
            if (title.isBlank() && imported.suggestedTitle.isNotBlank()) {
                title = imported.suggestedTitle
            }
            if ((durationStr.isBlank() || durationStr == "20") && imported.durationMinutes > 0L) {
                durationStr = imported.durationMinutes.toString()
            }
            if (thumbnailUrl.isBlank() && imported.thumbnailPath != null) {
                thumbnailUrl = imported.thumbnailPath
            }
            feedback = true to "Vidéo prête (${imported.formatLabel} · ${imported.durationMinutes} min · ${imported.qualityCode})."
        }
    }

    val galleryVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handleEpisodeVideoUri(uri, "Galerie")
        }
    }

    val fileVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            handleEpisodeVideoUri(uri, "Fichier local")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedCard,
        title = {
            Text(
                when {
                    initial != null -> "Modifier l'épisode"
                    preloadedVideo != null -> "Épisode depuis la galerie"
                    else -> "Nouvel épisode"
                },
                color = Color.White
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = seasonStr,
                        onValueChange = { seasonStr = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Saison") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = episodeStr,
                        onValueChange = { episodeStr = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Épisode") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationStr,
                        onValueChange = { durationStr = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titre *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            galleryVideoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        enabled = !isImporting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WaveCrimson,
                            contentColor = VoidObsidian
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("episode_pick_video_gallery")
                    ) {
                        if (isImporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = VoidObsidian,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Galerie", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { fileVideoPicker.launch(arrayOf("video/*")) },
                        enabled = !isImporting,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("episode_pick_video_file")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Fichiers", maxLines = 1)
                    }
                }

                OutlinedTextField(
                    value = sourceUrl,
                    onValueChange = {
                        sourceUrl = it
                        feedback = null
                    },
                    label = { Text("Lien vidéo (MP4, HLS, Drive, Dropbox…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (feedback != null) {
                    Text(
                        text = feedback!!.second,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (feedback!!.first) SuccessEmerald else WaveCrimson
                    )
                }
                if (sourceUrl.isNotBlank()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        TextButton(
                            onClick = {
                                val check = VideoSourceResolver.validate(sourceUrl, VideoSourceType.DIRECT_URL)
                                feedback = check.valid to check.messageFr
                                if (check.valid && check.resolved != null) {
                                    onPreviewSource(
                                        title.ifBlank { "Aperçu épisode" },
                                        VideoSource(
                                            label = "Aperçu épisode",
                                            url = check.resolved.originalUrl,
                                            sourceType = check.resolved.detectedType.name,
                                            quality = sourceQuality,
                                            format = check.resolved.formatLabel,
                                            primary = true
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.PlayCircleOutline, contentDescription = null, tint = WaveCyan)
                            Spacer(Modifier.width(6.dp))
                            Text("Aperçu avant publication", color = WaveCyan)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolved = VideoSourceResolver.resolve(sourceUrl)
                    val srcList = if (sourceUrl.isNotBlank()) {
                        listOf(
                            VideoSource(
                                label = "Source principale",
                                url = sourceUrl.trim(),
                                sourceType = resolved.detectedType.name,
                                quality = sourceQuality,
                                format = resolved.formatLabel,
                                primary = true
                            )
                        )
                    } else emptyList()
                    val ep = (initial ?: Episode(seriesId = seriesId)).copy(
                        seriesId = seriesId,
                        seasonNumber = seasonStr.toLongOrNull()?.coerceAtLeast(1L) ?: 1L,
                        episodeNumber = episodeStr.toLongOrNull()?.coerceAtLeast(1L) ?: 1L,
                        title = title.trim(),
                        description = description.trim(),
                        durationMinutes = durationStr.toLongOrNull()?.coerceAtLeast(1L) ?: 20L,
                        thumbnailUrl = thumbnailUrl,
                        videoSources = srcList
                    )
                    onSave(ep)
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = WaveCrimson,
                    contentColor = VoidObsidian
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Enregistrer", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Annuler", color = TextSecondary)
            }
        }
    )
}
