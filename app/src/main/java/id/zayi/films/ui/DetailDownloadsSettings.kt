package id.zayi.films.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import id.zayi.films.BuildConfig
import id.zayi.films.data.ApiException
import id.zayi.films.data.AppStore
import id.zayi.films.data.CoverSize
import id.zayi.films.data.DownloadRecord
import id.zayi.films.data.FilmCard
import id.zayi.films.data.FilmDetail
import id.zayi.films.data.SubtitleSize
import id.zayi.films.data.UpdateInfo
import id.zayi.films.data.parseChangelog
import id.zayi.films.data.updateBadgeVersion
import id.zayi.films.data.updateButtonLabel
import kotlinx.coroutines.launch
import java.io.File

// ---------------------------------------------------------------- detail

@Composable
fun DetailScreen(
    store: AppStore,
    card: FilmCard,
    onBack: () -> Unit,
    onPlay: (FilmDetail, Long) -> Unit,
    onSearch: (String) -> Unit,
) {
    var detail by remember(card.id) { mutableStateOf<FilmDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var watchedBusy by remember { mutableStateOf(false) }
    val downloads by store.local.downloads.collectAsState()
    val download = downloads.firstOrNull { it.filmId == card.id }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(card.id) {
        try {
            detail = store.api.detail(card.id)
        } catch (e: ApiException) {
            if (e.signedOut) store.onSignedOut() else error = e.message
        } catch (e: Exception) {
            // Offline with a download: detail from the card is enough.
            if (store.downloadedFile(card.id) != null) {
                detail = FilmDetail(
                    id = card.id, title = card.title, year = card.year,
                    duration_seconds = card.duration_seconds,
                    size_bytes = card.size_bytes, actors = card.actors,
                    genres = card.genres, countries = card.countries,
                    studio = card.studio, watched = card.watched,
                    position_seconds = download?.positionSeconds ?: card.position_seconds,
                    has_cover = card.has_cover,
                )
            } else {
                error = "This film did not load. Try again."
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                "Film",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
        }
        when {
            detail == null && error != null -> ErrorState(error.orEmpty()) {
                error = null
                scope.launch {
                    runCatching { detail = store.api.detail(card.id) }
                        .onFailure { error = "This film did not load. Try again." }
                }
            }
            detail == null -> LoadingState("Loading film")
            else -> {
                val film = detail!!
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    Row {
                        Box(
                            Modifier
                                .width(140.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(House.Radius))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(
                                    1.dp, MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(House.Radius),
                                ),
                        ) {
                            Box(
                                Modifier.fillMaxSize().padding(10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    film.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (film.has_cover) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(store.api.coverUrl(film.id, 480))
                                        .addHeader(
                                            store.api.authHeader().first,
                                            store.api.authHeader().second,
                                        )
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(film.title, style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(8.dp))
                            val facts = listOfNotNull(
                                film.year?.toString(),
                                formatDuration(film.duration_seconds)
                                    .takeIf { it.isNotBlank() },
                                formatBytes(film.size_bytes).takeIf { it.isNotBlank() },
                                if (film.width > 0) "${film.width}x${film.height}" else null,
                            ).joinToString(" · ")
                            Text(
                                facts,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (film.position_seconds > 0 && !film.watched) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Stopped at ${formatClock(film.position_seconds)}. " +
                                        "${formatDuration(film.duration_seconds - film.position_seconds)} left.",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            if (film.watched) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Watched",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            if (download?.state == "done") {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Downloaded. Plays offline.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton(
                        text = if (film.position_seconds > 5 && !film.watched) {
                            "Resume at ${formatClock(film.position_seconds)}"
                        } else {
                            "Play"
                        },
                        onClick = { onPlay(film, film.position_seconds) },
                        icon = Icons.Filled.PlayArrow,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (film.position_seconds > 5 && !film.watched) {
                        Spacer(Modifier.height(10.dp))
                        BorderedButton(
                            "Play from start",
                            onClick = { onPlay(film, 0) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BorderedButton(
                            text = when (download?.state) {
                                "done" -> "Downloaded"
                                "downloading" -> "Downloading ${downloadPercent(download)}%"
                                "paused" -> "Resume download"
                                "waiting" -> "Download waiting"
                                else -> "Download"
                            },
                            onClick = {
                                when (download?.state) {
                                    "done" -> store.notice = "Already downloaded."
                                    "downloading", "waiting" ->
                                        store.pauseDownload(film.id)
                                    "paused" -> store.resumeDownload(film.id)
                                    else -> store.startDownload(film.toCard())
                                }
                            },
                            icon = Icons.Filled.Download,
                            modifier = Modifier.weight(1f),
                            selected = download?.state == "done",
                        )
                        BorderedButton(
                            text = if (film.watched) "Watched" else "Mark watched",
                            onClick = {
                                if (watchedBusy) return@BorderedButton
                                watchedBusy = true
                                scope.launch {
                                    try {
                                        store.api.watched(film.id, !film.watched)
                                        detail = film.copy(
                                            watched = !film.watched,
                                            position_seconds = if (!film.watched) 0
                                            else film.position_seconds,
                                        )
                                        store.refreshHome()
                                    } catch (e: Exception) {
                                        store.notice =
                                            "That did not save. Check your connection."
                                    } finally {
                                        watchedBusy = false
                                    }
                                }
                            },
                            icon = Icons.Filled.Check,
                            modifier = Modifier.weight(1f),
                            selected = film.watched,
                        )
                    }
                    if (download != null && download.state != "done") {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = {
                                if (download.totalBytes > 0) {
                                    (download.doneBytes.toFloat() / download.totalBytes)
                                        .coerceIn(0f, 1f)
                                } else 0f
                            },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            "${formatBytes(download.doneBytes)} of " +
                                formatBytes(download.totalBytes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    val chips = (film.actors + film.genres + film.countries +
                        listOf(film.studio)).filter { it.isNotBlank() }.distinct()
                    if (chips.isNotEmpty()) {
                        Text("Find more like this", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        FlowChips(chips) { onSearch(it) }
                        Spacer(Modifier.height(20.dp))
                    }
                    if (film.overview.isNotBlank()) {
                        Text("About", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(film.overview)
                        Spacer(Modifier.height(20.dp))
                    }
                    Text("Tracks", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Audio: " + if (film.audio_tracks.isEmpty()) {
                            "one track"
                        } else {
                            film.audio_tracks.joinToString(", ") {
                                it.title.ifBlank { it.codec }
                            }
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Subtitles: " + if (film.subtitle_tracks.isEmpty()) {
                            "none in this film"
                        } else {
                            film.subtitle_tracks.joinToString(", ") {
                                it.title.ifBlank { it.language }
                            }
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (film.added_at.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Added ${film.added_at.take(10)}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}

fun downloadPercent(record: DownloadRecord?): Int =
    if (record != null && record.totalBytes > 0) {
        (100 * record.doneBytes / record.totalBytes).toInt()
    } else 0

@Composable
fun FlowChips(labels: List<String>, onClick: (String) -> Unit) {
    var row = mutableListOf<String>()
    val rows = mutableListOf<List<String>>()
    var width = 0
    for (label in labels) {
        val w = label.length + 4
        if (width + w > 42 && row.isNotEmpty()) {
            rows += row
            row = mutableListOf()
            width = 0
        }
        row += label
        width += w
    }
    if (row.isNotEmpty()) rows += row
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { labelsInRow ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                labelsInRow.forEach { label ->
                    ActionChip(label, onClick = { onClick(label) })
                }
            }
        }
    }
}

// ---------------------------------------------------------------- downloads

@Composable
fun DownloadsScreen(
    store: AppStore,
    onPlayDownload: (DownloadRecord) -> Unit,
    onOpenFilm: (FilmCard) -> Unit,
) {
    val downloads by store.local.downloads.collectAsState()
    var deleteTarget by remember { mutableStateOf<DownloadRecord?>(null) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Downloads", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (downloads.isEmpty()) "Films you download play offline."
            else "${downloads.size} films · ${formatBytes(store.storageTotalBytes())} on this device",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(16.dp))
        if (downloads.isEmpty()) {
            EmptyState(
                "No downloads yet. Open a film and tap Download."
            )
        } else {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                downloads.forEach { record ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(House.Radius))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(
                                1.dp, MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(House.Radius),
                            )
                            .padding(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    record.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                )
                                Text(
                                    listOfNotNull(
                                        record.year?.toString(),
                                        formatDuration(record.durationSeconds)
                                            .takeIf { it.isNotBlank() },
                                        formatBytes(
                                            if (record.state == "done") record.doneBytes
                                            else record.totalBytes
                                        ).takeIf { it.isNotBlank() },
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    when (record.state) {
                                        "done" -> "Ready offline" +
                                            if (record.positionSeconds > 5) {
                                                " · stopped at " +
                                                    formatClock(record.positionSeconds)
                                            } else ""
                                        "downloading" -> "Downloading ${downloadPercent(record)}%"
                                        "paused" -> "Paused at ${downloadPercent(record)}%"
                                        "waiting" -> "Waiting. " +
                                            "It runs when the connection allows."
                                        else -> "Did not finish. Tap Resume."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(onClick = { deleteTarget = record }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete download",
                                )
                            }
                        }
                        if (record.state != "done") {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = {
                                    if (record.totalBytes > 0) {
                                        (record.doneBytes.toFloat() / record.totalBytes)
                                            .coerceIn(0f, 1f)
                                    } else 0f
                                },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (record.state == "done") {
                                PrimaryButton(
                                    "Play",
                                    onClick = { onPlayDownload(record) },
                                    icon = Icons.Filled.PlayArrow,
                                    modifier = Modifier.weight(1f),
                                )
                            } else if (record.state == "downloading" ||
                                record.state == "waiting"
                            ) {
                                BorderedButton(
                                    "Pause",
                                    onClick = { store.pauseDownload(record.filmId) },
                                    icon = Icons.Filled.Pause,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                PrimaryButton(
                                    "Resume",
                                    onClick = { store.resumeDownload(record.filmId) },
                                    icon = Icons.Filled.Download,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            BorderedButton(
                                "Details",
                                onClick = {
                                    onOpenFilm(
                                        FilmCard(
                                            id = record.filmId,
                                            title = record.title,
                                            year = record.year,
                                            duration_seconds = record.durationSeconds,
                                            size_bytes = record.totalBytes,
                                            position_seconds = record.positionSeconds,
                                            has_cover = true,
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    deleteTarget?.let { record ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete this download?") },
            text = {
                Text(
                    "\"${record.title}\" will be removed from this device. " +
                        "It stays in your library."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    store.deleteDownload(record.filmId)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Keep") }
            },
        )
    }
}

// ---------------------------------------------------------------- settings

@Composable
fun SettingsScreen(store: AppStore, onShowUpdate: () -> Unit) {
    val settings by store.settingsStore.settings.collectAsState()
    var signOutAsk by remember { mutableStateOf(false) }
    var changelogAsk by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val badge = updateBadgeVersion(
        settings.updateAvailableVersion, BuildConfig.VERSION_NAME
    )

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        SectionLabel("Account")
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(House.Radius))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    1.dp, MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(House.Radius),
                )
                .padding(16.dp),
        ) {
            Text(
                "Signed in as ${store.secrets.username.ifBlank { "you" }}",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(10.dp))
            BorderedButton(
                "Sign out",
                onClick = { signOutAsk = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SectionLabel("Look")
        ToggleRow(
            "Light theme",
            "Off is the dark cinema look.",
            settings.lightTheme,
        ) { store.settingsStore.update { s -> s.copy(lightTheme = it) } }
        ChoiceRow(
            "Cover size",
            CoverSize.entries.map { it.label },
            CoverSize.entries.indexOf(settings.coverSize),
        ) { index ->
            store.settingsStore.update { it.copy(coverSize = CoverSize.entries[index]) }
        }
        ToggleRow("Watched mark on covers", "", settings.showWatchedMark) {
            store.settingsStore.update { s -> s.copy(showWatchedMark = it) }
        }
        ToggleRow("Duration on cards", "", settings.showDuration) {
            store.settingsStore.update { s -> s.copy(showDuration = it) }
        }
        ToggleRow("Progress bar on cards", "", settings.showProgressBar) {
            store.settingsStore.update { s -> s.copy(showProgressBar = it) }
        }
        ToggleRow(
            "Floating continue button",
            "One tap resumes the last film.",
            settings.floatingContinue,
        ) { store.settingsStore.update { s -> s.copy(floatingContinue = it) } }

        SectionLabel("Player")
        ChoiceRow(
            "Subtitle size",
            SubtitleSize.entries.map { it.label },
            SubtitleSize.entries.indexOf(settings.subtitleSize),
        ) { index ->
            store.settingsStore.update {
                it.copy(subtitleSize = SubtitleSize.entries[index])
            }
        }
        ToggleRow("Subtitles on", "When a film has subtitle tracks.", settings.subtitlesOn) {
            store.settingsStore.update { s -> s.copy(subtitlesOn = it) }
        }
        ToggleRow(
            "Picture in picture",
            "Keep playing in a small window when you leave the app.",
            settings.pictureInPicture,
        ) { store.settingsStore.update { s -> s.copy(pictureInPicture = it) } }
        ToggleRow("Keep screen on while playing", "", settings.keepScreenOn) {
            store.settingsStore.update { s -> s.copy(keepScreenOn = it) }
        }
        ToggleRow(
            "Play the smaller copy",
            "The server makes a smaller copy. Use it on a slow " +
                "connection, or when the original does not play.",
            settings.smallerCopy,
        ) { store.settingsStore.update { s -> s.copy(smallerCopy = it) } }

        SectionLabel("Downloads")
        ToggleRow(
            "Download on Wi-Fi only",
            "Off also allows phone data.",
            settings.wifiOnlyDownloads,
        ) { store.settingsStore.update { s -> s.copy(wifiOnlyDownloads = it) } }
        Text(
            "Downloads use ${formatBytes(store.storageTotalBytes()).ifBlank { "0 MB" }} " +
                "on this device.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )

        SectionLabel("Updates")
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(House.Radius))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    1.dp, MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(House.Radius),
                )
                .padding(16.dp),
        ) {
            Text("Zayi Films ${BuildConfig.VERSION_NAME}")
            if (badge != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Update $badge is ready.",
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = updateButtonLabel(badge, checking = false, downloading = false),
                onClick = onShowUpdate,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            BorderedButton(
                "Changelog",
                onClick = { changelogAsk = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (signOutAsk) {
        AlertDialog(
            onDismissRequest = { signOutAsk = false },
            title = { Text("Sign out?") },
            text = {
                Text(
                    "Downloads stay on this device. " +
                        "You sign in again with your ID and password."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    signOutAsk = false
                    store.signOut()
                }) { Text("Sign out") }
            },
            dismissButton = {
                TextButton(onClick = { signOutAsk = false }) { Text("Stay") }
            },
        )
    }

    if (changelogAsk) {
        val releases = remember {
            runCatching {
                val text = context.assets.open("CHANGELOG.md")
                    .bufferedReader().readText()
                parseChangelog(text)
            }.getOrDefault(emptyList())
        }
        AlertDialog(
            onDismissRequest = { changelogAsk = false },
            title = { Text("Changelog") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    releases.forEach { release ->
                        Text(
                            "${release.version}  ${release.date}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        release.blocks.forEach { block ->
                            Text(block, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    if (releases.isEmpty()) Text("No changelog in this build.")
                }
            },
            confirmButton = {
                TextButton(onClick = { changelogAsk = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(text, style = MaterialTheme.typography.titleMedium)
}

/**
 * Update dialog: changelog first, then Download, then Install.
 * The downloaded file is kept and checked, as in Zayi Reader.
 */
@Composable
fun UpdateDialog(store: AppStore, onDismiss: () -> Unit) {
    var checking by remember { mutableStateOf(true) }
    var info by remember { mutableStateOf<UpdateInfo?>(store.updateInfo) }
    var message by remember { mutableStateOf<String?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var downloaded by remember { mutableStateOf<File?>(null) }
    var downloadedVersion by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            val fresh = store.updates.check(AppStore.UPDATE_REPO, store.secrets.serverUrl)
            info = fresh
            store.updateInfo = fresh
            store.settingsStore.update {
                it.copy(
                    updateAvailableVersion = fresh?.version ?: "",
                    lastUpdateCheckMs = System.currentTimeMillis(),
                )
            }
            val kept = store.updates.downloadedUpdate(fresh?.version)
            if (kept != null) {
                downloaded = kept.file
                downloadedVersion = kept.version
            }
            if (fresh == null && kept == null) {
                message = "You have the newest version."
            }
        } catch (e: Exception) {
            message = e.message ?: "Could not check for updates. Try again later."
        } finally {
            checking = false
        }
    }

    fun downloadAndInstall() {
        val target = info ?: return
        if (downloading) return
        downloading = true
        message = null
        scope.launch {
            try {
                val file = downloaded?.takeIf { downloadedVersion == target.version }
                    ?: store.updates.download(target) { done, total ->
                        progress = if (total > 0) done.toFloat() / total else 0f
                    }
                downloaded = file
                downloadedVersion = target.version
                if (!store.updates.canInstall()) {
                    message = "Allow installs from Zayi Films, then tap Install update."
                    store.appContext.startActivity(store.updates.installPermissionIntent())
                } else if (!store.updates.install(file)) {
                    message = "The update could not be opened for install. " +
                        "Tap Install update to try again. The download is kept."
                } else {
                    onDismiss()
                }
            } catch (e: Exception) {
                message = e.message
                    ?: "The update did not download. Check your connection and try again."
            } finally {
                downloading = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        title = {
            Text(
                when {
                    checking -> "Checking for updates"
                    info != null -> "Update ${info!!.version}"
                    else -> "Updates"
                }
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (checking) {
                    Text("One moment.")
                }
                info?.let { update ->
                    if (update.changelog.isNotBlank()) {
                        Text(update.changelog)
                        Spacer(Modifier.height(12.dp))
                    }
                    if (update.apkSize > 0) {
                        Text(
                            "Size ${formatBytes(update.apkSize)}.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (downloading) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "Downloading ${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (message != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(message.orEmpty())
                }
            }
        },
        confirmButton = {
            if (info != null) {
                TextButton(
                    onClick = { downloadAndInstall() },
                    enabled = !checking && !downloading,
                ) {
                    Text(
                        updateButtonLabel(
                            info?.version, checking, downloading, downloadedVersion
                        )
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !downloading) {
                Text(if (info != null) "Later" else "Close")
            }
        },
    )
}
