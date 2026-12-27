package com.example.data.model

enum class MediaType(val label: String, val isVideo: Boolean = false, val isNovel: Boolean = false) {
    MANGA("Manga"),
    MANHWA("Manhwa"),
    MANHUA("Manhua"),
    WEBTOON("Webtoon"),
    COMIC("Comic"),
    NOVEL("Novel", isNovel = true),
    ANIME("Anime", isVideo = true),
    VIDEO("Video", isVideo = true),
    PDF("PDF"),
    OTHER("Other");

    companion object {
        fun from(raw: String): MediaType = entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class LibraryStatus(val label: String) {
    PLANNED("Planned"),
    READING("Reading"),
    WATCHING("Watching"),
    COMPLETED("Completed"),
    ON_HOLD("On Hold"),
    DROPPED("Dropped"),
    ARCHIVED("Archived");

    companion object {
        fun from(raw: String): LibraryStatus = entries.firstOrNull { it.name == raw } ?: PLANNED
    }
}

enum class ComicReadingMode(val label: String) {
    VERTICAL_WEBTOON("Webtoon"),
    CONTINUOUS_VERTICAL("Continuous"),
    LEFT_TO_RIGHT("Left → Right"),
    RIGHT_TO_LEFT("Right → Left"),
    SINGLE_PAGE("Single Page"),
    DOUBLE_PAGE("Double Page");

    companion object {
        fun from(raw: String): ComicReadingMode = entries.firstOrNull { it.name == raw } ?: VERTICAL_WEBTOON
    }
}

enum class NovelThemeMode(val label: String) {
    AMOLED("AMOLED"),
    SLATE("Slate"),
    SEPIA("Sepia"),
    PAPER("Paper");

    companion object {
        fun from(raw: String): NovelThemeMode = entries.firstOrNull { it.name == raw } ?: AMOLED
    }
}

enum class ThemeMode(val label: String) {
    AMOLED("AMOLED"),
    GRAPHITE("Graphite"),
    LIGHT("Light"),
    SYSTEM("System");

    companion object {
        fun from(raw: String): ThemeMode = entries.firstOrNull { it.name == raw } ?: AMOLED
    }
}

enum class AccentPreset(val label: String) {
    VIOLET("Violet"),
    ELECTRIC_BLUE("Electric Blue"),
    CYAN("Aurora Cyan"),
    ROSE("Rose Quartz"),
    EMERALD("Emerald"),
    AMBER("Amber");

    companion object {
        fun from(raw: String): AccentPreset = entries.firstOrNull { it.name == raw } ?: VIOLET
    }
}

enum class LibraryLayout(val label: String) {
    COMFORTABLE_GRID("Comfortable"),
    COMPACT_GRID("Compact"),
    ADAPTIVE_GRID("Adaptive"),
    COVER_GRID("Cover Focus"),
    LIST("List"),
    DETAILED_LIST("Detailed");

    companion object {
        fun from(raw: String): LibraryLayout = entries.firstOrNull { it.name == raw } ?: COMFORTABLE_GRID
    }
}

enum class SortOption(val label: String) {
    UPDATED_DESC("Recently Updated"),
    ADDED_DESC("Recently Added"),
    LAST_OPENED("Recently Opened"),
    TITLE_ASC("Title A–Z"),
    TITLE_DESC("Title Z–A"),
    RATING_DESC("Highest Rated"),
    PROGRESS_DESC("Most Progress"),
    MANUAL("Manual Order");

    companion object {
        fun from(raw: String): SortOption = entries.firstOrNull { it.name == raw } ?: UPDATED_DESC
    }
}

enum class ProviderType(val label: String, val subtitle: String) {
    LOCAL("Local Files", "CBZ, ZIP, EPUB, TXT, PDF, Video"),
    ANILIST("AniList", "Public GraphQL Metadata API"),
    OPDS("OPDS Catalog", "Atom/XML public-domain & library feeds"),
    KOMGA("Komga", "Self-hosted comic & manga server"),
    KAVITA("Kavita", "Self-hosted manga, comic & novel server"),
    JELLYFIN("Jellyfin", "Self-hosted personal video & anime server");

    companion object {
        fun from(raw: String): ProviderType = entries.firstOrNull { it.name == raw } ?: LOCAL
    }
}

enum class DownloadState(val label: String) {
    QUEUED("Queued"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled");

    companion object {
        fun from(raw: String): DownloadState = entries.firstOrNull { it.name == raw } ?: QUEUED
    }
}

enum class HomeSection(val key: String, val label: String) {
    CONTINUE_READING("continue_reading", "Continue Reading"),
    CONTINUE_WATCHING("continue_watching", "Continue Watching"),
    QUICK_IMPORT("quick_import", "Quick Import"),
    STATS("stats", "Personal Statistics"),
    FAVORITES("favorites", "Favorites"),
    PINNED_COLLECTIONS("pinned_collections", "Pinned Collections"),
    RECENTLY_OPENED("recently_opened", "Recently Opened"),
    RECENTLY_ADDED("recently_added", "Recently Added"),
    DOWNLOADS("downloads", "Downloads");

    companion object {
        val defaultOrder: List<HomeSection> = entries.toList()
    }
}

enum class TopDestination(val route: String, val label: String) {
    HOME("home", "Home"),
    LIBRARY("library", "Library"),
    DISCOVER("discover", "Discover"),
    DOWNLOADS("downloads", "Downloads"),
    MORE("more", "More"),
}
