package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.example.core.FormatUtils
import com.example.data.db.ProviderConfigEntity
import com.example.data.model.AccentPreset
import com.example.data.model.ComicReadingMode
import com.example.data.model.NovelThemeMode
import com.example.data.model.ProviderType
import com.example.data.model.ThemeMode
import com.example.data.prefs.SoraSettings
import com.example.ui.components.GlassCard
import java.util.UUID

@Composable
fun SettingsScreen(
    settings: SoraSettings,
    storageBytes: Long,
    onUpdateSettings: ((SoraSettings) -> SoraSettings) -> Unit,
    onClearCache: () -> Unit,
    onResetSettings: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Appearance & Settings", style = MaterialTheme.typography.titleLarge)
            }
        }

        // Live Theme Preview
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Live Preview", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape((settings.cornerRadiusDp * 0.7f).dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sora Glass Surface", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${settings.themeMode.label} · ${settings.accentPreset.label} · ${settings.cornerRadiusDp}dp radius",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Appearance
        item {
            GlassCard(verticalSpacing = 8) {
                Text("Theme Mode", style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                            label = { Text(mode.label) },
                        )
                    }
                }
                Text("Accent Color", style = MaterialTheme.typography.titleMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.accentPreset == preset,
                            onClick = { onUpdateSettings { it.copy(accentPreset = preset) } },
                            label = { Text(preset.label) },
                        )
                    }
                }
                Text("Glass Opacity: ${(settings.glassOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(value = settings.glassOpacity, onValueChange = { v -> onUpdateSettings { it.copy(glassOpacity = v) } }, valueRange = 0.5f..0.98f)
                Text("Corner Radius: ${settings.cornerRadiusDp} dp", style = MaterialTheme.typography.labelMedium)
                Slider(value = settings.cornerRadiusDp.toFloat(), onValueChange = { v -> onUpdateSettings { it.copy(cornerRadiusDp = v.toInt()) } }, valueRange = 10f..28f)
                Text("Font Scale: ${String.format("%.2f", settings.fontScale)}x", style = MaterialTheme.typography.labelMedium)
                Slider(value = settings.fontScale, onValueChange = { v -> onUpdateSettings { it.copy(fontScale = v) } }, valueRange = 0.85f..1.25f)
                SwitchRow("Reduced Transparency", settings.reducedTransparency) { c -> onUpdateSettings { it.copy(reducedTransparency = c) } }
                SwitchRow("Reduced Motion", settings.reducedMotion) { c -> onUpdateSettings { it.copy(reducedMotion = c) } }
                SwitchRow("Haptic Feedback", settings.hapticsEnabled) { c -> onUpdateSettings { it.copy(hapticsEnabled = c) } }
            }
        }

        // Library defaults
        item {
            GlassCard {
                Text("Library", style = MaterialTheme.typography.titleMedium)
                Text("Grid Columns: ${settings.gridColumns}", style = MaterialTheme.typography.labelMedium)
                Slider(value = settings.gridColumns.toFloat(), onValueChange = { v -> onUpdateSettings { it.copy(gridColumns = v.toInt()) } }, valueRange = 2f..4f, steps = 1)
                SwitchRow("Show Media Type Badges", settings.showBadges) { c -> onUpdateSettings { it.copy(showBadges = c) } }
                SwitchRow("Show Progress Bars", settings.showProgressOverlay) { c -> onUpdateSettings { it.copy(showProgressOverlay = c) } }
            }
        }

        // Reader defaults
        item {
            GlassCard {
                Text("Readers & Player", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("Default Comic Mode", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ComicReadingMode.entries.forEach { m ->
                        FilterChip(
                            selected = settings.comicMode == m,
                            onClick = { onUpdateSettings { it.copy(comicMode = m) } },
                            label = { Text(m.label) },
                        )
                    }
                }
                Text("Default Novel Theme", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NovelThemeMode.entries.forEach { t ->
                        FilterChip(
                            selected = settings.novelTheme == t,
                            onClick = { onUpdateSettings { it.copy(novelTheme = t) } },
                            label = { Text(t.label) },
                        )
                    }
                }
                Text("Video Double-Tap Seek: ${settings.videoDoubleTapSeekSec}s", style = MaterialTheme.typography.labelMedium)
                Slider(value = settings.videoDoubleTapSeekSec.toFloat(), onValueChange = { v -> onUpdateSettings { it.copy(videoDoubleTapSeekSec = v.toInt()) } }, valueRange = 5f..30f)
                SwitchRow("Auto-Resume Video Playback", settings.videoAutoResume) { c -> onUpdateSettings { it.copy(videoAutoResume = c) } }
            }
        }

        // Diagnostics
        item {
            GlassCard {
                Text("Advanced & Storage Diagnostics", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("Private App Storage Used: ${FormatUtils.formatBytes(storageBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onClearCache, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Text("Clear Cache")
                    }
                    OutlinedButton(onClick = onResetSettings, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                        Text("Reset Prefs")
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassCard(
    verticalSpacing: Int = 4,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(verticalSpacing.dp), content = content)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ProvidersScreen(
    providers: List<ProviderConfigEntity>,
    onSave: (ProviderConfigEntity) -> Unit,
    onTest: (ProviderConfigEntity) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var showAdd by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Authorized Providers", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = { showAdd = true }) {
                Icon(Icons.Outlined.Add, contentDescription = "Add provider")
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GlassCard {
                    Text("Built-in Active Sources", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text("• Local Files (CBZ, ZIP, EPUB, TXT, HTML, PDF, Images, Video)\n• AniList Public GraphQL Metadata API", style = MaterialTheme.typography.bodySmall)
                }
            }
            items(providers, key = { it.id }) { p ->
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Dns, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${p.name} (${p.type})", style = MaterialTheme.typography.titleSmall)
                            Text(p.baseUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Status: ${p.lastStatus}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onTest(p) }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Test connection")
                        }
                        IconButton(onClick = { onDelete(p.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete provider")
                        }
                    }
                }
            }
            item {
                Button(
                    onClick = { showAdd = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Outlined.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Server (OPDS / Komga / Kavita / Jellyfin)")
                }
            }
        }
    }

    if (showAdd) {
        var type by remember { mutableStateOf("OPDS") }
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var token by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Authorized Provider") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("OPDS", "KOMGA", "KAVITA", "JELLYFIN").forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display name") }, singleLine = true)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Base URL (http/https)") }, singleLine = true)
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username (optional)") }, singleLine = true)
                    OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("API Key / Token (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (url.isNotBlank()) {
                        onSave(
                            ProviderConfigEntity(
                                id = UUID.randomUUID().toString(),
                                type = type,
                                name = name.ifBlank { type },
                                baseUrl = url.trim(),
                                username = username.trim(),
                                secretToken = token.trim(),
                            ),
                        )
                        showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
}
