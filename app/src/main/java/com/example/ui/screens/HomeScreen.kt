package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.FormatUtils
import com.example.data.db.CollectionEntity
import com.example.data.db.DownloadEntity
import com.example.data.db.MediaCollectionCrossRef
import com.example.data.db.MediaEntity
import com.example.data.model.HomeSection
import com.example.data.model.MediaType
import com.example.data.prefs.SoraSettings
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SoraCoverArt
import com.example.ui.components.SoraEmptyState
import com.example.ui.components.StatTile
import com.example.ui.theme.LocalSoraVisuals

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    media: List<MediaEntity>,
    collections: List<CollectionEntity>,
    collectionRefs: List<MediaCollectionCrossRef>,
    downloads: List<DownloadEntity>,
    settings: SoraSettings,
    storageBytes: Long,
    onOpenMedia: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onImportFile: () -> Unit,
    onImportImages: () -> Unit,
    onGoDiscover: () -> Unit,
    onGoLibrary: () -> Unit,
    onGoDownloads: () -> Unit,
    onToggleSection: (HomeSection) -> Unit,
    onMoveSection: (HomeSection, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCustomize by remember { mutableStateOf(false) }
    val visuals = LocalSoraVisuals.current
    val previewHero = if (LocalInspectionMode.current) painterResource(R.drawable.img_sora_hero) else null

    val continueReading = remember(media) {
        media.filter { !MediaType.from(it.mediaType).isVideo && (it.status == "READING" || it.lastOpenedAt > 0L) }
            .sortedByDescending { it.lastOpenedAt }
            .take(12)
    }
    val continueWatching = remember(media) {
        media.filter { MediaType.from(it.mediaType).isVideo && (it.status == "WATCHING" || it.lastPositionMs > 0L) }
            .sortedByDescending { it.lastOpenedAt }
            .take(12)
    }
    val favorites = remember(media) { media.filter { it.isFavorite }.take(12) }
    val pinnedCols = remember(collections) { collections.filter { it.isPinned } }
    val recentlyOpened = remember(media) { media.filter { it.lastOpenedAt > 0L }.sortedByDescending { it.lastOpenedAt }.take(12) }
    val recentlyAdded = remember(media) { media.sortedByDescending { it.addedAt }.take(12) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 112.dp),
    ) {
        // Atmospheric Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp),
            ) {
                AsyncImage(
                    model = R.drawable.img_sora_hero,
                    contentDescription = "Sora atmosphere banner",
                    placeholder = previewHero,
                    error = previewHero,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Black.copy(alpha = 0.55f),
                                    MaterialTheme.colorScheme.background,
                                ),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Sora",
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                            )
                            Text(
                                text = "Personal Media Sanctuary",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onOpenSearch,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .testTag("home_search_button"),
                            ) {
                                Icon(Icons.Outlined.Search, contentDescription = "Global Search", tint = Color.White)
                            }
                            IconButton(
                                onClick = { showCustomize = true },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.45f))
                                    .testTag("home_customize_button"),
                            ) {
                                Icon(Icons.Outlined.Tune, contentDescription = "Customize Home", tint = Color.White)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onImportFile,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .weight(1f)
                                .testTag("home_import_button"),
                        ) {
                            Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Import Media", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onGoDiscover,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .height(48.dp)
                                .weight(1f)
                                .testTag("home_discover_button"),
                        ) {
                            Icon(Icons.Outlined.Explore, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Discover", color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Empty welcome state if library has zero items
        if (media.isEmpty()) {
            item {
                SoraEmptyState(
                    title = "Welcome to Sora",
                    subtitle = "Your offline-first library for manga, comics, webtoons, novels, and videos. Import local files or explore AniList metadata with no forced account.",
                    actionLabel = "Import Your First File",
                    onAction = onImportFile,
                )
            }
        }

        // Ordered customizable sections
        settings.homeSectionOrder.forEach { section ->
            if (section.key in settings.hiddenHomeSections) return@forEach
            when (section) {
                HomeSection.CONTINUE_READING -> if (continueReading.isNotEmpty()) {
                    item(key = section.key) {
                        Spacer(Modifier.height(14.dp))
                        SectionHeader("Continue Reading", actionLabel = "Library", onAction = onGoLibrary)
                        MediaCarousel(continueReading, settings.coverAspectRatio, onOpenMedia)
                    }
                }
                HomeSection.CONTINUE_WATCHING -> if (continueWatching.isNotEmpty()) {
                    item(key = section.key) {
                        Spacer(Modifier.height(14.dp))
                        SectionHeader("Continue Watching", actionLabel = "Library", onAction = onGoLibrary)
                        MediaCarousel(continueWatching, 16f / 10f, onOpenMedia, wide = true)
                    }
                }
                HomeSection.QUICK_IMPORT -> {
                    item(key = section.key) {
                        Spacer(Modifier.height(14.dp))
                        SectionHeader("Quick Import")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            QuickActionTile(
                                icon = Icons.Outlined.FileOpen,
                                title = "CBZ / EPUB / PDF",
                                subtitle = "Books & comics",
                                onClick = onImportFile,
                                modifier = Modifier.weight(1f),
                            )
                            QuickActionTile(
                                icon = Icons.Outlined.Add,
                                title = "Image Set",
                                subtitle = "Multi-page chapter",
                                onClick = onImportImages,
                                modifier = Modifier.weight(1f),
                            )
                            QuickActionTile(
                                icon = Icons.Outlined.Movie,
                                title = "Video File",
                                subtitle = "MP4 / MKV / WebM",
                                onClick = onImportFile,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                HomeSection.STATS -> {
                    item(key = section.key) {
                        Spacer(Modifier.height(16.dp))
                        SectionHeader("Personal Statistics")
                        val completed = media.count { it.status == "COMPLETED" }
                        val favCount = media.count { it.isFavorite }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StatTile("Titles", media.size.toString(), Modifier.weight(1f))
                            StatTile("Completed", completed.toString(), Modifier.weight(1f))
                            StatTile("Favorites", favCount.toString(), Modifier.weight(1f))
                            StatTile("Storage", FormatUtils.formatBytes(storageBytes), Modifier.weight(1.25f))
                        }
                    }
                }
                HomeSection.FAVORITES -> if (favorites.isNotEmpty()) {
                    item(key = section.key) {
                        Spacer(Modifier.height(16.dp))
                        SectionHeader("Favorites", actionLabel = "See All", onAction = onGoLibrary)
                        MediaCarousel(favorites, settings.coverAspectRatio, onOpenMedia)
                    }
                }
                HomeSection.PINNED_COLLECTIONS -> if (pinnedCols.isNotEmpty()) {
                    item(key = section.key) {
                        Spacer(Modifier.height(16.dp))
                        SectionHeader("Pinned Collections")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(pinnedCols, key = { it.id }) { col ->
                                val count = collectionRefs.count { it.collectionId == col.id }
                                GlassCard(
                                    modifier = Modifier
                                        .width(172.dp)
                                        .clickable { onGoLibrary() },
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.CollectionsBookmark,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(col.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("$count items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                HomeSection.RECENTLY_OPENED -> if (recentlyOpened.isNotEmpty()) {
                    item(key = section.key) {
                        Spacer(Modifier.height(16.dp))
                        SectionHeader("Recently Opened")
                        MediaCarousel(recentlyOpened, settings.coverAspectRatio, onOpenMedia)
                    }
                }
                HomeSection.RECENTLY_ADDED -> if (recentlyAdded.isNotEmpty()) {
                    item(key = section.key) {
                        Spacer(Modifier.height(16.dp))
                        SectionHeader("Recently Added")
                        MediaCarousel(recentlyAdded, settings.coverAspectRatio, onOpenMedia)
                    }
                }
                HomeSection.DOWNLOADS -> if (downloads.isNotEmpty()) {
                    item(key = section.key) {
                        Spacer(Modifier.height(16.dp))
                        SectionHeader("Downloads", actionLabel = "Manage", onAction = onGoDownloads)
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clickable { onGoDownloads() },
                        ) {
                            val active = downloads.count { it.status == "DOWNLOADING" || it.status == "QUEUED" }
                            val done = downloads.count { it.status == "COMPLETED" }
                            Text(
                                text = "$active active · $done completed · ${FormatUtils.formatBytes(storageBytes)} used",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomize) {
        ModalBottomSheet(
            onDismissRequest = { showCustomize = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text("Customize Home", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Show, hide, or reorder sections.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                settings.homeSectionOrder.forEachIndexed { idx, section ->
                    val visible = section.key !in settings.hiddenHomeSections
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(section.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(
                            text = "↑",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (idx > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = idx > 0) { onMoveSection(section, -1) }
                                .padding(12.dp),
                        )
                        Text(
                            text = "↓",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (idx < settings.homeSectionOrder.lastIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = idx < settings.homeSectionOrder.lastIndex) { onMoveSection(section, 1) }
                                .padding(12.dp),
                        )
                        Switch(
                            checked = visible,
                            onCheckedChange = { onToggleSection(section) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaCarousel(
    items: List<MediaEntity>,
    aspectRatio: Float,
    onOpenMedia: (String) -> Unit,
    wide: Boolean = false,
) {
    val cardWidth = if (wide) 210.dp else 132.dp
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { it.id }) { item ->
            val progress = if (item.totalUnits > 0) item.completedUnits.toFloat() / item.totalUnits else 0f
            Column(
                modifier = Modifier
                    .width(cardWidth)
                    .clickable { onOpenMedia(item.id) },
            ) {
                SoraCoverArt(
                    coverUri = item.coverUri,
                    title = item.title,
                    mediaType = MediaType.from(item.mediaType),
                    aspectRatio = aspectRatio,
                    isFavorite = item.isFavorite,
                    progressFraction = progress,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (item.totalUnits > 0) "${item.completedUnits}/${item.totalUnits}" else MediaType.from(item.mediaType).label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(LocalSoraVisuals.current.cardRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(LocalSoraVisuals.current.cardRadius),
        color = LocalSoraVisuals.current.glassSurface,
        border = BorderStroke(1.dp, LocalSoraVisuals.current.glassBorder),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
