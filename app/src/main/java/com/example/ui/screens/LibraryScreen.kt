package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CollectionEntity
import com.example.data.db.MediaCollectionCrossRef
import com.example.data.db.MediaEntity
import com.example.data.model.LibraryLayout
import com.example.data.model.LibraryStatus
import com.example.data.model.MediaType
import com.example.data.model.SortOption
import com.example.data.prefs.SoraSettings
import com.example.ui.components.SoraCoverArt
import com.example.ui.components.SoraEmptyState
import com.example.ui.theme.LocalSoraVisuals

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    media: List<MediaEntity>,
    collections: List<CollectionEntity>,
    collectionRefs: List<MediaCollectionCrossRef>,
    settings: SoraSettings,
    onOpenMedia: (String) -> Unit,
    onImportFile: () -> Unit,
    onChangeLayout: (LibraryLayout) -> Unit,
    onChangeSort: (SortOption) -> Unit,
    onCreateCollection: (String) -> Unit,
    onBatchStatus: (Set<String>, LibraryStatus) -> Unit,
    onBatchFavorite: (Set<String>, Boolean) -> Unit,
    onBatchDelete: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<MediaType?>(null) }
    var selectedStatus by remember { mutableStateOf<LibraryStatus?>(null) }
    var selectedCollectionId by remember { mutableStateOf<String?>(null) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var offlineOnly by remember { mutableStateOf(false) }
    var sortOption by remember(settings.defaultSort) { mutableStateOf(settings.defaultSort) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showNewColDialog by remember { mutableStateOf(false) }
    var newColName by remember { mutableStateOf("") }

    val filtered by remember(media, query, selectedType, selectedStatus, selectedCollectionId, favoritesOnly, offlineOnly, sortOption, collectionRefs) {
        derivedStateOf {
            val colMembers = if (selectedCollectionId != null) {
                collectionRefs.filter { it.collectionId == selectedCollectionId }.map { it.mediaId }.toSet()
            } else null

            val list = media.filter { item ->
                if (query.isNotBlank() && !item.title.contains(query, true) &&
                    !item.creator.contains(query, true) && !item.tagsCsv.contains(query, true) &&
                    !item.genresCsv.contains(query, true)
                ) return@filter false
                if (selectedType != null && item.mediaType != selectedType!!.name) return@filter false
                if (selectedStatus != null && item.status != selectedStatus!!.name) return@filter false
                if (favoritesOnly && !item.isFavorite) return@filter false
                if (offlineOnly && !item.isDownloaded) return@filter false
                if (colMembers != null && item.id !in colMembers) return@filter false
                true
            }
            when (sortOption) {
                SortOption.UPDATED_DESC -> list.sortedByDescending { it.updatedAt }
                SortOption.ADDED_DESC -> list.sortedByDescending { it.addedAt }
                SortOption.LAST_OPENED -> list.sortedByDescending { it.lastOpenedAt }
                SortOption.TITLE_ASC -> list.sortedBy { it.title.lowercase() }
                SortOption.TITLE_DESC -> list.sortedByDescending { it.title.lowercase() }
                SortOption.RATING_DESC -> list.sortedByDescending { if (it.personalRating > 0f) it.personalRating else it.externalRating }
                SortOption.PROGRESS_DESC -> list.sortedByDescending {
                    if (it.totalUnits > 0) it.completedUnits.toFloat() / it.totalUnits else 0f
                }
                SortOption.MANUAL -> list.sortedBy { it.manualOrder }
            }
        }
    }

    val isSelectionMode = selectedIds.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        // Header or Batch Action Bar
        if (isSelectionMode) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { selectedIds = emptySet() }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear selection")
                    }
                    Text(
                        "${selectedIds.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        onBatchFavorite(selectedIds, true)
                        selectedIds = emptySet()
                    }) {
                        Icon(Icons.Outlined.Favorite, contentDescription = "Favorite selected")
                    }
                    IconButton(onClick = {
                        onBatchStatus(selectedIds, LibraryStatus.COMPLETED)
                        selectedIds = emptySet()
                    }) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = "Mark completed")
                    }
                    IconButton(onClick = {
                        onBatchDelete(selectedIds)
                        selectedIds = emptySet()
                    }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete selected", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Library", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${filtered.size} of ${media.size} titles",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { showNewColDialog = true }) {
                    Icon(Icons.Outlined.CollectionsBookmark, contentDescription = "New collection")
                }
                IconButton(onClick = { showSortSheet = true }, modifier = Modifier.testTag("library_sort_button")) {
                    Icon(Icons.Outlined.Sort, contentDescription = "Sort and layout")
                }
                IconButton(onClick = onImportFile, modifier = Modifier.testTag("library_import_button")) {
                    Icon(Icons.Outlined.Add, contentDescription = "Import media")
                }
            }
        }

        // Search input
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Filter title, creator, genre, or tag…") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear filter")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("library_search_input"),
        )

        // Filter Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = favoritesOnly,
                onClick = { favoritesOnly = !favoritesOnly },
                label = { Text("Favorites") },
                leadingIcon = { Icon(if (favoritesOnly) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder, null, Modifier.size(16.dp)) },
            )
            FilterChip(
                selected = offlineOnly,
                onClick = { offlineOnly = !offlineOnly },
                label = { Text("Offline") },
            )
            collections.forEach { col ->
                FilterChip(
                    selected = selectedCollectionId == col.id,
                    onClick = { selectedCollectionId = if (selectedCollectionId == col.id) null else col.id },
                    label = { Text(col.name) },
                )
            }
            MediaType.entries.forEach { type ->
                FilterChip(
                    selected = selectedType == type,
                    onClick = { selectedType = if (selectedType == type) null else type },
                    label = { Text(type.label) },
                )
            }
            LibraryStatus.entries.forEach { st ->
                FilterChip(
                    selected = selectedStatus == st,
                    onClick = { selectedStatus = if (selectedStatus == st) null else st },
                    label = { Text(st.label) },
                )
            }
        }

        if (filtered.isEmpty()) {
            SoraEmptyState(
                title = if (media.isEmpty()) "Your Sanctuary Awaits" else "No Matches Found",
                subtitle = if (media.isEmpty()) {
                    "Import CBZ, ZIP, EPUB, TXT, PDF, or video files — or add titles from Discover."
                } else {
                    "Try clearing a filter or searching with another term."
                },
                actionLabel = if (media.isEmpty()) "Import Media" else "Clear Filters",
                onAction = {
                    if (media.isEmpty()) onImportFile()
                    else {
                        query = ""; selectedType = null; selectedStatus = null
                        selectedCollectionId = null; favoritesOnly = false; offlineOnly = false
                    }
                },
            )
        } else {
            val isList = settings.libraryLayout == LibraryLayout.LIST || settings.libraryLayout == LibraryLayout.DETAILED_LIST
            if (isList) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val isSelected = item.id in selectedIds
                        LibraryListRow(
                            item = item,
                            detailed = settings.libraryLayout == LibraryLayout.DETAILED_LIST,
                            selected = isSelected,
                            onClick = {
                                if (isSelectionMode) {
                                    selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                } else onOpenMedia(item.id)
                            },
                            onLongClick = {
                                selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                            },
                        )
                    }
                }
            } else {
                val columns = when (settings.libraryLayout) {
                    LibraryLayout.COMPACT_GRID -> GridCells.Fixed(3)
                    LibraryLayout.ADAPTIVE_GRID -> GridCells.Adaptive(minSize = 148.dp)
                    else -> GridCells.Fixed(settings.gridColumns.coerceIn(2, 4))
                }
                LazyVerticalGrid(
                    columns = columns,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val isSelected = item.id in selectedIds
                        val progress = if (item.totalUnits > 0) item.completedUnits.toFloat() / item.totalUnits else 0f
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (isSelectionMode) {
                                            selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                        } else onOpenMedia(item.id)
                                    },
                                    onLongClick = {
                                        selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                    },
                                ),
                        ) {
                            Box {
                                SoraCoverArt(
                                    coverUri = item.coverUri,
                                    title = item.title,
                                    mediaType = MediaType.from(item.mediaType),
                                    aspectRatio = settings.coverAspectRatio,
                                    isFavorite = item.isFavorite,
                                    progressFraction = if (settings.showProgressOverlay) progress else 0f,
                                    showBadge = settings.showBadges,
                                )
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(32.dp))
                                    }
                                }
                            }
                            if (settings.libraryLayout != LibraryLayout.COVER_GRID) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    LibraryStatus.from(item.status).label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text("Layout", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LibraryLayout.entries.forEach { layout ->
                        FilterChip(
                            selected = settings.libraryLayout == layout,
                            onClick = { onChangeLayout(layout) },
                            label = { Text(layout.label) },
                            leadingIcon = { Icon(Icons.Outlined.GridView, null, Modifier.size(16.dp)) },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Sort Order", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                SortOption.entries.forEach { opt ->
                    val active = sortOption == opt
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(onClick = {
                                sortOption = opt
                                onChangeSort(opt)
                                showSortSheet = false
                            })
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            opt.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (active) Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    if (showNewColDialog) {
        AlertDialog(
            onDismissRequest = { showNewColDialog = false },
            title = { Text("New Collection") },
            text = {
                OutlinedTextField(
                    value = newColName,
                    onValueChange = { newColName = it },
                    label = { Text("Collection name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newColName.isNotBlank()) {
                        onCreateCollection(newColName.trim())
                        newColName = ""
                        showNewColDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewColDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryListRow(
    item: MediaEntity,
    detailed: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val visuals = LocalSoraVisuals.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else visuals.glassSurface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else visuals.glassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SoraCoverArt(
                coverUri = item.coverUri,
                title = item.title,
                mediaType = MediaType.from(item.mediaType),
                aspectRatio = 0.72f,
                showBadge = false,
                modifier = Modifier.width(if (detailed) 68.dp else 52.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val meta = buildString {
                    append(MediaType.from(item.mediaType).label)
                    append(" · ")
                    append(LibraryStatus.from(item.status).label)
                    if (item.totalUnits > 0) append(" · ${item.completedUnits}/${item.totalUnits}")
                }
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                if (detailed && item.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                val rating = if (item.personalRating > 0f) item.personalRating else item.externalRating
                if (rating > 0f) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Star, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(String.format("%.1f", rating), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
