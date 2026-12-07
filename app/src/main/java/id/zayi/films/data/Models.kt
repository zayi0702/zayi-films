package id.zayi.films.data

import kotlinx.serialization.Serializable

@Serializable
data class FilmCard(
    val id: String = "",
    val title: String = "",
    val year: Int? = null,
    val duration_seconds: Long = 0,
    val size_bytes: Long = 0,
    val actors: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val countries: List<String> = emptyList(),
    val studio: String = "",
    val added_at: String = "",
    val watched: Boolean = false,
    val position_seconds: Long = 0,
    val progress_percent: Double = 0.0,
    val has_cover: Boolean = false,
    val container: String = "",
) {
    val tagLine: String
        get() = listOf(
            actors.firstOrNull().orEmpty(),
            genres.take(2).joinToString(", "),
            countries.firstOrNull().orEmpty(),
        ).filter { it.isNotBlank() }.joinToString(" · ")

    val remainingSeconds: Long
        get() = (duration_seconds - position_seconds).coerceAtLeast(0)
}

@Serializable
data class TrackInfo(
    val index: Int? = null,
    val language: String = "",
    val title: String = "",
    val codec: String = "",
    val external: Boolean = false,
    val default: Boolean = false,
)

@Serializable
data class PersonInfo(val name: String = "", val role: String = "")

@Serializable
data class FilmDetail(
    val id: String = "",
    val title: String = "",
    val year: Int? = null,
    val duration_seconds: Long = 0,
    val size_bytes: Long = 0,
    val actors: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val countries: List<String> = emptyList(),
    val studio: String = "",
    val added_at: String = "",
    val watched: Boolean = false,
    val position_seconds: Long = 0,
    val progress_percent: Double = 0.0,
    val has_cover: Boolean = false,
    val overview: String = "",
    val people: List<PersonInfo> = emptyList(),
    val container: String = "",
    val audio_tracks: List<TrackInfo> = emptyList(),
    val subtitle_tracks: List<TrackInfo> = emptyList(),
    val video_codec: String = "",
    val width: Int = 0,
    val height: Int = 0,
) {
    fun toCard(): FilmCard = FilmCard(
        id, title, year, duration_seconds, size_bytes, actors, genres,
        countries, studio, added_at, watched, position_seconds,
        progress_percent, has_cover, container,
    )
}

// The server sends "continue", a Kotlin keyword. Decode by hand.
@Serializable
data class HomeResponse(val total: Int = 0, val rows: Map<String, List<FilmCard>> = emptyMap()) {
    val continueRow: List<FilmCard> get() = rows["continue"].orEmpty()
    val recommended: List<FilmCard> get() = rows["recommended"].orEmpty()
    val random: List<FilmCard> get() = rows["random"].orEmpty()
    val recent: List<FilmCard> get() = rows["recent"].orEmpty()
}

@Serializable
data class FilmsPage(
    val items: List<FilmCard> = emptyList(),
    val page: Int = 1,
    val pages: Int = 1,
    val total: Int = 0,
)

@Serializable
data class FilterOption(val name: String = "", val count: Int = 0)

@Serializable
data class FiltersResponse(
    val actors: List<FilterOption> = emptyList(),
    val genres: List<FilterOption> = emptyList(),
    val countries: List<FilterOption> = emptyList(),
    val studios: List<FilterOption> = emptyList(),
    val years: List<Int> = emptyList(),
    val total: Int = 0,
)

@Serializable
data class LoginResponse(val token: String = "", val username: String = "")

@Serializable
data class MeResponse(val username: String = "", val device: String = "")

/** One offline download, kept on the device. */
@Serializable
data class DownloadRecord(
    val filmId: String,
    val title: String,
    val year: Int? = null,
    val durationSeconds: Long = 0,
    val totalBytes: Long = 0,
    val doneBytes: Long = 0,
    /** waiting, downloading, paused, done, failed */
    val state: String = "waiting",
    val fileName: String = "",
    val positionSeconds: Long = 0,
    val addedAt: Long = 0,
)

/** A progress write waiting for a connection. Newest per film wins. */
@Serializable
data class QueuedProgress(
    val filmId: String,
    val positionSeconds: Long,
    val finished: Boolean,
    val at: Long,
)
