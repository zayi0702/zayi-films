package id.zayi.films

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Snackbar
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
import id.zayi.films.data.FilmCard
import id.zayi.films.data.FilmDetail
import id.zayi.films.data.updateBadgeVersion
import androidx.media3.common.util.UnstableApi
import id.zayi.films.player.PlayerScreen
import id.zayi.films.player.PlayerSession
import id.zayi.films.ui.AllFilmsScreen
import id.zayi.films.ui.ContinueFloatingButton
import id.zayi.films.ui.DetailScreen
import id.zayi.films.ui.HomeScreen
import id.zayi.films.ui.LibraryScreen
import id.zayi.films.ui.House
import id.zayi.films.ui.LocalReduceMotion
import id.zayi.films.ui.LoginScreen
import id.zayi.films.ui.SettingsScreen
import id.zayi.films.ui.UpdateDialog
import id.zayi.films.ui.ZayiFilmsTheme
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import kotlinx.coroutines.launch
import java.io.File

class ZayiApp : Application(), ImageLoaderFactory {
    /**
     * Posters: keep them on the phone. The image answer sends
     * no cache time, so cache headers are not obeyed here.
     * Without this, posters load again on every cold start
     * and never show offline. 200 MB holds the full shelf
     * at card size. Sign-out does not clear posters: they
     * carry no viewer facts, only film covers.
     */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this).maxSizePercent(0.25).build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(200L * 1024 * 1024)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
}

private enum class Tab(val label: String) {
    HOME("Home"), ALL("All Films"), LIBRARY("Library"), SETTINGS("Settings")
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
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalReduceMotion provides settings.reduceMotion
                ) {
                    FilmsRoot(store)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // A place queued offline syncs when the viewer returns,
        // not only on a cold start.
        if (::store.isInitialized) store.flushProgressQueue()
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

@UnstableApi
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
        Scaffold(snackbarHost = {
                SnackbarHost(snackbar) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme
                            .surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(House.ButtonRadius),
                    )
                }
            }) { padding ->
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
        snackbarHost = {
                SnackbarHost(snackbar) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme
                            .surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(House.ButtonRadius),
                    )
                }
            },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 8.dp,
                modifier = Modifier.border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                NavigationBarItem(
                    selected = tab == Tab.HOME && current == null,
                    onClick = { tab = Tab.HOME; destination = null },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text(Tab.HOME.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor =
                            MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor =
                            MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
                NavigationBarItem(
                    selected = tab == Tab.ALL && current == null,
                    onClick = { tab = Tab.ALL; destination = null },
                    icon = { Icon(Icons.Filled.Movie, contentDescription = null) },
                    label = { Text(Tab.ALL.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor =
                            MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor =
                            MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
                NavigationBarItem(
                    selected = tab == Tab.LIBRARY && current == null,
                    onClick = { tab = Tab.LIBRARY; destination = null },
                    icon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null) },
                    label = { Text(Tab.LIBRARY.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor =
                            MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor =
                            MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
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
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor =
                            MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor =
                            MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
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
                tab == Tab.LIBRARY -> LibraryScreen(
                    store = store,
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
                        .padding(end = 16.dp, bottom = 16.dp),
                )
            }
        }
    }

    if (showUpdate) {
        UpdateDialog(store = store, onDismiss = { showUpdate = false })
    }
}
