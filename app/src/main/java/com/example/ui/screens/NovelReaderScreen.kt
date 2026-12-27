package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.LocalMediaImporter
import com.example.core.ParsedNovel
import com.example.data.db.ChapterEntity
import com.example.data.db.MediaEntity
import com.example.data.model.NovelThemeMode
import com.example.data.prefs.SoraSettings
import com.example.ui.theme.NovelPaperBg
import com.example.ui.theme.NovelPaperText
import com.example.ui.theme.NovelSepiaBg
import com.example.ui.theme.NovelSepiaText
import com.example.ui.theme.NovelSlateBg
import com.example.ui.theme.NovelSlateText
import com.example.ui.theme.SoraBodyFont
import com.example.ui.theme.SoraSerifFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovelReaderScreen(
    media: MediaEntity,
    chapter: ChapterEntity,
    importer: LocalMediaImporter,
    settings: SoraSettings,
    onUpdateSettings: ((SoraSettings) -> SoraSettings) -> Unit,
    onSaveProgress: (sectionIdx: Int, scroll: Int, totalSections: Int, completed: Boolean) -> Unit,
    onBookmark: (sectionIdx: Int, label: String) -> Unit,
    onHighlight: (snippet: String, note: String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showHud by remember { mutableStateOf(true) }
    var showAppearance by remember { mutableStateOf(false) }
    var showToc by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSection by remember(chapter.id) { mutableIntStateOf(chapter.lastPage.coerceAtLeast(0)) }
    var highlightCandidate by remember { mutableStateOf<String?>(null) }
    var highlightNote by remember { mutableStateOf("") }
    var isSpeaking by remember { mutableStateOf(false) }

    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.getDefault()
            }
        }
        engine
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val parsedNovel by produceState<ParsedNovel?>(initialValue = null, chapter.id) {
        value = withContext(Dispatchers.IO) {
            importer.parseNovelFile(File(chapter.sourceUri), chapter.fileFormat)
        }
    }

    val totalSections = parsedNovel?.chapters?.size ?: 0
    val safeSection = selectedSection.coerceIn(0, (totalSections - 1).coerceAtLeast(0))
    val currentSection = parsedNovel?.chapters?.getOrNull(safeSection)

    val persistAndBack = {
        tts.stop()
        if (totalSections > 0) {
            onSaveProgress(safeSection, 0, totalSections, safeSection >= totalSections - 1)
        }
        onBack()
    }
    BackHandler(onBack = persistAndBack)

    val (bgColor, textColor) = when (settings.novelTheme) {
        NovelThemeMode.AMOLED -> Color.Black to Color(0xFFE6E6EC)
        NovelThemeMode.SLATE -> NovelSlateBg to NovelSlateText
        NovelThemeMode.SEPIA -> NovelSepiaBg to NovelSepiaText
        NovelThemeMode.PAPER -> NovelPaperBg to NovelPaperText
    }
    val readerFont = if (settings.novelUseSerif) SoraSerifFont else SoraBodyFont
    val listState = rememberLazyListState()

    LaunchedEffect(safeSection) {
        if (totalSections > 0) {
            listState.scrollToItem(0)
            onSaveProgress(safeSection, 0, totalSections, safeSection >= totalSections - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(bgColor)) {
        if (parsedNovel == null || currentSection == null) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        } else {
            val paras = if (searchQuery.isBlank()) currentSection.paragraphs
            else currentSection.paragraphs.filter { it.contains(searchQuery, ignoreCase = true) }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { showHud = !showHud },
                contentPadding = PaddingValues(
                    start = settings.novelHorizontalMarginDp.dp,
                    end = settings.novelHorizontalMarginDp.dp,
                    top = 96.dp,
                    bottom = 112.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(settings.novelParagraphSpacingDp.dp),
            ) {
                item {
                    Column {
                        Text(
                            text = currentSection.title,
                            fontFamily = readerFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (settings.novelFontSizeSp + 6f).sp,
                            lineHeight = ((settings.novelFontSizeSp + 6f) * 1.25f).sp,
                            color = textColor,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Section ${safeSection + 1} of $totalSections",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.55f),
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
                itemsIndexed(paras) { _, para ->
                    Text(
                        text = para,
                        fontFamily = readerFont,
                        fontSize = settings.novelFontSizeSp.sp,
                        lineHeight = (settings.novelFontSizeSp * settings.novelLineHeightMultiplier).sp,
                        letterSpacing = settings.novelLetterSpacingSp.sp,
                        color = textColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                highlightCandidate = para.take(220)
                                highlightNote = ""
                            },
                    )
                }
                item {
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(
                            enabled = safeSection > 0,
                            onClick = { selectedSection = safeSection - 1 },
                        ) { Text("← Previous") }
                        TextButton(
                            enabled = safeSection < totalSections - 1,
                            onClick = { selectedSection = safeSection + 1 },
                        ) { Text("Next →") }
                    }
                }
            }
        }

        // Top HUD
        AnimatedVisibility(
            visible = showHud,
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Surface(color = bgColor.copy(alpha = 0.94f), shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = persistAndBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(media.title, style = MaterialTheme.typography.titleSmall, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(currentSection?.title ?: chapter.title, style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.65f), maxLines = 1)
                    }
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search text", tint = textColor)
                    }
                    IconButton(onClick = { showToc = true }) {
                        Icon(Icons.Outlined.FormatListBulleted, contentDescription = "Table of contents", tint = textColor)
                    }
                    IconButton(onClick = {
                        onBookmark(safeSection, currentSection?.title ?: "Section ${safeSection + 1}")
                    }) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Bookmark", tint = textColor)
                    }
                }
            }
        }

        // Bottom HUD
        AnimatedVisibility(
            visible = showHud,
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(color = bgColor.copy(alpha = 0.94f), shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    if (showSearch) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search inside section…") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(onClick = { showAppearance = true }) {
                            Icon(Icons.Outlined.TextFields, null, tint = textColor)
                            Spacer(Modifier.width(6.dp))
                            Text("Typography", color = textColor)
                        }
                        TextButton(onClick = {
                            if (isSpeaking) {
                                tts.stop()
                                isSpeaking = false
                            } else {
                                val textToRead = currentSection?.paragraphs?.joinToString(" ").orEmpty().take(3900)
                                if (textToRead.isNotBlank()) {
                                    tts.setSpeechRate(settings.novelTtsRate)
                                    tts.speak(textToRead, TextToSpeech.QUEUE_FLUSH, null, "sora_tts")
                                    isSpeaking = true
                                }
                            }
                        }) {
                            Icon(
                                if (isSpeaking) Icons.Outlined.StopCircle else Icons.Outlined.RecordVoiceOver,
                                null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isSpeaking) "Stop TTS" else "Read Aloud", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    if (showAppearance) {
        ModalBottomSheet(
            onDismissRequest = { showAppearance = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text("Novel Appearance", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NovelThemeMode.entries.forEach { t ->
                        FilterChip(
                            selected = settings.novelTheme == t,
                            onClick = { onUpdateSettings { it.copy(novelTheme = t) } },
                            label = { Text(t.label) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Use Serif Font (Newsreader)", modifier = Modifier.weight(1f))
                    Switch(
                        checked = settings.novelUseSerif,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(novelUseSerif = v) } },
                    )
                }
                Text("Font Size: ${settings.novelFontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelMedium)
                Slider(value = settings.novelFontSizeSp, onValueChange = { v -> onUpdateSettings { it.copy(novelFontSizeSp = v) } }, valueRange = 13f..28f)
                Text("Line Height: ${String.format("%.2f", settings.novelLineHeightMultiplier)}x", style = MaterialTheme.typography.labelMedium)
                Slider(value = settings.novelLineHeightMultiplier, onValueChange = { v -> onUpdateSettings { it.copy(novelLineHeightMultiplier = v) } }, valueRange = 1.2f..2.1f)
                Text("Paragraph Spacing: ${settings.novelParagraphSpacingDp} dp", style = MaterialTheme.typography.labelMedium)
                Slider(value = settings.novelParagraphSpacingDp.toFloat(), onValueChange = { v -> onUpdateSettings { it.copy(novelParagraphSpacingDp = v.toInt()) } }, valueRange = 4f..32f)
                Text("Margins: ${settings.novelHorizontalMarginDp} dp", style = MaterialTheme.typography.labelMedium)
                Slider(value = settings.novelHorizontalMarginDp.toFloat(), onValueChange = { v -> onUpdateSettings { it.copy(novelHorizontalMarginDp = v.toInt()) } }, valueRange = 10f..44f)
                Text("TTS Speed: ${String.format("%.1f", settings.novelTtsRate)}x", style = MaterialTheme.typography.labelMedium)
                Slider(value = settings.novelTtsRate, onValueChange = { v -> onUpdateSettings { it.copy(novelTtsRate = v) } }, valueRange = 0.6f..2.0f)
            }
        }
    }

    if (showToc && parsedNovel != null) {
        ModalBottomSheet(
            onDismissRequest = { showToc = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text("Table of Contents", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    itemsIndexed(parsedNovel!!.chapters) { idx, sec ->
                        Text(
                            text = "${idx + 1}. ${sec.title}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (idx == safeSection) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedSection = idx
                                    showToc = false
                                    scope.launch { listState.scrollToItem(0) }
                                }
                                .padding(vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }

    if (highlightCandidate != null) {
        AlertDialog(
            onDismissRequest = { highlightCandidate = null },
            title = { Text("Save Highlight") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("\"${highlightCandidate!!.take(120)}…\"", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = highlightNote,
                        onValueChange = { highlightNote = it },
                        label = { Text("Optional note") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onHighlight(highlightCandidate!!, highlightNote)
                    highlightCandidate = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { highlightCandidate = null }) { Text("Cancel") }
            },
        )
    }
}
