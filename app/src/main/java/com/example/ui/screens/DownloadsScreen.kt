package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FormatUtils
import com.example.data.db.DownloadEntity
import com.example.data.db.MediaEntity
import com.example.data.model.MediaType
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SoraCoverArt
import com.example.ui.components.SoraEmptyState
import com.example.ui.components.StatTile

@Composable
fun DownloadsScreen(
    downloads: List<DownloadEntity>,
    offlineMedia: List<MediaEntity>,
    storageBytes: Long,
    onOpenMedia: (String) -> Unit,
    onImportFile: () -> Unit,
    onDeleteDownload: (String) -> Unit,
    onClearFinished: () -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lowStorage = storageBytes > 1_500_000_000L

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 112.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text("Downloads & Offline", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Local imports and queued downloads stored on this device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Offline Items", offlineMedia.size.toString(), Modifier.weight(1f))
                    StatTile("Queue", downloads.size.toString(), Modifier.weight(1f))
                    StatTile("Used", FormatUtils.formatBytes(storageBytes), Modifier.weight(1.25f))
                }
                if (lowStorage) {
                    Spacer(Modifier.height(10.dp))
                    GlassCard(
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Text(
                            "Storage usage exceeds 1.5 GB. Remove finished files or clear cache to free space.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onImportFile, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.FileOpen, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Import Local")
                    }
                    OutlinedButton(onClick = onClearCache, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.CleaningServices, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Clear Cache")
                    }
                }
            }
        }

        if (downloads.isNotEmpty()) {
            item {
                SectionHeader("Queue", actionLabel = "Clear Done", onAction = onClearFinished)
            }
            items(downloads, key = { it.id }) { dl ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp),
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dl.mediaTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${dl.chapterTitle} · ${dl.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (dl.errorMessage.isNotBlank()) {
                                Text(dl.errorMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                        IconButton(onClick = { onDeleteDownload(dl.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Remove download")
                        }
                    }
                    if (dl.totalBytes > 0L) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (dl.bytesDownloaded.toFloat() / dl.totalBytes).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(10.dp))
            SectionHeader("Available Offline")
        }

        if (offlineMedia.isEmpty()) {
            item {
                SoraEmptyState(
                    title = "No Offline Files Yet",
                    subtitle = "Import CBZ, ZIP, EPUB, TXT, HTML, PDF, or video files to read and watch anywhere without internet.",
                    actionLabel = "Import Local File",
                    onAction = onImportFile,
                )
            }
        } else {
            items(offlineMedia, key = { it.id }) { item ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 5.dp)
                        .clickable { onOpenMedia(item.id) },
                    contentPadding = PaddingValues(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SoraCoverArt(
                            coverUri = item.coverUri,
                            title = item.title,
                            mediaType = MediaType.from(item.mediaType),
                            aspectRatio = 0.72f,
                            showBadge = false,
                            modifier = Modifier.width(50.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${MediaType.from(item.mediaType).label} · ${item.provider} · Offline ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Outlined.Storage, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(14.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(14.dp),
            ) {
                Text("Storage Honesty", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Downloads run while Sora is open. Files are stored in app-private storage so no broad storage permission is required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
