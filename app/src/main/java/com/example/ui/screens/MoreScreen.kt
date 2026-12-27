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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FormatUtils
import com.example.data.db.CollectionEntity
import com.example.data.db.ProviderConfigEntity
import com.example.ui.components.GlassCard

@Composable
fun MoreScreen(
    mediaCount: Int,
    historyCount: Int,
    providers: List<ProviderConfigEntity>,
    collections: List<CollectionEntity>,
    storageBytes: Long,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenSearch: () -> Unit,
    onImportFile: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCreateCollection: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAbout by remember { mutableStateOf(false) }
    var showNewCol by remember { mutableStateOf(false) }
    var colName by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column {
                Text("More", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("S", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sora v1.0.0", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "$mediaCount titles · ${collections.size} collections · ${FormatUtils.formatBytes(storageBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("Library & Tracking", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
            GlassCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                MoreRow(Icons.Outlined.Search, "Global Search", "Search library & AniList metadata", onOpenSearch)
                MoreRow(Icons.Outlined.History, "History & Progress", "$historyCount tracked sessions", onOpenHistory, tag = "more_history")
                MoreRow(Icons.Outlined.CollectionsBookmark, "New Collection", "Organize titles into custom shelves", { showNewCol = true })
                MoreRow(Icons.Outlined.FileOpen, "Import Local Media", "CBZ, ZIP, EPUB, TXT, HTML, PDF, Video", onImportFile)
            }
        }

        item {
            Text("Sources & Customization", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
            GlassCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                MoreRow(Icons.Outlined.Dns, "Authorized Providers", "${providers.size} configured servers (OPDS, Komga, Kavita, Jellyfin)", onOpenProviders, tag = "more_providers")
                MoreRow(Icons.Outlined.Palette, "Appearance & Reader Settings", "AMOLED, accents, glass, fonts, controls", onOpenSettings, tag = "more_settings")
            }
        }

        item {
            Text("Backup & Diagnostics", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
            GlassCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                MoreRow(Icons.Outlined.Backup, "Export JSON Backup", "Metadata, progress, collections, bookmarks (no secrets)", onExportBackup, tag = "more_export_backup")
                MoreRow(Icons.Outlined.Restore, "Restore Backup", "Validate, preview, merge, or replace", onImportBackup, tag = "more_import_backup")
                MoreRow(Icons.Outlined.Info, "About Sora", "Version, privacy & open-source info", { showAbout = true })
            }
        }
    }

    if (showNewCol) {
        AlertDialog(
            onDismissRequest = { showNewCol = false },
            title = { Text("New Collection") },
            text = {
                OutlinedTextField(
                    value = colName,
                    onValueChange = { colName = it },
                    label = { Text("Collection name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (colName.isNotBlank()) {
                        onCreateCollection(colName.trim())
                        colName = ""
                        showNewCol = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewCol = false }) { Text("Cancel") } },
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("About Sora") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Version: 1.0.0 (io.github.shadowguarda.sora)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "Sora is an independent, offline-first unified media library, comic & webtoon reader, novel reader, and personal video player inspired by SCANCORE.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "No accounts required, no tracking, no bundled copyrighted media, and no runtime AI dependency.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun MoreRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
