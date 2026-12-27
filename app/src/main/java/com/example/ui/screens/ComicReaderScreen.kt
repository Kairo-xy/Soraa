package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalMediaImporter
import com.example.core.NaturalSort
import com.example.data.db.ChapterEntity
import com.example.data.db.MediaEntity
import com.example.data.model.ComicReadingMode
import com.example.data.prefs.SoraSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface ComicPageSource {
    data class ZipEntry(val file: File, val entryName: String) : ComicPageSource
    data class LocalFile(val file: File) : ComicPageSource
    data class PdfPage(val file: File, val pageIndex: Int) : ComicPageSource
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComicReaderScreen(
    media: MediaEntity,
    chapter: ChapterEntity,
    importer: LocalMediaImporter,
    settings: SoraSettings,
    onUpdateSettings: ((SoraSettings) -> SoraSettings) -> Unit,
    onSaveProgress: (page: Int, scroll: Int, totalPages: Int, completed: Boolean) -> Unit,
    onBookmark: (page: Int) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var showHud by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    var currentPage by remember(chapter.id) { mutableIntStateOf(chapter.lastPage.coerceAtLeast(0)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Bounded LRU cache (~24 MB max) for smooth scrolling on 4GB devices
    val pageCache = remember(chapter.id) {
        val maxKb = 24 * 1024
        object : LruCache<Int, Bitmap>(maxKb) {
            override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount / 1024
        }
    }

    val pages by produceState<List<ComicPageSource>?>(initialValue = null, chapter.id, chapter.sourceUri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val src = File(chapter.sourceUri)
                when (chapter.fileFormat.uppercase()) {
                    "CBZ", "ZIP" -> {
                        if (!src.exists()) error("Archive file no longer exists on device.")
                        importer.listComicEntries(src).map { ComicPageSource.ZipEntry(src, it) }
                    }
                    "IMAGE_SET" -> {
                        if (!src.exists() || !src.isDirectory) error("Image folder is missing.")
                        src.listFiles()
                            ?.filter { it.isFile && NaturalSort.isImageEntry(it.name) }
                            ?.sortedWith { a, b -> NaturalSort.compare(a.name, b.name) }
                            ?.map { ComicPageSource.LocalFile(it) }
                            ?: emptyList()
                    }
                    "IMAGE" -> listOf(ComicPageSource.LocalFile(src))
                    "PDF" -> {
                        if (!src.exists()) error("PDF file is missing.")
                        val pfd = ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY)
                        val count = pfd.use { PdfRenderer(it).use { r -> r.pageCount } }
                        (0 until count).map { ComicPageSource.PdfPage(src, it) }
                    }
                    else -> {
                        if (src.isDirectory) {
                            src.listFiles()?.filter { NaturalSort.isImageEntry(it.name) }
                                ?.sortedWith { a, b -> NaturalSort.compare(a.name, b.name) }
                                ?.map { ComicPageSource.LocalFile(it) } ?: emptyList()
                        } else emptyList()
                    }
                }
            }.getOrElse {
                errorMsg = it.message ?: "Unable to open comic file."
                emptyList()
            }
        }
    }

    val totalPages = pages?.size ?: 0
    val persistAndBack = {
        if (totalPages > 0) {
            val done = currentPage >= totalPages - 1
            onSaveProgress(currentPage, 0, totalPages, done)
        }
        onBack()
    }
    BackHandler(onBack = persistAndBack)

    DisposableEffect(chapter.id) {
        onDispose {
            if (totalPages > 0) {
                onSaveProgress(currentPage, 0, totalPages, currentPage >= totalPages - 1)
            }
            pageCache.evictAll()
        }
    }

    val bgColor = if (settings.comicBackgroundBlack) Color.Black else Color(0xFF16161D)
    val isVertical = settings.comicMode == ComicReadingMode.VERTICAL_WEBTOON ||
        settings.comicMode == ComicReadingMode.CONTINUOUS_VERTICAL

    Box(modifier = Modifier.fillMaxSize().background(bgColor)) {
        when {
            pages == null -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            errorMsg != null || pages!!.isEmpty() -> {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        errorMsg ?: "No readable pages found in this file.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                    )
                }
            }
            isVertical -> {
                val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0)))
                LaunchedEffect(listState.firstVisibleItemIndex) {
                    currentPage = listState.firstVisibleItemIndex
                }
                val spacing = if (settings.comicMode == ComicReadingMode.VERTICAL_WEBTOON) 0.dp else settings.comicPageSpacingDp.dp
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(settings.comicTapZonesEnabled) {
                            detectTapGestures { showHud = !showHud }
                        },
                    verticalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    itemsIndexed(pages!!, key = { idx, _ -> idx }) { idx, source ->
                        ComicPageImage(
                            source = source,
                            index = idx,
                            cache = pageCache,
                            importer = importer,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            else -> {
                val reverse = settings.comicMode == ComicReadingMode.RIGHT_TO_LEFT
                val pagerState = rememberPagerState(
                    initialPage = currentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0)),
                    pageCount = { totalPages },
                )
                LaunchedEffect(pagerState.currentPage) {
                    currentPage = pagerState.currentPage
                }
                var zoom by remember { mutableFloatStateOf(1f) }
                var offsetX by remember { mutableFloatStateOf(0f) }
                var offsetY by remember { mutableFloatStateOf(0f) }

                HorizontalPager(
                    state = pagerState,
                    reverseLayout = reverse,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, z, _ ->
                                val nextZoom = (zoom * z).coerceIn(1f, 3.5f)
                                zoom = nextZoom
                                if (nextZoom > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f; offsetY = 0f
                                }
                            }
                        }
                        .pointerInput(settings.comicTapZonesEnabled, reverse, totalPages) {
                            detectTapGestures(
                                onDoubleTap = {
                                    zoom = if (zoom > 1.2f) 1f else 2f
                                    offsetX = 0f; offsetY = 0f
                                },
                                onTap = { tap ->
                                    if (!settings.comicTapZonesEnabled) {
                                        showHud = !showHud
                                        return@detectTapGestures
                                    }
                                    val w = size.width
                                    when {
                                        tap.x < w * 0.28f -> scope.launch {
                                            val target = if (reverse) pagerState.currentPage + 1 else pagerState.currentPage - 1
                                            if (target in 0 until totalPages) pagerState.animateScrollToPage(target)
                                        }
                                        tap.x > w * 0.72f -> scope.launch {
                                            val target = if (reverse) pagerState.currentPage - 1 else pagerState.currentPage + 1
                                            if (target in 0 until totalPages) pagerState.animateScrollToPage(target)
                                        }
                                        else -> showHud = !showHud
                                    }
                                },
                            )
                        },
                ) { pageIdx ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = zoom,
                                scaleY = zoom,
                                translationX = offsetX,
                                translationY = offsetY,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        ComicPageImage(
                            source = pages!![pageIdx],
                            index = pageIdx,
                            cache = pageCache,
                            importer = importer,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        // Top Overlay Bar
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = persistAndBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(media.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(chapter.title, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
                    }
                    IconButton(onClick = { onBookmark(currentPage) }) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Bookmark page", tint = Color.White)
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Reader settings", tint = Color.White)
                    }
                }
            }
        }

        // Bottom Progress Bar
        AnimatedVisibility(
            visible = showHud && totalPages > 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Page ${currentPage + 1} / $totalPages", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Text(settings.comicMode.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = currentPage.toFloat().coerceIn(0f, (totalPages - 1).coerceAtLeast(1).toFloat()),
                        onValueChange = { currentPage = it.toInt() },
                        valueRange = 0f..(totalPages - 1).coerceAtLeast(1).toFloat(),
                    )
                }
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text("Comic Reader Settings", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Text("Reading Mode", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ComicReadingMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.comicMode == mode,
                            onClick = { onUpdateSettings { it.copy(comicMode = mode) } },
                            label = { Text(mode.label) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Page Spacing: ${settings.comicPageSpacingDp} dp", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = settings.comicPageSpacingDp.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(comicPageSpacingDp = v.toInt()) } },
                    valueRange = 0f..24f,
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Pure AMOLED Black Background", modifier = Modifier.weight(1f))
                    Switch(
                        checked = settings.comicBackgroundBlack,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(comicBackgroundBlack = c) } },
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Tap Zones Turn Pages", modifier = Modifier.weight(1f))
                    Switch(
                        checked = settings.comicTapZonesEnabled,
                        onCheckedChange = { c -> onUpdateSettings { it.copy(comicTapZonesEnabled = c) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun ComicPageImage(
    source: ComicPageSource,
    index: Int,
    cache: LruCache<Int, Bitmap>,
    importer: LocalMediaImporter,
    contentScale: ContentScale,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState<Bitmap?>(initialValue = cache.get(index), source, index) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            val decoded = when (source) {
                is ComicPageSource.ZipEntry -> importer.decodeComicPage(source.file, source.entryName, maxWidthPx = 1280)
                is ComicPageSource.LocalFile -> runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(source.file.absolutePath, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 1600 && bounds.outWidth > 0) sample *= 2
                    BitmapFactory.decodeFile(source.file.absolutePath, BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    })
                }.getOrNull()
                is ComicPageSource.PdfPage -> runCatching {
                    val pfd = ParcelFileDescriptor.open(source.file, ParcelFileDescriptor.MODE_READ_ONLY)
                    pfd.use {
                        PdfRenderer(it).use { renderer ->
                            renderer.openPage(source.pageIndex).use { page ->
                                val w = 1080
                                val h = (page.height.toFloat() / page.width * w).toInt().coerceAtLeast(320)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }
                        }
                    }
                }.getOrNull()
            }
            if (decoded != null) cache.put(index, decoded)
            decoded
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Page ${index + 1}",
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .background(Color(0xFF101018)),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(26.dp))
        }
    }
}
