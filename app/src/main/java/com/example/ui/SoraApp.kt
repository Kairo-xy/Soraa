package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.ChapterEntity
import com.example.data.db.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.TopDestination
import com.example.ui.components.FloatingGlassBottomBar
import com.example.ui.components.icon
import com.example.ui.screens.ComicReaderScreen
import com.example.ui.screens.DetailsScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.NovelReaderScreen
import com.example.ui.screens.ProvidersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.SoraTheme
import kotlinx.coroutines.launch

private sealed interface SoraRoute {
    data class Tab(val tab: TopDestination) : SoraRoute
    data class Details(val mediaId: String) : SoraRoute
    data class Reader(val media: MediaEntity, val chapter: ChapterEntity) : SoraRoute
    data object History : SoraRoute
    data object Settings : SoraRoute
    data object Providers : SoraRoute
}

@Composable
fun SoraApp(vm: SoraViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by vm.settings.collectAsStateWithLifecycle()
    val allMedia by vm.allMedia.collectAsStateWithLifecycle()
    val collections by vm.collections.collectAsStateWithLifecycle()
    val collectionRefs by vm.collectionRefs.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val searchHistory by vm.searchHistory.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val providers by vm.providers.collectAsStateWithLifecycle()
    val discoverState by vm.discoverState.collectAsStateWithLifecycle()
    val storageBytes by vm.storageBytes.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val backupPreview by vm.backupPreview.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(TopDestination.HOME) }
    var route by remember { mutableStateOf<SoraRoute>(SoraRoute.Tab(TopDestination.HOME)) }
    var coverTargetMedia by remember { mutableStateOf<MediaEntity?>(null) }

    val fileImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.importDocument(uri)
    }
    val imageImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.importImages(uris, "Imported Chapter")
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        val target = coverTargetMedia
        if (uri != null && target != null) vm.updateCustomCover(target, uri)
        coverTargetMedia = null
    }
    val backupExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) vm.exportBackup(context, uri)
    }
    val backupImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.previewBackup(context, uri)
    }

    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message!!)
            vm.clearMessage()
        }
    }

    val openTab: (TopDestination) -> Unit = { tab ->
        currentTab = tab
        route = SoraRoute.Tab(tab)
    }
    val launchImportFile = {
        fileImporter.launch(arrayOf("*/*"))
    }
    val launchImportImages = {
        imageImporter.launch(arrayOf("image/*"))
    }

    SoraTheme(
        themeMode = settings.themeMode,
        accentPreset = settings.accentPreset,
        cornerRadiusDp = settings.cornerRadiusDp,
        glassOpacity = settings.glassOpacity,
        fontScale = settings.fontScale,
        reducedMotion = settings.reducedMotion,
        reducedTransparency = settings.reducedTransparency,
        gradientAccent = settings.gradientAccent,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            val isExpanded = maxWidth >= 700.dp
            val isTopLevel = route is SoraRoute.Tab

            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpanded && isTopLevel) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight().statusBarsPadding(),
                    ) {
                        TopDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { openTab(dest) },
                                icon = { Icon(dest.icon(selected), contentDescription = dest.label) },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(targetState = route, label = "sora_route") { r ->
                        when (r) {
                            is SoraRoute.Tab -> when (r.tab) {
                                TopDestination.HOME -> HomeScreen(
                                    media = allMedia,
                                    collections = collections,
                                    collectionRefs = collectionRefs,
                                    downloads = downloads,
                                    settings = settings,
                                    storageBytes = storageBytes,
                                    onOpenMedia = { id -> route = SoraRoute.Details(id) },
                                    onOpenSearch = { openTab(TopDestination.DISCOVER) },
                                    onImportFile = launchImportFile,
                                    onImportImages = launchImportImages,
                                    onGoDiscover = { openTab(TopDestination.DISCOVER) },
                                    onGoLibrary = { openTab(TopDestination.LIBRARY) },
                                    onGoDownloads = { openTab(TopDestination.DOWNLOADS) },
                                    onToggleSection = vm::toggleHomeSectionVisibility,
                                    onMoveSection = vm::moveHomeSection,
                                )
                                TopDestination.LIBRARY -> LibraryScreen(
                                    media = allMedia,
                                    collections = collections,
                                    collectionRefs = collectionRefs,
                                    settings = settings,
                                    onOpenMedia = { id -> route = SoraRoute.Details(id) },
                                    onImportFile = launchImportFile,
                                    onChangeLayout = { l -> vm.updateSettings { it.copy(libraryLayout = l) } },
                                    onChangeSort = { s -> vm.updateSettings { it.copy(defaultSort = s) } },
                                    onCreateCollection = { name -> vm.createCollection(name) },
                                    onBatchStatus = vm::batchStatus,
                                    onBatchFavorite = vm::batchFavorite,
                                    onBatchDelete = vm::batchDelete,
                                )
                                TopDestination.DISCOVER -> DiscoverScreen(
                                    state = discoverState,
                                    library = allMedia,
                                    providers = providers,
                                    searchHistory = searchHistory,
                                    onQueryChange = vm::setDiscoverQuery,
                                    onSelectMediaFilter = vm::setDiscoverMediaFilter,
                                    onSelectProvider = vm::setDiscoverProviderFilter,
                                    onRetry = { vm.loadDiscover(immediate = true) },
                                    onLoadMore = { vm.loadDiscover(immediate = true, loadMore = true) },
                                    onAddToLibrary = vm::addDiscoverItemToLibrary,
                                    onClearSearchHistory = vm::clearSearchHistory,
                                )
                                TopDestination.DOWNLOADS -> DownloadsScreen(
                                    downloads = downloads,
                                    offlineMedia = allMedia.filter { it.isDownloaded },
                                    storageBytes = storageBytes,
                                    onOpenMedia = { id -> route = SoraRoute.Details(id) },
                                    onImportFile = launchImportFile,
                                    onDeleteDownload = vm::deleteDownload,
                                    onClearFinished = vm::clearFinishedDownloads,
                                    onClearCache = vm::clearCache,
                                )
                                TopDestination.MORE -> MoreScreen(
                                    mediaCount = allMedia.size,
                                    historyCount = history.size,
                                    providers = providers,
                                    collections = collections,
                                    storageBytes = storageBytes,
                                    onOpenHistory = { route = SoraRoute.History },
                                    onOpenSettings = { route = SoraRoute.Settings },
                                    onOpenProviders = { route = SoraRoute.Providers },
                                    onOpenSearch = { openTab(TopDestination.DISCOVER) },
                                    onImportFile = launchImportFile,
                                    onExportBackup = { backupExporter.launch("sora-backup-v1.json") },
                                    onImportBackup = { backupImporter.launch(arrayOf("application/json", "*/*")) },
                                    onCreateCollection = { name -> vm.createCollection(name) },
                                )
                            }

                            is SoraRoute.Details -> {
                                val media by vm.repository.observeMedia(r.mediaId).collectAsStateWithLifecycle(initialValue = null)
                                val chapters by vm.repository.observeChapters(r.mediaId).collectAsStateWithLifecycle(initialValue = emptyList())
                                val bookmarks by vm.repository.observeBookmarks(r.mediaId).collectAsStateWithLifecycle(initialValue = emptyList())
                                DetailsScreen(
                                    media = media,
                                    chapters = chapters,
                                    bookmarks = bookmarks,
                                    collections = collections,
                                    collectionRefs = collectionRefs,
                                    onBack = { route = SoraRoute.Tab(currentTab) },
                                    onOpenChapter = { m, ch -> route = SoraRoute.Reader(m, ch) },
                                    onToggleFavorite = vm::toggleFavorite,
                                    onUpdateMedia = vm::updateMedia,
                                    onPickCover = { target ->
                                        coverTargetMedia = target
                                        coverPicker.launch(
                                            androidx.activity.result.PickVisualMediaRequest(
                                                ActivityResultContracts.PickVisualMedia.ImageOnly,
                                            ),
                                        )
                                    },
                                    onToggleChapterDone = { ch ->
                                        scope.launch { vm.repository.setChapterCompleted(ch.id, !ch.isCompleted) }
                                    },
                                    onDeleteMedia = vm::deleteMedia,
                                    onSetCollectionMember = vm::setMediaInCollection,
                                    onDeleteBookmark = { bmId -> scope.launch { vm.repository.deleteBookmark(bmId) } },
                                )
                            }

                            is SoraRoute.Reader -> {
                                val fmt = r.chapter.fileFormat.uppercase()
                                val type = MediaType.from(r.media.mediaType)
                                when {
                                    fmt == "VIDEO" || type.isVideo -> VideoPlayerScreen(
                                        media = r.media,
                                        chapter = r.chapter,
                                        importer = vm.importer,
                                        settings = settings,
                                        onSaveProgress = { pos, dur ->
                                            scope.launch { vm.repository.saveVideoProgress(r.media.id, r.chapter.id, pos, dur) }
                                        },
                                        onBack = { route = SoraRoute.Details(r.media.id) },
                                    )
                                    fmt in setOf("EPUB", "TXT", "HTML", "HTM") || type.isNovel -> NovelReaderScreen(
                                        media = r.media,
                                        chapter = r.chapter,
                                        importer = vm.importer,
                                        settings = settings,
                                        onUpdateSettings = vm::updateSettings,
                                        onSaveProgress = { sec, scroll, total, done ->
                                            scope.launch { vm.repository.saveReadingProgress(r.media.id, r.chapter.id, sec, scroll, total, done) }
                                        },
                                        onBookmark = { sec, label ->
                                            scope.launch {
                                                vm.repository.addBookmark(r.media.id, r.chapter.id, r.chapter.title, sec, label = label)
                                                vm.showMessage("Bookmark saved")
                                            }
                                        },
                                        onHighlight = { snippet, note ->
                                            scope.launch {
                                                vm.repository.addHighlight(r.media.id, r.chapter.id, snippet, note)
                                                vm.showMessage("Highlight saved")
                                            }
                                        },
                                        onBack = { route = SoraRoute.Details(r.media.id) },
                                    )
                                    else -> ComicReaderScreen(
                                        media = r.media,
                                        chapter = r.chapter,
                                        importer = vm.importer,
                                        settings = settings,
                                        onUpdateSettings = vm::updateSettings,
                                        onSaveProgress = { page, scroll, total, done ->
                                            scope.launch { vm.repository.saveReadingProgress(r.media.id, r.chapter.id, page, scroll, total, done) }
                                        },
                                        onBookmark = { page ->
                                            scope.launch {
                                                vm.repository.addBookmark(r.media.id, r.chapter.id, r.chapter.title, page)
                                                vm.showMessage("Page ${page + 1} bookmarked")
                                            }
                                        },
                                        onBack = { route = SoraRoute.Details(r.media.id) },
                                    )
                                }
                            }

                            is SoraRoute.History -> HistoryScreen(
                                history = history,
                                onBack = { route = SoraRoute.Tab(TopDestination.MORE) },
                                onOpenMedia = { id -> route = SoraRoute.Details(id) },
                                onDeleteEntry = vm::deleteHistory,
                                onClearAll = vm::clearHistory,
                            )

                            is SoraRoute.Settings -> SettingsScreen(
                                settings = settings,
                                storageBytes = storageBytes,
                                onUpdateSettings = vm::updateSettings,
                                onClearCache = vm::clearCache,
                                onResetSettings = vm::resetSettings,
                                onBack = { route = SoraRoute.Tab(TopDestination.MORE) },
                            )

                            is SoraRoute.Providers -> ProvidersScreen(
                                providers = providers,
                                onSave = vm::saveProvider,
                                onTest = vm::testProvider,
                                onDelete = vm::deleteProvider,
                                onBack = { route = SoraRoute.Tab(TopDestination.MORE) },
                            )
                        }
                    }

                    if (isTopLevel && !isExpanded) {
                        FloatingGlassBottomBar(
                            current = currentTab,
                            hapticsEnabled = settings.hapticsEnabled,
                            onSelect = openTab,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (isTopLevel && !isExpanded) 86.dp else 18.dp),
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Backup Restore Preview Dialog
        val preview = backupPreview
        if (preview != null) {
            AlertDialog(
                onDismissRequest = vm::dismissBackupPreview,
                title = { Text("Restore Sora Backup") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Schema v${preview.schemaVersion} · App ${preview.appVersion}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text("• ${preview.mediaCount} media items")
                        Text("• ${preview.chapterCount} chapters / episodes")
                        Text("• ${preview.collectionCount} collections")
                        Text("• ${preview.bookmarkCount} bookmarks & ${preview.highlightCount} highlights")
                        Text("• ${preview.providerCount} server entries (secrets excluded)")
                    }
                },
                confirmButton = {
                    TextButton(onClick = { vm.applyBackup(replaceExisting = false) }) { Text("Merge") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { vm.applyBackup(replaceExisting = true) }) {
                            Text("Replace", color = MaterialTheme.colorScheme.error)
                        }
                        TextButton(onClick = vm::dismissBackupPreview) { Text("Cancel") }
                    }
                },
            )
        }
    }
}
