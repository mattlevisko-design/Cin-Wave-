package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogItem
import com.example.data.model.MediaCollection
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.WaveCrimson
import com.example.ui.theme.WaveCyan

@Composable
fun AdminCollectionsTab(
    collections: List<MediaCollection>,
    catalog: List<CatalogItem>,
    onAddClick: () -> Unit,
    onEdit: (MediaCollection) -> Unit,
    onTogglePublished: (MediaCollection) -> Unit,
    onDeleteRequest: (MediaCollection) -> Unit
) {
    val catalogIds = remember(catalog) { catalog.map { it.id }.toSet() }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "collections_header_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ElevatedCard)
                    .border(1.dp, OutlineSubtle, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CollectionsBookmark,
                        contentDescription = null,
                        tint = WaveCrimson,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Collections Firebase",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Regroupez vos films et séries en sélections thématiques affichées directement sur l'accueil.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Button(
                    onClick = onAddClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WaveCrimson,
                        contentColor = VoidObsidian
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_add_collection_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Nouvelle collection", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (collections.isEmpty()) {
            item(key = "collections_empty") {
                Text(
                    text = "Aucune collection créée pour le moment. Appuyez sur « Nouvelle collection » pour créer votre première sélection.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp)
                )
            }
        }

        items(collections, key = { it.id }) { col ->
            val validCount = col.mediaIds.count { it in catalogIds }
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
                    Icon(
                        imageVector = Icons.Rounded.CollectionsBookmark,
                        contentDescription = null,
                        tint = if (col.published) WaveCyan else Color(0xFFF5B942),
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = col.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (col.description.isNotBlank()) {
                            Text(
                                text = col.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "$validCount titre(s) · Ordre ${col.sortOrder} · ${if (col.published) "Publiée" else "Masquée"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (col.published) SuccessEmerald else Color(0xFFF5B942)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onTogglePublished(col) }) {
                        Icon(
                            imageVector = if (col.published) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = if (col.published) "Masquer" else "Publier",
                            tint = if (col.published) SuccessEmerald else Color(0xFFF5B942)
                        )
                    }
                    IconButton(onClick = { onEdit(col) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Modifier", tint = WaveCyan)
                    }
                    IconButton(onClick = { onDeleteRequest(col) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = WaveCrimson)
                    }
                }
            }
        }
    }
}

@Composable
fun CollectionEditorDialog(
    initial: MediaCollection?,
    catalog: List<CatalogItem>,
    onDismiss: () -> Unit,
    onSave: (MediaCollection) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var sortOrderStr by remember { mutableStateOf((initial?.sortOrder ?: 0L).toString()) }
    var published by remember { mutableStateOf(initial?.published ?: true) }
    val selectedIds = remember {
        mutableStateListOf<String>().apply {
            addAll(initial?.mediaIds.orEmpty())
        }
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedCard,
        title = {
            Text(
                text = if (initial == null) "Nouvelle collection" else "Modifier la collection",
                color = Color.White
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        validationError = null
                    },
                    label = { Text("Nom de la collection *") },
                    placeholder = { Text("Ex. Soirée Action") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("collection_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optionnel)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sortOrderStr,
                    onValueChange = { sortOrderStr = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Ordre d'affichage (0 = en premier)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Publier sur l'accueil", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    Switch(
                        checked = published,
                        onCheckedChange = { published = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = VoidObsidian,
                            checkedTrackColor = WaveCrimson
                        )
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Titres inclus (${selectedIds.size}/30)",
                    style = MaterialTheme.typography.titleSmall,
                    color = WaveCyan
                )
                if (catalog.isEmpty()) {
                    Text(
                        text = "Aucun film ou série dans le catalogue pour le moment. Vous pourrez enregistrer cette collection et y ajouter des titres plus tard.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    catalog.forEach { item ->
                        val checked = item.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (checked) WaveCrimson.copy(alpha = 0.14f) else GlassSurface.copy(alpha = 0.35f))
                                .clickable {
                                    if (checked) {
                                        selectedIds.remove(item.id)
                                    } else if (selectedIds.size < 30) {
                                        selectedIds.add(item.id)
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { next ->
                                    if (next && item.id !in selectedIds && selectedIds.size < 30) {
                                        selectedIds.add(item.id)
                                    } else if (!next) {
                                        selectedIds.remove(item.id)
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = WaveCrimson,
                                    checkmarkColor = VoidObsidian
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.parsedType.labelFr} · ${item.releaseYear}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = WaveCrimson
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isBlank()) {
                        validationError = "Veuillez saisir un nom de collection."
                        return@Button
                    }
                    onSave(
                        MediaCollection(
                            id = initial?.id.orEmpty(),
                            title = cleanTitle.take(80),
                            description = description.trim().take(400),
                            mediaIds = selectedIds.toList(),
                            published = published,
                            sortOrder = (sortOrderStr.toLongOrNull() ?: 0L).coerceIn(0L, 999L),
                            ownerId = initial?.ownerId.orEmpty()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = WaveCrimson,
                    contentColor = VoidObsidian
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("collection_save_button")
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
