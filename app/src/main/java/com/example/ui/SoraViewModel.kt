package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.AppContainer
import com.example.core.DiscoverItem
import com.example.data.db.CollectionEntity
import com.example.data.db.DownloadEntity
import com.example.data.db.HistoryEntity
import com.example.data.db.MediaCollectionCrossRef
import com.example.data.db.MediaEntity
import com.example.data.db.ProviderConfigEntity
import com.example.data.db.SearchHistoryEntity
import com.example.data.model.HomeSection
import com.example.data.model.LibraryStatus
import com.example.data.model.MediaType
import com.example.data.prefs.SoraSettings
import com.example.data.repository.BackupPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface DiscoverStatus {
    data object Idle : DiscoverStatus
    data object Loading : DiscoverStatus
    data object Success : DiscoverStatus
    data class Error(val message: String) : DiscoverStatus
}

data class DiscoverUiState(
    val query: String = "",
    val mediaFilter: String = "ALL", // ALL, MANGA, NOVEL, ANIME
    val providerFilter: String = "ANILIST", // ANILIST or provider config id
    val items: List<DiscoverItem> = emptyList(),
    val page: Int = 1,
    val hasNextPage: Boolean = false,
    val isLoadingMore: Boolean = false,
    val status: DiscoverStatus = DiscoverStatus.Idle,
)

class SoraViewModel(val container: AppContainer) : ViewModel() {
    val repository = container.repository
    val importer = container.importer
    val preferences = container.preferences
    val catalogClient = container.catalogClient

    val settings: StateFlow<SoraSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SoraSettings())

    val allMedia: StateFlow<List<MediaEntity>> = repository.allMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val collections: StateFlow<List<CollectionEntity>> = repository.allCollections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val collectionRefs: StateFlow<List<MediaCollectionCrossRef>> = repository.allCollectionRefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntity>> = repository.allHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = repository.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloads: StateFlow<List<DownloadEntity>> = repository.downloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val providers: StateFlow<List<ProviderConfigEntity>> = repository.providers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _discoverState = MutableStateFlow(DiscoverUiState())
    val discoverState: StateFlow<DiscoverUiState> = _discoverState.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _backupPreview = MutableStateFlow<BackupPreview?>(null)
    val backupPreview: StateFlow<BackupPreview?> = _backupPreview.asStateFlow()

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    private var discoverJob: Job? = null

    init {
        refreshStorageUsage()
        loadDiscover(immediate = true)
    }

    fun showMessage(text: String) {
        _message.value = text
    }

    fun clearMessage() {
        _message.value = null
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            _storageBytes.value = importer.computeStorageUsageBytes()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            importer.clearCoverCache()
            refreshStorageUsage()
            showMessage("Cache cleared")
        }
    }

    // --- Settings ---
    fun updateSettings(block: (SoraSettings) -> SoraSettings) {
        viewModelScope.launch { preferences.update(block) }
    }

    fun resetSettings() {
        viewModelScope.launch {
            preferences.resetAll()
            showMessage("Preferences reset to defaults")
        }
    }

    fun toggleHomeSectionVisibility(section: HomeSection) {
        updateSettings { s ->
            val next = if (section.key in s.hiddenHomeSections) s.hiddenHomeSections - section.key
            else s.hiddenHomeSections + section.key
            s.copy(hiddenHomeSections = next)
        }
    }

    fun moveHomeSection(section: HomeSection, delta: Int) {
        updateSettings { s ->
            val list = s.homeSectionOrder.toMutableList()
            val idx = list.indexOf(section)
            if (idx == -1) return@updateSettings s
            val target = (idx + delta).coerceIn(0, list.lastIndex)
            if (target == idx) return@updateSettings s
            list.removeAt(idx)
            list.add(target, section)
            s.copy(homeSectionOrder = list)
        }
    }

    // --- Imports ---
    fun importDocument(uri: Uri, type: MediaType? = null, onImported: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val result = importer.importDocumentUri(uri, type)
            result.onSuccess { (media, chapter) ->
                repository.saveImported(media, chapter)
                refreshStorageUsage()
                showMessage("Imported \"${media.title}\"")
                onImported?.invoke(media.id)
            }.onFailure { err ->
                showMessage("Import failed: ${err.message ?: "Unsupported file"}")
            }
        }
    }

    fun importImages(uris: List<Uri>, title: String, type: MediaType = MediaType.COMIC) {
        viewModelScope.launch {
            importer.importImagesAsChapter(uris, title, type).onSuccess { (media, chapter) ->
                repository.saveImported(media, chapter)
                refreshStorageUsage()
                showMessage("Imported ${chapter.pageCount} pages as \"${media.title}\"")
            }.onFailure { err ->
                showMessage("Image import failed: ${err.message}")
            }
        }
    }

    fun updateCustomCover(media: MediaEntity, uri: Uri) {
        viewModelScope.launch {
            importer.saveCustomCover(uri, media.id).onSuccess { path ->
                repository.updateMedia(media.copy(coverUri = path))
                refreshStorageUsage()
                showMessage("Cover updated")
            }.onFailure {
                showMessage("Could not update cover: ${it.message}")
            }
        }
    }

    // --- Discover (AniList / OPDS) ---
    fun setDiscoverQuery(query: String) {
        _discoverState.update { it.copy(query = query) }
        loadDiscover(immediate = false)
    }

    fun setDiscoverMediaFilter(filter: String) {
        _discoverState.update { it.copy(mediaFilter = filter) }
        loadDiscover(immediate = true)
    }

    fun setDiscoverProviderFilter(providerId: String) {
        _discoverState.update { it.copy(providerFilter = providerId) }
        loadDiscover(immediate = true)
    }

    fun loadDiscover(immediate: Boolean = true, loadMore: Boolean = false) {
        val current = _discoverState.value
        if (loadMore && (!current.hasNextPage || current.isLoadingMore)) return
        discoverJob?.cancel()
        discoverJob = viewModelScope.launch {
            if (!immediate) delay(420)
            val state = _discoverState.value
            val targetPage = if (loadMore) state.page + 1 else 1
            if (loadMore) {
                _discoverState.update { it.copy(isLoadingMore = true) }
            } else {
                _discoverState.update { it.copy(status = DiscoverStatus.Loading, page = 1) }
            }

            if (state.query.isNotBlank() && !loadMore) {
                repository.recordSearchQuery(state.query, state.mediaFilter)
            }

            if (state.providerFilter == "ANILIST") {
                val res = catalogClient.searchAniList(
                    query = state.query,
                    mediaFilter = state.mediaFilter,
                    page = targetPage,
                )
                res.onSuccess { dp ->
                    _discoverState.update { s ->
                        s.copy(
                            items = if (loadMore) s.items + dp.items else dp.items,
                            page = dp.page,
                            hasNextPage = dp.hasNextPage,
                            isLoadingMore = false,
                            status = DiscoverStatus.Success,
                        )
                    }
                }.onFailure { err ->
                    _discoverState.update {
                        it.copy(
                            isLoadingMore = false,
                            status = if (loadMore) DiscoverStatus.Success else DiscoverStatus.Error(err.message ?: "Unable to reach AniList"),
                        )
                    }
                    if (loadMore) showMessage("Pagination failed: ${err.message}")
                }
            } else {
                val prov = providers.value.firstOrNull { it.id == state.providerFilter }
                if (prov == null) {
                    _discoverState.update { it.copy(status = DiscoverStatus.Error("Provider not found.")) }
                    return@launch
                }
                if (prov.type == "OPDS") {
                    catalogClient.fetchOpdsFeed(prov).onSuccess { items ->
                        val filtered = if (state.query.isBlank()) items
                        else items.filter {
                            it.title.contains(state.query, ignoreCase = true) ||
                                it.creator.contains(state.query, ignoreCase = true)
                        }
                        _discoverState.update {
                            it.copy(items = filtered, hasNextPage = false, isLoadingMore = false, status = DiscoverStatus.Success)
                        }
                    }.onFailure { err ->
                        _discoverState.update { it.copy(isLoadingMore = false, status = DiscoverStatus.Error(err.message ?: "OPDS fetch failed")) }
                    }
                } else {
                    catalogClient.testProviderConnection(prov).onSuccess { msg ->
                        _discoverState.update { it.copy(items = emptyList(), isLoadingMore = false, status = DiscoverStatus.Error("$msg. Add direct catalog browsing credentials or import files via Local Files.")) }
                    }.onFailure { err ->
                        _discoverState.update { it.copy(isLoadingMore = false, status = DiscoverStatus.Error(err.message ?: "Connection failed")) }
                    }
                }
            }
        }
    }

    fun addDiscoverItemToLibrary(item: DiscoverItem) {
        viewModelScope.launch {
            val existing = repository.findByExternal(item.provider, item.externalId)
            if (existing != null) {
                showMessage("\"${item.title}\" is already in your library")
                return@launch
            }
            val now = System.currentTimeMillis()
            val media = MediaEntity(
                id = UUID.randomUUID().toString(),
                title = item.title,
                altTitle = item.altTitle,
                description = item.description,
                mediaType = item.mediaType.name,
                status = LibraryStatus.PLANNED.name,
                coverUri = item.coverUrl,
                backdropUri = item.backdropUrl,
                genresCsv = item.genres.joinToString(","),
                creator = item.creator,
                studio = item.studio,
                provider = item.provider,
                externalId = item.externalId,
                externalRating = item.rating,
                releaseYear = item.year,
                totalUnits = item.totalUnits,
                isDownloaded = false,
                addedAt = now,
                updatedAt = now,
            )
            repository.upsertMedia(media)
            showMessage("Added \"${item.title}\" to Library")
        }
    }

    // --- Library mutations ---
    fun toggleFavorite(media: MediaEntity) {
        viewModelScope.launch {
            repository.updateMedia(media.copy(isFavorite = !media.isFavorite))
        }
    }

    fun updateMedia(media: MediaEntity) {
        viewModelScope.launch { repository.updateMedia(media) }
    }

    fun deleteMedia(id: String) {
        viewModelScope.launch {
            repository.deleteMedia(id)
            refreshStorageUsage()
            showMessage("Removed from library")
        }
    }

    fun batchStatus(ids: Set<String>, status: LibraryStatus) {
        viewModelScope.launch {
            repository.batchUpdateStatus(ids.toList(), status.name)
            showMessage("Updated ${ids.size} items to ${status.label}")
        }
    }

    fun batchFavorite(ids: Set<String>, favorite: Boolean) {
        viewModelScope.launch {
            repository.batchUpdateFavorite(ids.toList(), favorite)
            showMessage(if (favorite) "Favorited ${ids.size} items" else "Unfavorited ${ids.size} items")
        }
    }

    fun batchDelete(ids: Set<String>) {
        viewModelScope.launch {
            repository.deleteMediaBatch(ids.toList())
            showMessage("Removed ${ids.size} items")
        }
    }

    // --- Collections ---
    fun createCollection(name: String, description: String = "", pinned: Boolean = false) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createCollection(name, description, pinned)
            showMessage("Collection \"$name\" created")
        }
    }

    fun toggleCollectionPinned(col: CollectionEntity) {
        viewModelScope.launch { repository.toggleCollectionPinned(col) }
    }

    fun deleteCollection(id: String) {
        viewModelScope.launch { repository.deleteCollection(id) }
    }

    fun setMediaInCollection(mediaId: String, colId: String, member: Boolean) {
        viewModelScope.launch { repository.setMediaInCollection(mediaId, colId, member) }
    }

    // --- Providers ---
    fun saveProvider(config: ProviderConfigEntity) {
        viewModelScope.launch {
            repository.upsertProvider(config)
            showMessage("Saved ${config.name}")
        }
    }

    fun testProvider(config: ProviderConfigEntity) {
        viewModelScope.launch {
            val res = catalogClient.testProviderConnection(config)
            val statusText = res.getOrElse { "Failed: ${it.message}" }
            repository.upsertProvider(config.copy(lastStatus = statusText, lastCheckedAt = System.currentTimeMillis()))
            showMessage(statusText)
        }
    }

    fun deleteProvider(id: String) {
        viewModelScope.launch { repository.deleteProvider(id) }
    }

    // --- History ---
    fun deleteHistory(id: String) {
        viewModelScope.launch { repository.deleteHistory(id) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            showMessage("History cleared")
        }
    }

    fun deleteSearchQuery(q: String) {
        viewModelScope.launch { repository.deleteSearchQuery(q) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { repository.clearSearchHistory() }
    }

    // --- Downloads ---
    fun deleteDownload(id: String) {
        viewModelScope.launch { repository.deleteDownload(id) }
    }

    fun clearFinishedDownloads() {
        viewModelScope.launch { repository.clearFinishedDownloads() }
    }

    // --- Backup ---
    fun exportBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            repository.writeBackupToUri(context, uri).onSuccess { bytes ->
                showMessage("Backup exported (${bytes / 1024} KB)")
            }.onFailure { err ->
                showMessage("Export failed: ${err.message}")
            }
        }
    }

    fun previewBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            repository.previewBackupFromUri(context, uri).onSuccess { preview ->
                _backupPreview.value = preview
            }.onFailure { err ->
                showMessage("Invalid backup: ${err.message}")
            }
        }
    }

    fun dismissBackupPreview() {
        _backupPreview.value = null
    }

    fun applyBackup(replaceExisting: Boolean) {
        val preview = _backupPreview.value ?: return
        viewModelScope.launch {
            repository.applyBackup(preview.rawJson, replaceExisting).onSuccess { count ->
                _backupPreview.value = null
                showMessage("Restored $count media items")
            }.onFailure { err ->
                showMessage("Restore failed: ${err.message}")
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SoraViewModel(container) as T
                }
            }
    }
}
