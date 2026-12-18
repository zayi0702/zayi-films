package id.zayi.films.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

fun filmsDir(context: Context): File =
    File(context.filesDir, "films").apply { mkdirs() }

fun downloadFile(context: Context, record: DownloadRecord): File =
    File(filmsDir(context), record.fileName)

fun partFile(context: Context, record: DownloadRecord): File =
    File(filmsDir(context), record.fileName + ".part")

/**
 * Downloads one film with Range resume. Pause cancels the work
 * and keeps the part file. Resume starts the work again and the
 * part file continues where it stopped.
 */
class DownloadWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val filmId = inputData.getString("film_id") ?: return@withContext Result.failure()
        val local = LocalStore(applicationContext)
        val secrets = SecretStore(applicationContext)
        val api = Api(secrets)
        val record = local.download(filmId) ?: return@withContext Result.failure()
        val part = partFile(applicationContext, record)
        val target = downloadFile(applicationContext, record)
        if (target.isFile && record.totalBytes > 0 && target.length() >= record.totalBytes) {
            local.updateDownload(filmId) {
                it.copy(state = "done", doneBytes = target.length())
            }
            return@withContext Result.success()
        }
        local.updateDownload(filmId) { it.copy(state = "downloading") }
        runCatching { setForeground(foregroundInfo(record.title, record)) }
        var done = if (part.isFile) part.length() else 0L
        var total = record.totalBytes
        try {
            val builder = Request.Builder()
                .url(api.streamUrl(filmId))
                .header("User-Agent", "ZayiFilms")
                .header(api.authHeader().first, api.authHeader().second)
            if (done > 0) builder.header("Range", "bytes=$done-")
            api.streamHttp.newCall(builder.build()).execute().use { resp ->
                if (resp.code == 401) {
                    local.updateDownload(filmId) { it.copy(state = "failed") }
                    return@withContext Result.failure()
                }
                if (!resp.isSuccessful) throw IllegalStateException("download")
                val body = resp.body ?: throw IllegalStateException("download")
                if (done > 0 && resp.code == 200) {
                    // Server ignored the range: start over.
                    done = 0
                    if (part.exists()) part.delete()
                }
                if (resp.code == 206) {
                    resp.header("Content-Range")?.substringAfterLast('/')
                        ?.toLongOrNull()?.let { total = it }
                } else {
                    body.contentLength().takeIf { it > 0 }?.let { total = it }
                }
                var lastReport = 0L
                body.byteStream().use { input ->
                    FileOutputStream(part, done > 0).use { output ->
                        val buffer = ByteArray(256 * 1024)
                        while (true) {
                            if (isStopped) {
                                local.updateDownload(filmId) {
                                    it.copy(state = "paused", doneBytes = done, totalBytes = total)
                                }
                                return@withContext Result.success()
                            }
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            if (done - lastReport > 4 * 1024 * 1024) {
                                lastReport = done
                                local.updateDownload(filmId) {
                                    it.copy(state = "downloading", doneBytes = done, totalBytes = total)
                                }
                                runCatching {
                                    setForeground(foregroundInfo(record.title,
                                        record.copy(doneBytes = done, totalBytes = total)))
                                }
                            }
                        }
                    }
                }
            }
            if (total > 0 && done < total) {
                // Short body: keep the part, retry with Range.
                local.updateDownload(filmId) {
                    it.copy(state = "waiting", doneBytes = done, totalBytes = total)
                }
                return@withContext Result.retry()
            }
            if (target.exists()) target.delete()
            check(part.renameTo(target)) { "rename" }
            local.updateDownload(filmId) {
                it.copy(state = "done", doneBytes = done, totalBytes = total)
            }
            Result.success()
        } catch (e: Exception) {
            if (isStopped) {
                local.updateDownload(filmId) {
                    it.copy(state = "paused", doneBytes = done, totalBytes = total)
                }
                Result.success()
            } else {
                local.updateDownload(filmId) {
                    it.copy(state = "waiting", doneBytes = done, totalBytes = total)
                }
                Result.retry()
            }
        }
    }

    private fun foregroundInfo(title: String, record: DownloadRecord): ForegroundInfo {
        val manager = applicationContext
            .getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    "downloads", "Downloads", NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        val percent = if (record.totalBytes > 0) {
            (100 * record.doneBytes / record.totalBytes).toInt()
        } else 0
        val notification = NotificationCompat.Builder(applicationContext, "downloads")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading $title")
            .setContentText("$percent%")
            .setProgress(100, percent, record.totalBytes <= 0)
            .setOngoing(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                record.filmId.hashCode(), notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(record.filmId.hashCode(), notification)
        }
    }
}

fun enqueueDownload(context: Context, filmId: String, wifiOnly: Boolean) {
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(
            if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        )
        .build()
    val request = OneTimeWorkRequestBuilder<DownloadWorker>()
        .setInputData(workDataOf("film_id" to filmId))
        .setConstraints(constraints)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        .addTag("download-$filmId")
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(
        "download-$filmId", ExistingWorkPolicy.REPLACE, request
    )
}

fun cancelDownloadWork(context: Context, filmId: String) {
    WorkManager.getInstance(context).cancelUniqueWork("download-$filmId")
}

/** Flushes queued offline progress when a connection returns. */
class ProgressSyncWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val local = LocalStore(applicationContext)
        val api = Api(SecretStore(applicationContext))
        var allOk = true
        for (item in local.queuedProgress()) {
            try {
                api.progress(item.filmId, item.positionSeconds, item.finished)
                local.clearQueued(item.filmId, item.at)
            } catch (e: ApiException) {
                // A dead sign-in never heals by retry. Drop it.
                if (e.signedOut) local.clearQueued(item.filmId, item.at)
                else allOk = false
            } catch (e: Exception) {
                allOk = false
            }
        }
        return if (allOk) Result.success() else Result.retry()
    }
}

fun enqueueProgressSync(context: Context) {
    val request = OneTimeWorkRequestBuilder<ProgressSyncWorker>()
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED).build()
        )
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(
        "progress-sync", ExistingWorkPolicy.APPEND_OR_REPLACE, request
    )
}
