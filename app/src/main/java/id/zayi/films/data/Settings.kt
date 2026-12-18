package id.zayi.films.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class CoverSize(val label: String, val widthDp: Int) {
    SMALL("Small", 96),
    MEDIUM("Medium", 120),
    LARGE("Large", 148),
}

enum class SubtitleSize(val label: String, val scale: Float) {
    SMALL("Small", 0.8f),
    MEDIUM("Medium", 1.0f),
    LARGE("Large", 1.3f),
}

/** Every look and player choice. Toggles hide, they do not remove. */
data class Settings(
    val lightTheme: Boolean = false,
    val coverSize: CoverSize = CoverSize.MEDIUM,
    val showWatchedMark: Boolean = true,
    val showDuration: Boolean = true,
    val showProgressBar: Boolean = true,
    val floatingContinue: Boolean = true,
    val reduceMotion: Boolean = false,
    val subtitleSize: SubtitleSize = SubtitleSize.MEDIUM,
    val subtitlesOn: Boolean = true,
    val pictureInPicture: Boolean = true,
    val keepScreenOn: Boolean = true,
    val smallerCopy: Boolean = false,
    val wifiOnlyDownloads: Boolean = true,
    val lastFilmId: String = "",
    val lastFilmTitle: String = "",
    val lastPositionSeconds: Long = 0,
    val updateAvailableVersion: String = "",
    val lastUpdateCheckMs: Long = 0,
)

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("zayi_films_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private fun load(): Settings = Settings(
        lightTheme = prefs.getBoolean("light_theme", false),
        coverSize = runCatching {
            CoverSize.valueOf(prefs.getString("cover_size", "MEDIUM") ?: "MEDIUM")
        }.getOrDefault(CoverSize.MEDIUM),
        showWatchedMark = prefs.getBoolean("show_watched", true),
        showDuration = prefs.getBoolean("show_duration", true),
        showProgressBar = prefs.getBoolean("show_progress", true),
        floatingContinue = prefs.getBoolean("floating_continue", true),
        reduceMotion = prefs.getBoolean("reduce_motion", false),
        subtitleSize = runCatching {
            SubtitleSize.valueOf(prefs.getString("subtitle_size", "MEDIUM") ?: "MEDIUM")
        }.getOrDefault(SubtitleSize.MEDIUM),
        subtitlesOn = prefs.getBoolean("subtitles_on", true),
        pictureInPicture = prefs.getBoolean("pip", true),
        keepScreenOn = prefs.getBoolean("keep_screen_on", true),
        smallerCopy = prefs.getBoolean("smaller_copy", false),
        wifiOnlyDownloads = prefs.getBoolean("wifi_only", true),
        lastFilmId = prefs.getString("last_film_id", "") ?: "",
        lastFilmTitle = prefs.getString("last_film_title", "") ?: "",
        lastPositionSeconds = prefs.getLong("last_position", 0),
        updateAvailableVersion = prefs.getString("update_version", "") ?: "",
        lastUpdateCheckMs = prefs.getLong("last_update_check", 0),
    )

    fun update(transform: (Settings) -> Settings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putBoolean("light_theme", next.lightTheme)
            .putString("cover_size", next.coverSize.name)
            .putBoolean("show_watched", next.showWatchedMark)
            .putBoolean("show_duration", next.showDuration)
            .putBoolean("show_progress", next.showProgressBar)
            .putBoolean("floating_continue", next.floatingContinue)
            .putBoolean("reduce_motion", next.reduceMotion)
            .putString("subtitle_size", next.subtitleSize.name)
            .putBoolean("subtitles_on", next.subtitlesOn)
            .putBoolean("pip", next.pictureInPicture)
            .putBoolean("keep_screen_on", next.keepScreenOn)
            .putBoolean("smaller_copy", next.smallerCopy)
            .putBoolean("wifi_only", next.wifiOnlyDownloads)
            .putString("last_film_id", next.lastFilmId)
            .putString("last_film_title", next.lastFilmTitle)
            .putLong("last_position", next.lastPositionSeconds)
            .putString("update_version", next.updateAvailableVersion)
            .putLong("last_update_check", next.lastUpdateCheckMs)
            .apply()
    }
}

/** Downloads and the offline progress queue, kept as small JSON lists. */
class LocalStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("zayi_films_local", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _downloads = MutableStateFlow(loadDownloads())
    val downloads: StateFlow<List<DownloadRecord>> = _downloads.asStateFlow()

    private fun loadDownloads(): List<DownloadRecord> = runCatching {
        json.decodeFromString<List<DownloadRecord>>(
            prefs.getString("downloads", "[]") ?: "[]"
        )
    }.getOrDefault(emptyList())

    @Synchronized
    fun saveDownloads(list: List<DownloadRecord>) {
        _downloads.value = list
        prefs.edit().putString("downloads", json.encodeToString(list)).apply()
    }

    @Synchronized
    fun upsertDownload(record: DownloadRecord) {
        val list = _downloads.value.toMutableList()
        val at = list.indexOfFirst { it.filmId == record.filmId }
        if (at >= 0) list[at] = record else list.add(0, record)
        saveDownloads(list)
    }

    @Synchronized
    fun updateDownload(filmId: String, transform: (DownloadRecord) -> DownloadRecord) {
        saveDownloads(_downloads.value.map {
            if (it.filmId == filmId) transform(it) else it
        })
    }

    @Synchronized
    fun removeDownload(filmId: String) {
        saveDownloads(_downloads.value.filter { it.filmId != filmId })
    }

    fun download(filmId: String): DownloadRecord? =
        _downloads.value.firstOrNull { it.filmId == filmId }

    // --- offline progress queue ---
    @Synchronized
    fun queueProgress(item: QueuedProgress) {
        val list = queuedProgress().filter { it.filmId != item.filmId } + item
        prefs.edit().putString("progress_queue", json.encodeToString(list)).apply()
    }

    fun queuedProgress(): List<QueuedProgress> = runCatching {
        json.decodeFromString<List<QueuedProgress>>(
            prefs.getString("progress_queue", "[]") ?: "[]"
        )
    }.getOrDefault(emptyList())

    @Synchronized
    fun clearQueued(filmId: String, at: Long) {
        val list = queuedProgress().filter {
            !(it.filmId == filmId && it.at <= at)
        }
        prefs.edit().putString("progress_queue", json.encodeToString(list)).apply()
    }

    // --- home cache: cache first, then the server answer ---
    fun cacheHome(raw: String) {
        prefs.edit().putString("home_cache", raw)
            .putLong("home_cache_at", System.currentTimeMillis()).apply()
    }

    fun cachedHome(): String? = prefs.getString("home_cache", null)

    // --- filters cache: pickers work offline on a cold start ---
    fun cacheFilters(raw: String) {
        prefs.edit().putString("filters_cache", raw)
            .putLong("filters_cache_at", System.currentTimeMillis()).apply()
    }

    fun cachedFilters(): String? = prefs.getString("filters_cache", null)

    /** Sign-out drops the saved home and filters answers.
     *  The next sign-in must not see the last viewer's rows. */
    fun clearCaches() {
        prefs.edit()
            .remove("home_cache").remove("home_cache_at")
            .remove("filters_cache").remove("filters_cache_at")
            .apply()
    }
}
