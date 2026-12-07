package id.zayi.films

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import id.zayi.films.data.AppStore
import id.zayi.films.data.DownloadRecord
import id.zayi.films.data.FilmCard
import id.zayi.films.data.FilmDetail
import id.zayi.films.data.updateBadgeVersion
import id.zayi.films.player.PlayerScreen
import id.zayi.films.player.PlayerSession
import id.zayi.films.ui.AllFilmsScreen
import id.zayi.films.ui.ContinueFloatingButton
import id.zayi.films.ui.DetailScreen
import id.zayi.films.ui.DownloadsScreen
import id.zayi.films.ui.HomeScreen
import id.zayi.films.ui.LoginScreen
import id.zayi.films.ui.SettingsScreen
import id.zayi.films.ui.UpdateDialog
import id.zayi.films.ui.ZayiFilmsTheme
import kotlinx.coroutines.launch
import java.io.File

class ZayiApp : Application()

private enum class Tab(val label: String) {
    HOME("Home"), ALL("All Films"), DOWNLOADS("Downloads"), SETTINGS("Settings")
}

private sealed interface Destination {
    data class Detail(val card: FilmCard) : Destination
    data class Play(
        val film: FilmDetail,
        val startSeconds: Long,
        val localFile: File?,
    ) : Destination
}

class MainActivity : ComponentActivity() {
    private lateinit var store: AppStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = AppStore(applicationContext)
        store.flushProgressQueue()
        store.checkUpdatesQuiet()
        setContent {
            val settings by store.settingsStore.settings.collectAsState()
            ZayiFilmsTheme(light = settings.lightTheme) {
                FilmsRoot(store)
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PlayerSession.inPictureInPicture.value = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        PlayerSession.onUserLeave?.invoke()
    }
}

@Composable
private fun FilmsRoot(store: AppStore) {
    val settings by store.settingsStore.settings.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(Tab.HOME) }
    var destination by remember { mutableStateOf<Destination?>(null) }
    var allQuery by remember { mutableStateOf("") }
    var allQuerySeed by remember { mutableStateOf(0) }
    var showUpdate by remember { mutableStateOf(false) }

    LaunchedEffect(store.notice) {
        store.notice?.let { text ->
            snackbar.showSnackbar(text)
            store.notice = null
        }
    }

    if (!store.loggedIn) {
        Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                LoginScreen(store)
            }
        }
        return
    }

    fun openFilm(card: FilmCard) {
        destination = Destination.Detail(card)
    }

    fun playDetail(film: FilmDetail, startSeconds: Long) {
        destination = Destination.Play(
            film, startSeconds, store.downloadedFile(film.id)
        )
    }

    fun playCard(card: FilmCard) {
        // Continue cards play in one tap. Detail loads behind it
        // only for track facts; the card is enough to start.
        scope.launch {
            val detail = runCatching { store.api.detail(card.id) }.getOrNull()
                ?: FilmDetail(
                    id = card.id, title = card.title, year = card.year,
                    duration_seconds = card.duration_seconds,
                    size_bytes = card.size_bytes, actors = card.actors,
                    genres = card.genres, countries = card.countries,
                    studio = card.studio, watched = card.watched,
                    position_seconds = card.position_seconds,
                    has_cover = card.has_cover,
                )
            playDetail(detail, detail.position_seconds)
        }
    }

    fun searchFor(query: String) {
        allQuery = query
        allQuerySeed++
        tab = Tab.ALL
        destination = null
    }

    val current = destination
    if (current is Destination.Play) {
        PlayerScreen(
            store = store,
            film = current.film,
            startSeconds = current.startSeconds,
            localFile = current.localFile,
            onBack = {
                destination = null
                store.refreshHome()
            },
        )
        return
    }

    val badge = updateBadgeVersion(
        settings.updateAvailableVersion, BuildConfig.VERSION_NAME
    )
    val showFloating = settings.floatingContinue &&
        settings.lastFilmId.isNotBlank() &&
        current == null

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == Tab.HOME && current == null,
                    onClick = { tab = Tab.HOME; destination = null },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text(Tab.HOME.label) },
                )
                NavigationBarItem(
                    selected = tab == Tab.ALL && current == null,
                    onClick = { tab = Tab.ALL; destination = null },
                    icon = { Icon(Icons.Filled.Movie, contentDescription = null) },
                    label = { Text(Tab.ALL.label) },
                )
                NavigationBarItem(
                    selected = tab == Tab.DOWNLOADS && current == null,
                    onClick = { tab = Tab.DOWNLOADS; destination = null },
                    icon = { Icon(Icons.Filled.Download, contentDescription = null) },
                    label = { Text(Tab.DOWNLOADS.label) },
                )
                NavigationBarItem(
                    selected = tab == Tab.SETTINGS && current == null,
                    onClick = { tab = Tab.SETTINGS; destination = null },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (badge != null) {
                                    Badge(
                                        containerColor = Color(0xFFD64541),
                                        modifier = Modifier.size(10.dp)
                                            .clip(CircleShape),
                                    ) {}
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null)
                        }
                    },
                    label = { Text(Tab.SETTINGS.label) },
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                current is Destination.Detail -> {
                    BackHandler { destination = null }
                    DetailScreen(
                        store = store,
                        card = current.card,
                        onBack = { destination = null },
                        onPlay = { film, start -> playDetail(film, start) },
                        onSearch = { query -> searchFor(query) },
                    )
                }
                tab == Tab.HOME -> HomeScreen(
                    store = store,
                    onOpenFilm = { openFilm(it) },
                    onPlayFilm = { playCard(it) },
                    onSearch = { searchFor(it) },
                )
                tab == Tab.ALL -> key(allQuerySeed) {
                    AllFilmsScreen(
                        store = store,
                        initialQuery = allQuery,
                        onOpenFilm = { openFilm(it) },
                    )
                }
                tab == Tab.DOWNLOADS -> DownloadsScreen(
                    store = store,
                    onPlayDownload = { record: DownloadRecord ->
                        val film = FilmDetail(
                            id = record.filmId,
                            title = record.title,
                            year = record.year,
                            duration_seconds = record.durationSeconds,
                            size_bytes = record.totalBytes,
                            position_seconds = record.positionSeconds,
                            has_cover = true,
                        )
                        destination = Destination.Play(
                            film,
                            record.positionSeconds,
                            store.downloadedFile(record.filmId),
                        )
                    },
                    onOpenFilm = { openFilm(it) },
                )
                tab == Tab.SETTINGS -> SettingsScreen(
                    store = store,
                    onShowUpdate = { showUpdate = true },
                )
            }

            if (showFloating) {
                ContinueFloatingButton(
                    filmTitle = settings.lastFilmTitle,
                    onClick = {
                        playCard(
                            FilmCard(
                                id = settings.lastFilmId,
                                title = settings.lastFilmTitle,
                                position_seconds = settings.lastPositionSeconds,
                                has_cover = true,
                            )
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 18.dp, bottom = 18.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
            }
        }
    }

    if (showUpdate) {
        UpdateDialog(store = store, onDismiss = { showUpdate = false })
    }
}
