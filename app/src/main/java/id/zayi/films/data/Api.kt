package id.zayi.films.data

import id.zayi.films.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Plain words for every failure. No codes, no host names. */
class ApiException(message: String, val signedOut: Boolean = false) : Exception(message)

const val MSG_NO_CONNECTION = "No connection. Check your connection and try again."
const val MSG_TIMEOUT = "The answer took too long. Try again in a moment."
const val MSG_SERVER = "The films server did not answer well. Try again later."
const val MSG_SIGNED_OUT = "Your sign-in has ended. Sign in again."
const val MSG_BAD_LOGIN = "That ID or password is not right. Try again."
const val MSG_TOO_MANY = "Too many tries. Wait a while, then try again."

fun plainNetworkError(e: Throwable): String = when (e) {
    is UnknownHostException -> MSG_NO_CONNECTION
    is SocketTimeoutException -> MSG_TIMEOUT
    else -> MSG_NO_CONNECTION
}

/**
 * Talks to the films server app API. The server holds the
 * Jellyfin key. This app holds only its device token.
 */
class Api(private val secrets: SecretStore) {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /** Long reads for film streams and downloads. */
    val streamHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    val json = Json { ignoreUnknownKeys = true; isLenient = true }

    val base: String get() = secrets.serverUrl.trimEnd('/')

    // Cards are 96-148dp wide. 360px covers them on dense
    // screens and is near half the bytes of 480px. The detail
    // page asks for 480 by name.
    fun coverUrl(filmId: String, width: Int = 360): String =
        "$base/api/app/img/$filmId?w=$width"

    fun streamUrl(filmId: String): String = "$base/api/app/stream/$filmId"

    fun hlsUrl(filmId: String): String = "$base/api/app/hls/$filmId/master.m3u8"

    fun subtitleUrl(filmId: String, index: Int): String =
        "$base/api/app/subtitle/$filmId/$index"

    /** Header for image, stream, and download requests. */
    fun authHeader(): Pair<String, String> = "Authorization" to "Bearer ${secrets.token}"

    private fun request(path: String): Request.Builder =
        Request.Builder()
            .url(base + path)
            .header("User-Agent", "ZayiFilms/${BuildConfig.VERSION_NAME}")
            .header("Accept", "application/json")
            .apply {
                if (secrets.token.isNotBlank()) {
                    header("Authorization", "Bearer ${secrets.token}")
                }
            }

    private suspend inline fun <reified T> get(path: String): T =
        withContext(Dispatchers.IO) {
            try {
                http.newCall(request(path).build()).execute().use { resp ->
                    when {
                        resp.code == 401 -> throw ApiException(MSG_SIGNED_OUT, signedOut = true)
                        !resp.isSuccessful -> throw ApiException(MSG_SERVER)
                        else -> json.decodeFromString<T>(resp.body?.string().orEmpty())
                    }
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: IOException) {
                throw ApiException(plainNetworkError(e))
            } catch (e: Exception) {
                throw ApiException(MSG_SERVER)
            }
        }

    private suspend fun post(path: String, bodyJson: String): String =
        withContext(Dispatchers.IO) {
            try {
                val body = bodyJson.toRequestBody("application/json".toMediaType())
                http.newCall(request(path).post(body).build()).execute().use { resp ->
                    when {
                        resp.code == 401 -> throw ApiException(MSG_SIGNED_OUT, signedOut = true)
                        !resp.isSuccessful -> throw ApiException(MSG_SERVER)
                        else -> resp.body?.string().orEmpty()
                    }
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: IOException) {
                throw ApiException(plainNetworkError(e))
            }
        }

    suspend fun login(serverUrl: String, username: String, password: String, deviceName: String): LoginResponse =
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                put("username", username)
                put("password", password)
                put("device_name", deviceName)
            }.toString()
            val req = Request.Builder()
                .url(serverUrl.trimEnd('/') + "/api/app/login")
                .header("User-Agent", "ZayiFilms/${BuildConfig.VERSION_NAME}")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            try {
                http.newCall(req).execute().use { resp ->
                    when (resp.code) {
                        in 200..299 -> json.decodeFromString<LoginResponse>(
                            resp.body?.string().orEmpty()
                        )
                        401 -> throw ApiException(MSG_BAD_LOGIN)
                        429 -> throw ApiException(MSG_TOO_MANY)
                        else -> throw ApiException(MSG_SERVER)
                    }
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: IOException) {
                throw ApiException(plainNetworkError(e))
            }
        }

    suspend fun me(): MeResponse = get("/api/app/me")

    suspend fun logout() {
        runCatching { post("/api/app/logout", "{}") }
    }

    suspend fun home(): HomeResponse = get("/api/app/home")

    suspend fun filters(): FiltersResponse = get("/api/app/filters")

    suspend fun films(
        query: String = "",
        letter: String = "",
        sort: String = "az",
        year: String = "",
        actor: String = "",
        genre: String = "",
        country: String = "",
        studio: String = "",
        page: Int = 1,
        perPage: Int = 60,
    ): FilmsPage {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        val params = mutableListOf("page=$page", "per_page=$perPage", "sort=${enc(sort)}")
        if (query.isNotBlank()) params += "q=${enc(query)}"
        if (letter.isNotBlank()) params += "letter=${enc(letter)}"
        if (year.isNotBlank()) params += "year=${enc(year)}"
        if (actor.isNotBlank()) params += "actor=${enc(actor)}"
        if (genre.isNotBlank()) params += "genre=${enc(genre)}"
        if (country.isNotBlank()) params += "country=${enc(country)}"
        if (studio.isNotBlank()) params += "studio=${enc(studio)}"
        return get("/api/app/films?" + params.joinToString("&"))
    }

    suspend fun detail(filmId: String): FilmDetail = get("/api/app/films/$filmId")

    suspend fun progress(filmId: String, positionSeconds: Long, finished: Boolean) {
        val payload = buildJsonObject {
            put("position_seconds", positionSeconds)
            put("finished", finished)
        }.toString()
        post("/api/app/progress/$filmId", payload)
    }

    suspend fun watched(filmId: String, watched: Boolean) {
        val payload = buildJsonObject { put("watched", watched) }.toString()
        post("/api/app/watched/$filmId", payload)
    }
}
