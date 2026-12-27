package com.example.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.core.DiscoverItem
import com.example.data.db.MediaEntity
import com.example.data.db.ProviderConfigEntity
import com.example.data.db.SearchHistoryEntity
import com.example.ui.DiscoverStatus
import com.example.ui.DiscoverUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.SoraCoverArt
import com.example.ui.theme.LocalSoraVisuals

@Composable
fun DiscoverScreen(
    state: DiscoverUiState,
    library: List<MediaEntity>,
    providers: List<ProviderConfigEntity>,
    searchHistory: List<SearchHistoryEntity>,
    onQueryChange: (String) -> Unit,
    onSelectMediaFilter: (String) -> Unit,
    onSelectProvider: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onAddToLibrary: (DiscoverItem) -> Unit,
    onClearSearchHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val savedKeys = library.map { "${it.provider}:${it.externalId}" }.toSet()
    val previewBanner = if (LocalInspectionMode.current) painterResource(R.drawable.img_discover_banner) else null

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 152.dp),
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(modifier = Modifier.padding(top = 0.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .padding(top = 12.dp)
                        .statusBarsPadding()
                        .clip(RoundedCornerShape(22.dp)),
                ) {
                    AsyncImage(
                        model = R.drawable.img_discover_banner,
                        contentDescription = "Discover banner",
                        placeholder = previewBanner,
                        error = previewBanner,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Black.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.3f)),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp),
                    ) {
                        Text("Discover", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Text(
                            "Live metadata via AniList & authorized OPDS feeds",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search manga, light novels, anime…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discover_search_input"),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("ALL" to "All", "MANGA" to "Manga", "NOVEL" to "Novels", "ANIME" to "Anime").forEach { (key, label) ->
                        FilterChip(
                            selected = state.mediaFilter == key,
                            onClick = { onSelectMediaFilter(key) },
                            label = { Text(label) },
                        )
                    }
                }
                if (providers.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = state.providerFilter == "ANILIST",
                            onClick = { onSelectProvider("ANILIST") },
                            label = { Text("AniList") },
                        )
                        providers.forEach { p ->
                            FilterChip(
                                selected = state.providerFilter == p.id,
                                onClick = { onSelectProvider(p.id) },
                                label = { Text(p.name) },
                            )
                        }
                    }
                }
                if (state.query.isBlank() && searchHistory.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Recent searches", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable(onClick = onClearSearchHistory).padding(6.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        searchHistory.take(8).forEach { sh ->
                            FilterChip(
                                selected = false,
                                onClick = { onQueryChange(sh.query) },
                                label = { Text(sh.query) },
                            )
                        }
                    }
                }
            }
        }

        when (val status = state.status) {
            is DiscoverStatus.Loading -> {
                items(6) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                    }
                }
            }
            is DiscoverStatus.Error -> {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Catalog Notice", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(status.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = onRetry, shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                }
            }
            else -> {
                items(state.items, key = { "${it.provider}:${it.externalId}" }) { item ->
                    val inLibrary = "${item.provider}:${item.externalId}" in savedKeys
                    DiscoverCard(
                        item = item,
                        inLibrary = inLibrary,
                        onAdd = { onAddToLibrary(item) },
                    )
                }
                if (state.hasNextPage) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            if (state.isLoadingMore) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            } else {
                                Button(onClick = onLoadMore, shape = RoundedCornerShape(14.dp)) {
                                    Text("Load More")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverCard(
    item: DiscoverItem,
    inLibrary: Boolean,
    onAdd: () -> Unit,
) {
    val visuals = LocalSoraVisuals.current
    Column(modifier = Modifier.fillMaxWidth()) {
        SoraCoverArt(
            coverUri = item.coverUrl,
            title = item.title,
            mediaType = item.mediaType,
            aspectRatio = 0.69f,
            badgeText = item.mediaType.label,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.rating > 0f) {
                    Icon(Icons.Outlined.Star, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(String.format("%.1f", item.rating), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (item.year > 0) {
                    Text(item.year.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (inLibrary) MaterialTheme.colorScheme.primaryContainer else visuals.glassSurface,
                border = BorderStroke(1.dp, if (inLibrary) MaterialTheme.colorScheme.primary else visuals.glassBorder),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !inLibrary, onClick = onAdd),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (inLibrary) Icons.Outlined.Check else Icons.Outlined.Add,
                        contentDescription = if (inLibrary) "Saved" else "Add to Library",
                        tint = if (inLibrary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (inLibrary) "Saved" else "Add",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (inLibrary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
