package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.FormatUtils
import com.example.data.db.BookmarkEntity
import com.example.data.db.ChapterEntity
import com.example.data.db.CollectionEntity
import com.example.data.db.MediaCollectionCrossRef
import com.example.data.db.MediaEntity
import com.example.data.model.LibraryStatus
import com.example.data.model.MediaType
import com.example.ui.components.GlassCard
import com.example.ui.components.SoraCoverArt
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(
    media: MediaEntity?,
    chapters: List<ChapterEntity>,
    bookmarks: List<BookmarkEntity>,
    collections: List<CollectionEntity>,
    collectionRefs: List<MediaCollectionCrossRef>,
    onBack: () -> Unit,
    onOpenChapter: (MediaEntity, ChapterEntity) -> Unit,
    onToggleFavorite: (MediaEntity) -> Unit,
    onUpdateMedia: (MediaEntity) -> Unit,
    onPickCover: (MediaEntity) -> Unit,
    onToggleChapterDone: (ChapterEntity) -> Unit,
    onDeleteMedia: (String) -> Unit,
    onSetCollectionMember: (String, String, Boolean) -> Unit,
    onDeleteBookmark: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    if (media == null) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
            Text("Media item not found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val mediaType = MediaType.from(media.mediaType)
    var chapterQuery by remember { mutableStateOf("") }
    var reverseSort by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showCollectionsSheet by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val filteredChapters = remember(chapters, chapterQuery, reverseSort) {
        val base = if (chapterQuery.isBlank()) chapters
        else chapters.filter { it.title.contains(chapterQuery, true) }
        if (reverseSort) base.reversed() else base
    }

    val nextChapter = chapters.firstOrNull { !it.isCompleted } ?: chapters.firstOrNull()
    val hasProgress = media.lastOpenedAt > 0L || media.lastPageIndex > 0 || media.lastPositionMs > 0L
    val ctaLabel = when {
        mediaType.isVideo && hasProgress -> "Continue Watching"
        mediaType.isVideo -> "Start Watching"
        hasProgress -> "Continue Reading"
        else -> "Start Reading"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        // Backdrop Header
        item {
            Box(modifier = Modifier.fillMaxWidth().height(270.dp)) {
                val bgModel: Any? = when {
                    media.backdropUri.isNotBlank() -> media.backdropUri
                    media.coverUri.startsWith("http") -> media.coverUri
                    media.coverUri.isNotBlank() -> File(media.coverUri).takeIf { it.exists() }
                    else -> null
                }
                if (bgModel != null) {
                    AsyncImage(
                        model = bgModel,
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.4f),
                                    Color.Black.copy(alpha = 0.72f),
                                    MaterialTheme.colorScheme.background,
                                ),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { onPickCover(media) },
                            modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = "Change cover", tint = Color.White)
                        }
                        IconButton(
                            onClick = { showEditSheet = true },
                            modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit metadata", tint = Color.White)
                        }
                        IconButton(
                            onClick = { confirmDelete = true },
                            modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = Color.White)
                        }
                    }
                }

                // Cover + Core Meta Overlay
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    SoraCoverArt(
                        coverUri = media.coverUri,
                        title = media.title,
                        mediaType = mediaType,
                        aspectRatio = 0.68f,
                        showBadge = false,
                        modifier = Modifier.width(106.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            media.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (media.altTitle.isNotBlank()) {
                            Text(
                                media.altTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        val infoLine = listOfNotNull(
                            mediaType.label,
                            media.creator.takeIf { it.isNotBlank() } ?: media.studio.takeIf { it.isNotBlank() },
                            media.releaseYear.takeIf { it > 0 }?.toString(),
                            media.provider,
                        ).joinToString(" · ")
                        Text(infoLine, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 2)
                        val r = if (media.personalRating > 0f) media.personalRating else media.externalRating
                        if (r > 0f) {
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Star, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(String.format("%.1f / 10", r), style = MaterialTheme.typography.labelMedium, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Primary Actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { nextChapter?.let { onOpenChapter(media, it) } },
                    enabled = nextChapter != null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("details_primary_cta"),
                ) {
                    Icon(Icons.Outlined.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (nextChapter != null) ctaLabel else "No Local File", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onToggleFavorite(media) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(50.dp),
                ) {
                    Icon(
                        if (media.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (media.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
                OutlinedButton(
                    onClick = { showCollectionsSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(50.dp),
                ) {
                    Icon(Icons.Outlined.CollectionsBookmark, contentDescription = "Collections")
                }
            }
        }

        // Status Selector
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryStatus.entries.forEach { st ->
                    FilterChip(
                        selected = media.status == st.name,
                        onClick = { onUpdateMedia(media.copy(status = st.name)) },
                        label = { Text(st.label) },
                    )
                }
            }
        }

        // Description & Genres & Notes
        if (media.description.isNotBlank() || media.genresCsv.isNotBlank() || media.notes.isNotBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    if (media.description.isNotBlank()) {
                        Text(media.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    if (media.genresCsv.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            media.genresCsv.split(",").filter { it.isNotBlank() }.forEach { g ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                ) {
                                    Text(g.trim(), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                    }
                    if (media.notes.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Notes", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(media.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Bookmarks
        if (bookmarks.isNotEmpty()) {
            item {
                Text(
                    "Bookmarks (${bookmarks.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            items(bookmarks, key = { it.id }) { bm ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Bookmark, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bm.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(bm.chapterTitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Remove bookmark", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Chapters / Episodes header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (mediaType.isVideo) "Episodes (${chapters.size})" else "Chapters (${chapters.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { reverseSort = !reverseSort }) {
                    Icon(Icons.Outlined.SwapVert, contentDescription = "Reverse order")
                }
            }
            if (chapters.size > 3) {
                OutlinedTextField(
                    value = chapterQuery,
                    onValueChange = { chapterQuery = it },
                    placeholder = { Text("Search chapters…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }

        if (filteredChapters.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        "No local chapters or video files attached yet. Metadata from ${media.provider} is saved for tracking.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(filteredChapters, key = { it.id }) { ch ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenChapter(media, ch) },
                ) {
                    Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                ch.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = if (ch.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = buildString {
                                append(ch.fileFormat.ifBlank { "LOCAL" })
                                if (ch.pageCount > 0 && !mediaType.isVideo) append(" · ${ch.pageCount} pages")
                                if (ch.durationMs > 0) append(" · ${FormatUtils.formatDuration(ch.durationMs)}")
                                if (ch.sizeBytes > 0) append(" · ${FormatUtils.formatBytes(ch.sizeBytes)}")
                            }
                            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onToggleChapterDone(ch) }) {
                            Icon(
                                if (ch.isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = "Toggle completed",
                                tint = if (ch.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditSheet) {
        var editTitle by remember { mutableStateOf(media.title) }
        var editCreator by remember { mutableStateOf(media.creator) }
        var editTags by remember { mutableStateOf(media.tagsCsv) }
        var editNotes by remember { mutableStateOf(media.notes) }
        var editRating by remember { mutableFloatStateOf(media.personalRating) }

        ModalBottomSheet(
            onDismissRequest = { showEditSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Edit Metadata", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = editCreator, onValueChange = { editCreator = it }, label = { Text("Creator / Author") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = editTags, onValueChange = { editTags = it }, label = { Text("Tags (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = editNotes, onValueChange = { editNotes = it }, label = { Text("Personal Notes") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Text("Personal Rating: ${String.format("%.1f", editRating)} / 10", style = MaterialTheme.typography.labelMedium)
                Slider(value = editRating, onValueChange = { editRating = it }, valueRange = 0f..10f, steps = 19)
                Button(
                    onClick = {
                        onUpdateMedia(
                            media.copy(
                                title = editTitle.ifBlank { media.title },
                                creator = editCreator,
                                tagsCsv = editTags,
                                notes = editNotes,
                                personalRating = editRating,
                            ),
                        )
                        showEditSheet = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Save Changes") }
            }
        }
    }

    if (showCollectionsSheet) {
        val currentCols = collectionRefs.filter { it.mediaId == media.id }.map { it.collectionId }.toSet()
        AlertDialog(
            onDismissRequest = { showCollectionsSheet = false },
            title = { Text("Collections") },
            text = {
                if (collections.isEmpty()) {
                    Text("Create a collection from the Library screen first.")
                } else {
                    Column {
                        collections.forEach { col ->
                            val checked = col.id in currentCols
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSetCollectionMember(media.id, col.id, !checked) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = checked, onCheckedChange = { onSetCollectionMember(media.id, col.id, it) })
                                Spacer(Modifier.width(8.dp))
                                Text(col.name, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCollectionsSheet = false }) { Text("Done") }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove from Library?") },
            text = { Text("This removes \"${media.title}\" and its reading progress from Sora.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDeleteMedia(media.id)
                    onBack()
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}
