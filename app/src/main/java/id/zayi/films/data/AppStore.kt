package id.zayi.films.data

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import java.io.File

/** One place for app state. Screens read it. Actions change it. */
class AppStore(context: Context) {
    val appContext: Context = context.applicationContext
    val secrets = SecretStore(appContext)
    val api = Api(secrets)
    val settingsStore = SettingsStore(appContext)
    val local = LocalStore(appContext)
    val updates = UpdateChecker(appContext)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var loggedIn by mutableStateOf(secrets.isLoggedIn)
        private set
    var home by mutableStateOf<HomeResponse?>(null)
    var homeError by mutableStateOf<String?>(null)
    var homeLoading by mutableStateOf(false)
    var filters by mutableStateOf<FiltersResponse?>(null)
    var updateInfo by mutableStateOf<UpdateInfo?>(null)
    var notice by mutableStateOf<String?>(null)

    init {
        // Cache first: the last home answer shows at once.
        local.cachedHome()?.let { raw ->
            runCatching {
                home = api.json.decodeFromString<HomeResponse>(raw)
            }
        }
        // Same for filters, so the pickers work offline.
        local.cachedFilters()?.let { raw ->
            runCatching {
                filters = api.json.decodeFromString<FiltersResponse>(raw)
            }
        }
    }

    fun deviceName(): String =
        listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { !it.isNullOrBlank() }.joinToString(" ")
            .ifBlank { "Android" }

    suspend fun login(serverUrl: String, username: String, password: String) {
        val clean = cleanServerInput(serverUrl)
        val result = api.login(clean, username.trim(), password, deviceName())
        secrets.serverUrl = clean
        secrets.token = result.token
        secrets.username = result.username.ifBlank { username.trim() }
        loggedIn = true
        refreshHome()
        loadFilters()
    }

    suspend fun loginWithToken(serverUrl: String, token: String) {
        val clean = cleanServerInput(serverUrl)
        secrets.serverUrl = clean
        secrets.token = token.trim()
        try {
            val me = api.me()
            secrets.username = me.username
        } catch (e: Exception) {
            secrets.clearLogin()
            throw e
        }
        loggedIn = true
        refreshHome()
        loadFilters()
    }

    fun signOut() {
        scope.launch { api.logout() }
        secrets.clearLogin()
        local.clearCaches()
        loggedIn = false
        home = null
        homeError = null
        filters = null
    }

    fun onSignedOut() {
        secrets.clearLogin()
        local.clearCaches()
        loggedIn = false
        home = null
        filters = null
        notice = MSG_SIGNED_OUT
    }

    fun refreshHome() {
        if (!loggedIn) return
        scope.launch {
            homeLoading = home == null
            try {
                val fresh = api.home()
                home = fresh
                homeError = null
                local.cacheHome(api.json.encodeToString(fresh))
            } catch (e: ApiException) {
                if (e.signedOut) onSignedOut()
                else if (home == null) homeError = e.message
            } finally {
                homeLoading = false
            }
        }
    }

    private var filtersLoading = false

    /** Cache shows first. The server answer replaces it behind. */
    fun loadFilters() {
        if (!loggedIn || filtersLoading) return
        filtersLoading = true
        scope.launch {
            try {
                val fresh = api.filters()
                filters = fresh
                local.cacheFilters(api.json.encodeToString(fresh))
            } catch (e: ApiException) {
                // Offline keeps the cached pickers. Only a dead
                // sign-in ends the session, like refreshHome.
                if (e.signedOut) onSignedOut()
            } finally {
                filtersLoading = false
            }
        }
    }

    /** Save a place now, sync now, queue when offline. */
    fun saveProgress(filmId: String, title: String, positionSeconds: Long, finished: Boolean) {
        settingsStore.update {
            it.copy(
                lastFilmId = if (finished) "" else filmId,
                lastFilmTitle = if (finished) "" else title,
                lastPositionSeconds = if (finished) 0 else positionSeconds,
            )
        }
        local.updateDownload(filmId) { it.copy(positionSeconds = positionSeconds) }
        // Home is right at once, also offline. The saved copy
        // follows, so a cold start shows the same place.
        home?.let { current ->
            val next = current.withProgress(filmId, positionSeconds, finished)
            home = next
            local.cacheHome(api.json.encodeToString(next))
        }
        val at = System.currentTimeMillis()
        scope.launch {
            try {
                api.progress(filmId, positionSeconds, finished)
                // A queued older place must not land after this
                // newer one and move the film back.
                local.clearQueued(filmId, at)
            } catch (e: ApiException) {
                if (e.signedOut) onSignedOut()
                else {
                    local.queueProgress(
                        QueuedProgress(filmId, positionSeconds, finished, at)
                    )
                    enqueueProgressSync(appContext)
                }
            } catch (e: Exception) {
                local.queueProgress(
                    QueuedProgress(filmId, positionSeconds, finished, at)
                )
                enqueueProgressSync(appContext)
            }
        }
    }

    fun flushProgressQueue() {
        if (local.queuedProgress().isNotEmpty()) enqueueProgressSync(appContext)
    }

    fun startDownload(card: FilmCard) {
        val existing = local.download(card.id)
        if (existing != null && existing.state == "done") return
        val ext = card.container.lowercase()
            .takeIf { it in setOf("mp4", "mkv", "mov") } ?: "mp4"
        val record = (existing ?: DownloadRecord(
            filmId = card.id,
            title = card.title,
            year = card.year,
            durationSeconds = card.duration_seconds,
            totalBytes = card.size_bytes,
            fileName = "${card.id}.$ext",
            addedAt = System.currentTimeMillis(),
        )).copy(
            title = card.title,
            totalBytes = if (card.size_bytes > 0) card.size_bytes else existing?.totalBytes ?: 0,
            state = "waiting",
        )
        local.upsertDownload(record)
        enqueueDownload(appContext, card.id, settingsStore.settings.value.wifiOnlyDownloads)
        notice = if (settingsStore.settings.value.wifiOnlyDownloads) {
            "Download will run on Wi-Fi."
        } else {
            "Download started."
        }
    }

    fun pauseDownload(filmId: String) {
        cancelDownloadWork(appContext, filmId)
        local.updateDownload(filmId) { it.copy(state = "paused") }
    }

    fun resumeDownload(filmId: String) {
        local.updateDownload(filmId) { it.copy(state = "waiting") }
        enqueueDownload(appContext, filmId, settingsStore.settings.value.wifiOnlyDownloads)
    }

    fun deleteDownload(filmId: String) {
        cancelDownloadWork(appContext, filmId)
        local.download(filmId)?.let { record ->
            downloadFile(appContext, record).delete()
            partFile(appContext, record).delete()
        }
        local.removeDownload(filmId)
    }

    fun downloadedFile(filmId: String): File? {
        val record = local.download(filmId) ?: return null
        if (record.state != "done") return null
        val file = downloadFile(appContext, record)
        return if (file.isFile && file.length() > 0) file else null
    }

    fun storageTotalBytes(): Long =
        local.downloads.value.sumOf { maxOf(it.doneBytes, 0) }

    /** Quiet update check when due. Sets the red dot version. */
    fun checkUpdatesQuiet() {
        val settings = settingsStore.settings.value
        if (!updateCheckDue(settings.lastUpdateCheckMs, System.currentTimeMillis())) return
        scope.launch {
            runCatching {
                val info = updates.check(UPDATE_REPO, secrets.serverUrl)
                updateInfo = info
                settingsStore.update {
                    it.copy(
                        updateAvailableVersion = info?.version ?: "",
                        lastUpdateCheckMs = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    companion object {
        const val UPDATE_REPO = "zayi0702/zayi-films"
    }
}
