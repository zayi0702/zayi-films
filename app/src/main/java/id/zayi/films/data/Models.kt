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

    /**
     * Apply a just-saved place to the cards already on screen.
     * Continue Watching is then right at once, also offline,
     * before the next server answer. A finished film leaves
     * Continue Watching. Other rows keep the film, marked.
     */
    fun withProgress(filmId: String, positionSeconds: Long, finished: Boolean): HomeResponse {
        fun patch(card: FilmCard): FilmCard {
            if (card.id != filmId) return card
            val pos = if (finished) 0 else positionSeconds
            val pct = if (finished || card.duration_seconds <= 0) 0.0
                else (pos * 100.0 / card.duration_seconds).coerceIn(0.0, 100.0)
            return card.copy(
                position_seconds = pos,
                progress_percent = pct,
                watched = finished || card.watched,
            )
        }
        val next = rows.mapValues { (name, cards) ->
            val patched = cards.map(::patch)
            if (name == "continue") {
                if (finished) patched.filter { it.id != filmId }
                else patched.sortedByDescending { it.id == filmId }
            } else patched
        }
        return copy(rows = next)
    }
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

/** One Library entry: a finished film, a downloaded film, or both. */
data class LibraryEntry(
    val film: FilmCard,
    val finished: Boolean,
    val downloaded: Boolean,
    /** The download record, any state, when one exists. */
    val download: DownloadRecord? = null,
)

/**
 * Library = finished watched + downloads, one entry per film.
 * Downloads in every state show here; there is no Downloads tab.
 * A film in both sets shows once, with both marks.
 */
fun mergeLibrary(
    finished: List<FilmCard>,
    downloads: List<DownloadRecord>,
): List<LibraryEntry> {
    val byId = downloads.associateBy { it.filmId }
    val entries = finished.map {
        LibraryEntry(
            it.copy(watched = true), finished = true,
            downloaded = it.id in byId, download = byId[it.id],
        )
    }.toMutableList()
    val seen = finished.map { it.id }.toSet()
    for (record in downloads) {
        if (record.filmId in seen) continue
        entries += LibraryEntry(
            film = FilmCard(
                id = record.filmId,
                title = record.title,
                year = record.year,
                duration_seconds = record.durationSeconds,
                size_bytes = record.totalBytes,
                position_seconds = record.positionSeconds,
                has_cover = true,
            ),
            finished = false,
            downloaded = true,
            download = record,
        )
    }
    return entries.sortedBy { it.film.title.lowercase() }
}
