package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CineWaveGenres
import com.example.data.model.UserProfile
import com.example.data.model.VideoQuality
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.WaveCrimson
import com.example.ui.theme.WaveCyan

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfile?,
    userEmail: String?,
    favoritesCount: Int,
    historyCount: Int,
    isAdmin: Boolean,
    onSaveProfile: (
        displayName: String,
        bio: String,
        favoriteGenres: List<String>,
        preferredQuality: String,
        autoPlayNext: Boolean,
        autoResume: Boolean
    ) -> Unit,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }

    val displayName = profile?.displayName?.ifBlank { null }
        ?: userEmail?.substringBefore('@')
        ?: "Cinéphile"
    val bio = profile?.bio?.ifBlank { null } ?: "Amateur de cinéma & séries sur CinéWave."
    val totalMinutes = profile?.totalWatchMinutes ?: 0L

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Profil", style = MaterialTheme.typography.headlineLarge, color = Color.White)
        }

        // Profile Hero Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(ElevatedCard, Color(0xFF1A1426))
                        )
                    )
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(20.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(WaveCrimson, WaveCyan))
                        )
                        .padding(3.dp)
                ) {
                    if (!profile?.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = profile?.avatarUrl,
                            contentDescription = "Avatar",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(GlassSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = displayName.firstOrNull()?.uppercase() ?: "C",
                                style = MaterialTheme.typography.displayMedium,
                                color = Color.White
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(displayName, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(userEmail ?: profile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isAdmin) WaveCyan.copy(alpha = 0.2f) else GlassSurface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isAdmin) Icons.Rounded.AdminPanelSettings else Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = if (isAdmin) WaveCyan else WaveCrimson,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isAdmin) "Administrateur" else "Membre CinéWave",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isAdmin) WaveCyan else Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(bio, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { showEditDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_profile_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = WaveCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Modifier le profil", color = Color.White)
                }
            }
        }

        // Prominent Admin Entry Card (right below profile header)
        if (isAdmin) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(WaveCrimson.copy(alpha = 0.16f))
                        .border(1.dp, WaveCrimson.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenAdmin)
                        .padding(16.dp)
                        .testTag("profile_open_admin_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = WaveCrimson,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "Espace Administrateur",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Importer films/séries (galerie), sources, utilisateurs & stats",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = WaveCrimson
                    )
                }
            }
        }

        // Quick Stats
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileStatCard(Icons.Rounded.Schedule, "$totalMinutes min", "Visionnage", WaveCyan, Modifier.weight(1f))
                ProfileStatCard(Icons.Rounded.Bookmark, favoritesCount.toString(), "Favoris", WaveCrimson, Modifier.weight(1f))
                ProfileStatCard(Icons.Rounded.History, historyCount.toString(), "Vus / Cours", Color(0xFFF5B942), Modifier.weight(1f))
            }
        }

        // Preferences Summary
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ElevatedCard)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Préférences de lecture", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Qualité préférée", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Text(profile?.preferredQuality ?: "AUTO", style = MaterialTheme.typography.titleSmall, color = WaveCyan)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lecture auto épisode suivant", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Switch(
                        checked = profile?.autoPlayNext ?: true,
                        onCheckedChange = { checked ->
                            onSaveProfile(
                                displayName,
                                bio,
                                profile?.favoriteGenres.orEmpty(),
                                profile?.preferredQuality ?: "AUTO",
                                checked,
                                profile?.autoResume ?: true
                            )
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidObsidian, checkedTrackColor = WaveCrimson)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Reprise automatique", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Switch(
                        checked = profile?.autoResume ?: true,
                        onCheckedChange = { checked ->
                            onSaveProfile(
                                displayName,
                                bio,
                                profile?.favoriteGenres.orEmpty(),
                                profile?.preferredQuality ?: "AUTO",
                                profile?.autoPlayNext ?: true,
                                checked
                            )
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidObsidian, checkedTrackColor = WaveCrimson)
                    )
                }
                if (!profile?.favoriteGenres.isNullOrEmpty()) {
                    Text("Genres favoris (recommandations)", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        profile?.favoriteGenres.orEmpty().forEach { g ->
                            Surface(shape = RoundedCornerShape(8.dp), color = GlassSurface) {
                                Text(g, style = MaterialTheme.typography.labelSmall, color = WaveCyan, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
            }
        }

        // Sign Out
        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = GlassSurface, contentColor = WaveCrimson),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_sign_out), style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            initialName = displayName,
            initialBio = bio,
            initialGenres = profile?.favoriteGenres.orEmpty(),
            initialQuality = profile?.preferredQuality ?: "AUTO",
            initialAutoPlay = profile?.autoPlayNext ?: true,
            initialAutoResume = profile?.autoResume ?: true,
            onDismiss = { showEditDialog = false },
            onSave = { name, newBio, genres, quality, autoPlay, autoResume ->
                onSaveProfile(name, newBio, genres, quality, autoPlay, autoResume)
                showEditDialog = false
            }
        )
    }
}

@Composable
private fun ProfileStatCard(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ElevatedCard)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextMuted, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditProfileDialog(
    initialName: String,
    initialBio: String,
    initialGenres: List<String>,
    initialQuality: String,
    initialAutoPlay: Boolean,
    initialAutoResume: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, List<String>, String, Boolean, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var bio by remember { mutableStateOf(initialBio) }
    var genres by remember { mutableStateOf(initialGenres.toSet()) }
    var quality by remember { mutableStateOf(initialQuality) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedCard,
        title = { Text("Modifier le profil", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom affiché") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Qualité par défaut", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    VideoQuality.entries.forEach { q ->
                        FilterChip(
                            selected = quality == q.code,
                            onClick = { quality = q.code },
                            label = { Text(q.code) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WaveCyan,
                                selectedLabelColor = VoidObsidian
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                Text("Genres préférés", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CineWaveGenres.ALL.forEach { g ->
                        val selected = g in genres
                        FilterChip(
                            selected = selected,
                            onClick = {
                                genres = if (selected) genres - g else genres + g
                            },
                            label = { Text(g) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WaveCrimson,
                                selectedLabelColor = VoidObsidian
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, bio, genres.toList(), quality, initialAutoPlay, initialAutoResume) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = WaveCrimson,
                    contentColor = VoidObsidian
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Annuler", color = TextSecondary)
            }
        }
    )
}
