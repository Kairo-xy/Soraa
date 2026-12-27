package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentPreset
import com.example.data.model.ComicReadingMode
import com.example.data.model.HomeSection
import com.example.data.model.LibraryLayout
import com.example.data.model.NovelThemeMode
import com.example.data.model.SortOption
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.soraDataStore: DataStore<Preferences> by preferencesDataStore(name = "sora_prefs")

data class SoraSettings(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val accentPreset: AccentPreset = AccentPreset.VIOLET,
    val gradientAccent: Boolean = true,
    val glassOpacity: Float = 0.78f,
    val cornerRadiusDp: Int = 20,
    val fontScale: Float = 1.0f,
    val reducedMotion: Boolean = false,
    val reducedTransparency: Boolean = false,
    val hapticsEnabled: Boolean = true,
    // Library
    val libraryLayout: LibraryLayout = LibraryLayout.COMFORTABLE_GRID,
    val gridColumns: Int = 2,
    val coverAspectRatio: Float = 0.68f,
    val defaultSort: SortOption = SortOption.UPDATED_DESC,
    val showBadges: Boolean = true,
    val showProgressOverlay: Boolean = true,
    // Home customization
    val homeSectionOrder: List<HomeSection> = HomeSection.defaultOrder,
    val hiddenHomeSections: Set<String> = emptySet(),
    // Comic Reader
    val comicMode: ComicReadingMode = ComicReadingMode.VERTICAL_WEBTOON,
    val comicPageSpacingDp: Int = 4,
    val comicBackgroundBlack: Boolean = true,
    val comicTapZonesEnabled: Boolean = true,
    val comicVolumeKeysTurnPage: Boolean = false,
    // Novel Reader
    val novelTheme: NovelThemeMode = NovelThemeMode.AMOLED,
    val novelFontSizeSp: Float = 17f,
    val novelLineHeightMultiplier: Float = 1.58f,
    val novelParagraphSpacingDp: Int = 14,
    val novelHorizontalMarginDp: Int = 22,
    val novelLetterSpacingSp: Float = 0.0f,
    val novelUseSerif: Boolean = true,
    val novelPagedMode: Boolean = false,
    val novelTtsRate: Float = 1.0f,
    // Video Player
    val videoDefaultSpeed: Float = 1.0f,
    val videoDoubleTapSeekSec: Int = 10,
    val videoAutoResume: Boolean = true,
    val videoSubtitleSizeSp: Float = 16f,
    // Downloads
    val maxConcurrentDownloads: Int = 2,
)

class SoraPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_preset")
        val GRADIENT_ACCENT = booleanPreferencesKey("gradient_accent")
        val GLASS_OPACITY = floatPreferencesKey("glass_opacity")
        val CORNER_RADIUS = intPreferencesKey("corner_radius")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val REDUCED_TRANSPARENCY = booleanPreferencesKey("reduced_transparency")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")

        val LIB_LAYOUT = stringPreferencesKey("lib_layout")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val COVER_RATIO = floatPreferencesKey("cover_ratio")
        val DEFAULT_SORT = stringPreferencesKey("default_sort")
        val SHOW_BADGES = booleanPreferencesKey("show_badges")
        val SHOW_PROGRESS = booleanPreferencesKey("show_progress")

        val HOME_ORDER = stringPreferencesKey("home_order")
        val HOME_HIDDEN = stringPreferencesKey("home_hidden")

        val COMIC_MODE = stringPreferencesKey("comic_mode")
        val COMIC_SPACING = intPreferencesKey("comic_spacing")
        val COMIC_BG_BLACK = booleanPreferencesKey("comic_bg_black")
        val COMIC_TAP_ZONES = booleanPreferencesKey("comic_tap_zones")

        val NOVEL_THEME = stringPreferencesKey("novel_theme")
        val NOVEL_FONT_SIZE = floatPreferencesKey("novel_font_size")
        val NOVEL_LINE_HEIGHT = floatPreferencesKey("novel_line_height")
        val NOVEL_PARA_SPACING = intPreferencesKey("novel_para_spacing")
        val NOVEL_MARGIN = intPreferencesKey("novel_margin")
        val NOVEL_LETTER_SPACING = floatPreferencesKey("novel_letter_spacing")
        val NOVEL_SERIF = booleanPreferencesKey("novel_serif")
        val NOVEL_PAGED = booleanPreferencesKey("novel_paged")
        val NOVEL_TTS_RATE = floatPreferencesKey("novel_tts_rate")

        val VIDEO_SPEED = floatPreferencesKey("video_speed")
        val VIDEO_SEEK_SEC = intPreferencesKey("video_seek_sec")
        val VIDEO_AUTO_RESUME = booleanPreferencesKey("video_auto_resume")
        val VIDEO_SUB_SIZE = floatPreferencesKey("video_sub_size")

        val MAX_DOWNLOADS = intPreferencesKey("max_downloads")
    }

    val settingsFlow: Flow<SoraSettings> = context.soraDataStore.data.map { p ->
        val rawOrder = p[Keys.HOME_ORDER]
        val parsedOrder = if (!rawOrder.isNullOrBlank()) {
            val mapped = rawOrder.split(",")
                .mapNotNull { key -> HomeSection.entries.firstOrNull { it.key == key } }
            val missing = HomeSection.entries.filter { it !in mapped }
            mapped + missing
        } else {
            HomeSection.defaultOrder
        }
        val hiddenSet = p[Keys.HOME_HIDDEN]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()

        SoraSettings(
            themeMode = ThemeMode.from(p[Keys.THEME_MODE] ?: ThemeMode.AMOLED.name),
            accentPreset = AccentPreset.from(p[Keys.ACCENT] ?: AccentPreset.VIOLET.name),
            gradientAccent = p[Keys.GRADIENT_ACCENT] ?: true,
            glassOpacity = p[Keys.GLASS_OPACITY] ?: 0.78f,
            cornerRadiusDp = p[Keys.CORNER_RADIUS] ?: 20,
            fontScale = p[Keys.FONT_SCALE] ?: 1.0f,
            reducedMotion = p[Keys.REDUCED_MOTION] ?: false,
            reducedTransparency = p[Keys.REDUCED_TRANSPARENCY] ?: false,
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            libraryLayout = LibraryLayout.from(p[Keys.LIB_LAYOUT] ?: LibraryLayout.COMFORTABLE_GRID.name),
            gridColumns = (p[Keys.GRID_COLUMNS] ?: 2).coerceIn(2, 5),
            coverAspectRatio = (p[Keys.COVER_RATIO] ?: 0.68f).coerceIn(0.55f, 1.0f),
            defaultSort = SortOption.from(p[Keys.DEFAULT_SORT] ?: SortOption.UPDATED_DESC.name),
            showBadges = p[Keys.SHOW_BADGES] ?: true,
            showProgressOverlay = p[Keys.SHOW_PROGRESS] ?: true,
            homeSectionOrder = parsedOrder,
            hiddenHomeSections = hiddenSet,
            comicMode = ComicReadingMode.from(p[Keys.COMIC_MODE] ?: ComicReadingMode.VERTICAL_WEBTOON.name),
            comicPageSpacingDp = (p[Keys.COMIC_SPACING] ?: 4).coerceIn(0, 24),
            comicBackgroundBlack = p[Keys.COMIC_BG_BLACK] ?: true,
            comicTapZonesEnabled = p[Keys.COMIC_TAP_ZONES] ?: true,
            novelTheme = NovelThemeMode.from(p[Keys.NOVEL_THEME] ?: NovelThemeMode.AMOLED.name),
            novelFontSizeSp = (p[Keys.NOVEL_FONT_SIZE] ?: 17f).coerceIn(13f, 28f),
            novelLineHeightMultiplier = (p[Keys.NOVEL_LINE_HEIGHT] ?: 1.58f).coerceIn(1.2f, 2.2f),
            novelParagraphSpacingDp = (p[Keys.NOVEL_PARA_SPACING] ?: 14).coerceIn(4, 32),
            novelHorizontalMarginDp = (p[Keys.NOVEL_MARGIN] ?: 22).coerceIn(8, 48),
            novelLetterSpacingSp = (p[Keys.NOVEL_LETTER_SPACING] ?: 0f).coerceIn(-0.5f, 2.0f),
            novelUseSerif = p[Keys.NOVEL_SERIF] ?: true,
            novelPagedMode = p[Keys.NOVEL_PAGED] ?: false,
            novelTtsRate = (p[Keys.NOVEL_TTS_RATE] ?: 1.0f).coerceIn(0.6f, 2.0f),
            videoDefaultSpeed = (p[Keys.VIDEO_SPEED] ?: 1.0f).coerceIn(0.5f, 2.5f),
            videoDoubleTapSeekSec = (p[Keys.VIDEO_SEEK_SEC] ?: 10).coerceIn(5, 30),
            videoAutoResume = p[Keys.VIDEO_AUTO_RESUME] ?: true,
            videoSubtitleSizeSp = (p[Keys.VIDEO_SUB_SIZE] ?: 16f).coerceIn(12f, 26f),
            maxConcurrentDownloads = (p[Keys.MAX_DOWNLOADS] ?: 2).coerceIn(1, 4),
        )
    }

    suspend fun update(block: (SoraSettings) -> SoraSettings) {
        context.soraDataStore.edit { p ->
            val current = SoraSettings(
                themeMode = ThemeMode.from(p[Keys.THEME_MODE] ?: ThemeMode.AMOLED.name),
                accentPreset = AccentPreset.from(p[Keys.ACCENT] ?: AccentPreset.VIOLET.name),
                gradientAccent = p[Keys.GRADIENT_ACCENT] ?: true,
                glassOpacity = p[Keys.GLASS_OPACITY] ?: 0.78f,
                cornerRadiusDp = p[Keys.CORNER_RADIUS] ?: 20,
                fontScale = p[Keys.FONT_SCALE] ?: 1.0f,
                reducedMotion = p[Keys.REDUCED_MOTION] ?: false,
                reducedTransparency = p[Keys.REDUCED_TRANSPARENCY] ?: false,
                hapticsEnabled = p[Keys.HAPTICS] ?: true,
                libraryLayout = LibraryLayout.from(p[Keys.LIB_LAYOUT] ?: LibraryLayout.COMFORTABLE_GRID.name),
                gridColumns = (p[Keys.GRID_COLUMNS] ?: 2).coerceIn(2, 5),
                coverAspectRatio = (p[Keys.COVER_RATIO] ?: 0.68f).coerceIn(0.55f, 1.0f),
                defaultSort = SortOption.from(p[Keys.DEFAULT_SORT] ?: SortOption.UPDATED_DESC.name),
                showBadges = p[Keys.SHOW_BADGES] ?: true,
                showProgressOverlay = p[Keys.SHOW_PROGRESS] ?: true,
                homeSectionOrder = p[Keys.HOME_ORDER]?.split(",")
                    ?.mapNotNull { key -> HomeSection.entries.firstOrNull { it.key == key } }
                    ?.let { list -> list + HomeSection.entries.filter { it !in list } }
                    ?: HomeSection.defaultOrder,
                hiddenHomeSections = p[Keys.HOME_HIDDEN]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
                comicMode = ComicReadingMode.from(p[Keys.COMIC_MODE] ?: ComicReadingMode.VERTICAL_WEBTOON.name),
                comicPageSpacingDp = (p[Keys.COMIC_SPACING] ?: 4).coerceIn(0, 24),
                comicBackgroundBlack = p[Keys.COMIC_BG_BLACK] ?: true,
                comicTapZonesEnabled = p[Keys.COMIC_TAP_ZONES] ?: true,
                novelTheme = NovelThemeMode.from(p[Keys.NOVEL_THEME] ?: NovelThemeMode.AMOLED.name),
                novelFontSizeSp = (p[Keys.NOVEL_FONT_SIZE] ?: 17f).coerceIn(13f, 28f),
                novelLineHeightMultiplier = (p[Keys.NOVEL_LINE_HEIGHT] ?: 1.58f).coerceIn(1.2f, 2.2f),
                novelParagraphSpacingDp = (p[Keys.NOVEL_PARA_SPACING] ?: 14).coerceIn(4, 32),
                novelHorizontalMarginDp = (p[Keys.NOVEL_MARGIN] ?: 22).coerceIn(8, 48),
                novelLetterSpacingSp = (p[Keys.NOVEL_LETTER_SPACING] ?: 0f).coerceIn(-0.5f, 2.0f),
                novelUseSerif = p[Keys.NOVEL_SERIF] ?: true,
                novelPagedMode = p[Keys.NOVEL_PAGED] ?: false,
                novelTtsRate = (p[Keys.NOVEL_TTS_RATE] ?: 1.0f).coerceIn(0.6f, 2.0f),
                videoDefaultSpeed = (p[Keys.VIDEO_SPEED] ?: 1.0f).coerceIn(0.5f, 2.5f),
                videoDoubleTapSeekSec = (p[Keys.VIDEO_SEEK_SEC] ?: 10).coerceIn(5, 30),
                videoAutoResume = p[Keys.VIDEO_AUTO_RESUME] ?: true,
                videoSubtitleSizeSp = (p[Keys.VIDEO_SUB_SIZE] ?: 16f).coerceIn(12f, 26f),
                maxConcurrentDownloads = (p[Keys.MAX_DOWNLOADS] ?: 2).coerceIn(1, 4),
            )
            val next = block(current)
            p[Keys.THEME_MODE] = next.themeMode.name
            p[Keys.ACCENT] = next.accentPreset.name
            p[Keys.GRADIENT_ACCENT] = next.gradientAccent
            p[Keys.GLASS_OPACITY] = next.glassOpacity
            p[Keys.CORNER_RADIUS] = next.cornerRadiusDp
            p[Keys.FONT_SCALE] = next.fontScale
            p[Keys.REDUCED_MOTION] = next.reducedMotion
            p[Keys.REDUCED_TRANSPARENCY] = next.reducedTransparency
            p[Keys.HAPTICS] = next.hapticsEnabled
            p[Keys.LIB_LAYOUT] = next.libraryLayout.name
            p[Keys.GRID_COLUMNS] = next.gridColumns
            p[Keys.COVER_RATIO] = next.coverAspectRatio
            p[Keys.DEFAULT_SORT] = next.defaultSort.name
            p[Keys.SHOW_BADGES] = next.showBadges
            p[Keys.SHOW_PROGRESS] = next.showProgressOverlay
            p[Keys.HOME_ORDER] = next.homeSectionOrder.joinToString(",") { it.key }
            p[Keys.HOME_HIDDEN] = next.hiddenHomeSections.joinToString(",")
            p[Keys.COMIC_MODE] = next.comicMode.name
            p[Keys.COMIC_SPACING] = next.comicPageSpacingDp
            p[Keys.COMIC_BG_BLACK] = next.comicBackgroundBlack
            p[Keys.COMIC_TAP_ZONES] = next.comicTapZonesEnabled
            p[Keys.NOVEL_THEME] = next.novelTheme.name
            p[Keys.NOVEL_FONT_SIZE] = next.novelFontSizeSp
            p[Keys.NOVEL_LINE_HEIGHT] = next.novelLineHeightMultiplier
            p[Keys.NOVEL_PARA_SPACING] = next.novelParagraphSpacingDp
            p[Keys.NOVEL_MARGIN] = next.novelHorizontalMarginDp
            p[Keys.NOVEL_LETTER_SPACING] = next.novelLetterSpacingSp
            p[Keys.NOVEL_SERIF] = next.novelUseSerif
            p[Keys.NOVEL_PAGED] = next.novelPagedMode
            p[Keys.NOVEL_TTS_RATE] = next.novelTtsRate
            p[Keys.VIDEO_SPEED] = next.videoDefaultSpeed
            p[Keys.VIDEO_SEEK_SEC] = next.videoDoubleTapSeekSec
            p[Keys.VIDEO_AUTO_RESUME] = next.videoAutoResume
            p[Keys.VIDEO_SUB_SIZE] = next.videoSubtitleSizeSp
            p[Keys.MAX_DOWNLOADS] = next.maxConcurrentDownloads
        }
    }

    suspend fun resetAll() {
        context.soraDataStore.edit { it.clear() }
    }
}
