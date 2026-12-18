package id.zayi.films.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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

@OptIn(ExperimentalLayoutApi::class)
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
    var deleteDownloadAsk by remember { mutableStateOf(false) }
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
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconDiscButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                description = "Back",
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                "Film",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            if (download?.state == "done") {
                FactPill("Offline ready", Icons.Filled.DownloadDone, strong = true)
            }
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
                    // Backdrop hero. Poster is the art; scrim keeps
                    // the title readable over any cover, both themes.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(248.dp)
                            .shadow(10.dp, RoundedCornerShape(16.dp), clip = false)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                1.dp, MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(16.dp),
                            ),
                    ) {
                        PosterImage(
                            coverUrl = store.api.coverUrl(film.id, 720),
                            authHeader = store.api.authHeader(),
                            title = film.title,
                            hasCover = film.has_cover,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0xF214161A))
                                )
                            )
                        )
                        Column(
                            Modifier.align(Alignment.BottomStart)
                                .fillMaxWidth().padding(16.dp)
                        ) {
                            Text(
                                film.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                            )
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                film.year?.let { FactPill(it.toString()) }
                                formatDuration(film.duration_seconds)
                                    .takeIf { it.isNotBlank() }
                                    ?.let { FactPill(it, Icons.Filled.Schedule) }
                                formatBytes(film.size_bytes)
                                    .takeIf { it.isNotBlank() }
                                    ?.let { FactPill(it, Icons.Filled.Storage) }
                                if (film.width > 0) {
                                    FactPill("${film.width}x${film.height}")
                                }
                                if (film.watched) {
                                    FactPill("Watched", Icons.Filled.Check, true)
                                }
                                if (film.position_seconds > 0 && !film.watched) {
                                    FactPill(
                                        "${formatDuration(film.duration_seconds - film.position_seconds)} left",
                                        Icons.Filled.PlayArrow, true,
                                    )
                                }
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
                            icon = Icons.Filled.Replay,
                            onClick = { onPlay(film, 0) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BorderedButton(
                            text = when (download?.state) {
                                "done" -> "Downloaded"
                                "downloading" -> "Pause download"
                                "paused" -> "Resume download"
                                "waiting" -> "Pause download"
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
                            loading = watchedBusy,
                            modifier = Modifier.weight(1f),
                            selected = film.watched,
                        )
                    }
                    if (download != null) {
                        Spacer(Modifier.height(10.dp))
                        DangerButton(
                            "Delete download",
                            onClick = { deleteDownloadAsk = true },
                            icon = Icons.Filled.Delete,
                            modifier = Modifier.fillMaxWidth(),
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
                            "${downloadPercent(download)}% · " +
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
                        Column(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(House.Radius))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(House.Radius),
                                )
                                .padding(16.dp)
                        ) {
                            Text("About", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Text(film.overview,
                                style = MaterialTheme.typography.bodyLarge)
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(9.dp))
                        Text("Tracks", style = MaterialTheme.typography.titleMedium)
                    }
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
    if (deleteDownloadAsk && download != null) {
        AlertDialog(
            onDismissRequest = { deleteDownloadAsk = false },
            title = { Text("Delete this download?") },
            text = {
                Text(
                    "\"${card.title}\" will be removed from this device. " +
                        "It stays in All Films."
                )
            },
            confirmButton = {
                DangerButton("Delete", icon = Icons.Filled.Delete, onClick = {
                    store.deleteDownload(card.id)
                    deleteDownloadAsk = false
                })
            },
            dismissButton = {
                BorderedButton("Keep", onClick = { deleteDownloadAsk = false })
            },
        )
    }
}

fun downloadPercent(record: DownloadRecord?): Int =
    if (record != null && record.totalBytes > 0) {
        (100 * record.doneBytes / record.totalBytes).toInt()
    } else 0

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowChips(labels: List<String>, onClick: (String) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEach { label ->
            ActionChip(label, onClick = { onClick(label) })
        }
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark(46.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Look, player, downloads, and updates.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            FactPill("v${BuildConfig.VERSION_NAME}", strong = true)
        }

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AccountCircle, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    "Signed in as ${store.secrets.username.ifBlank { "you" }}",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Spacer(Modifier.height(10.dp))
            BorderedButton(
                "Sign out",
                icon = Icons.Filled.Logout,
                onClick = { signOutAsk = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SectionLabel("Look")
        LookPreview(settings)
        ToggleRow(
            "Light theme",
            "Off is the dark cinema look.",
            settings.lightTheme,
            icon = Icons.Filled.DarkMode,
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
        ToggleRow(
            "Reduce motion",
            "Stops press shrink, fades, and poster fade-in.",
            settings.reduceMotion,
        ) { store.settingsStore.update { s -> s.copy(reduceMotion = it) } }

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
        ToggleRow("Subtitles on", "When a film has subtitle tracks.", settings.subtitlesOn, icon = Icons.Filled.Subtitles) {
            store.settingsStore.update { s -> s.copy(subtitlesOn = it) }
        }
        ToggleRow(
            "Picture in picture",
            "Keep playing in a small window when you leave the app.",
            settings.pictureInPicture,
            icon = Icons.Filled.PictureInPictureAlt,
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
            icon = Icons.Filled.Wifi,
        ) { store.settingsStore.update { s -> s.copy(wifiOnlyDownloads = it) } }
        Row {
            FactPill(
                "Downloads use " +
                    formatBytes(store.storageTotalBytes()).ifBlank { "0 MB" } +
                    " on this device",
                Icons.Filled.Storage,
            )
        }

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
                icon = Icons.Filled.SystemUpdate,
                onClick = onShowUpdate,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            BorderedButton(
                "Changelog",
                icon = Icons.Filled.Info,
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
                DangerButton("Sign out", icon = Icons.Filled.Logout, onClick = {
                    signOutAsk = false
                    store.signOut()
                })
            },
            dismissButton = {
                BorderedButton("Stay", onClick = { signOutAsk = false })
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
                BorderedButton("Close", onClick = { changelogAsk = false })
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.width(4.dp).height(22.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.titleLarge)
    }
}

/** Live look preview: cover size and theme show at once. */
@Composable
private fun LookPreview(settings: id.zayi.films.data.Settings) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(House.Radius), clip = false)
            .clip(RoundedCornerShape(House.Radius))
            .background(scheme.surface)
            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(House.Radius))
            .padding(16.dp)
    ) {
        Text("Preview", style = MaterialTheme.typography.titleSmall,
            color = scheme.primary)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) { index ->
                Column(Modifier.weight(1f)) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(House.Radius))
                            .background(scheme.surfaceContainerHigh)
                            .border(1.dp, scheme.outlineVariant,
                                RoundedCornerShape(House.Radius)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.Movie,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        listOf("Film one", "Film two", "Film three")[index],
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                    )
                    if (settings.showDuration) {
                        Text("2024 · 1h 40m",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (settings.lightTheme) "Light look, ${settings.coverSize.label.lowercase()} covers."
            else "Dark cinema look, ${settings.coverSize.label.lowercase()} covers.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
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
        shape = RoundedCornerShape(House.DialogRadius),
        containerColor = MaterialTheme.colorScheme.surface,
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("Checking the update server.")
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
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
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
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
                PrimaryButton(
                    text = updateButtonLabel(
                        info?.version, checking, downloading, downloadedVersion
                    ),
                    icon = Icons.Filled.Download,
                    loading = downloading,
                    enabled = !checking && !downloading,
                    onClick = { downloadAndInstall() },
                )
            }
        },
        dismissButton = {
            BorderedButton(
                text = if (info != null) "Later" else "Close",
                enabled = !downloading,
                onClick = onDismiss,
            )
        },
    )
}
