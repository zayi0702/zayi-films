package id.zayi.films.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.util.Rational
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.Tracks
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import id.zayi.films.data.AppStore
import id.zayi.films.data.FilmDetail
import id.zayi.films.ui.ActionChip
import id.zayi.films.ui.BorderedButton
import id.zayi.films.ui.DangerButton
import id.zayi.films.ui.House
import id.zayi.films.ui.IconDiscButton
import id.zayi.films.ui.LocalReduceMotion
import id.zayi.films.ui.PrimaryButton
import id.zayi.films.ui.formatClock
import kotlinx.coroutines.delay
import java.io.File

/** MainActivity calls this when the viewer leaves the app. */
object PlayerSession {
    var onUserLeave: (() -> Unit)? = null
    val inPictureInPicture =
        androidx.compose.runtime.mutableStateOf(false)
}

private data class TrackChoice(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val selected: Boolean,
)

@UnstableApi
@Composable
fun PlayerScreen(
    store: AppStore,
    film: FilmDetail,
    startSeconds: Long,
    localFile: File?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val settings by store.settingsStore.settings.collectAsState()
    var smallerCopy by remember { mutableStateOf(settings.smallerCopy && localFile == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var controls by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(true) }
    var buffering by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(startSeconds * 1000) }
    var durationMs by remember { mutableLongStateOf(film.duration_seconds * 1000) }
    var speed by remember { mutableStateOf(1f) }
    var showMenu by remember { mutableStateOf(false) }
    var audioChoices by remember { mutableStateOf<List<TrackChoice>>(emptyList()) }
    var textChoices by remember { mutableStateOf<List<TrackChoice>>(emptyList()) }
    var landscape by remember { mutableStateOf(true) }

    val trackSelector = remember { DefaultTrackSelector(context) }
    val player = remember {
        val dataSource = OkHttpDataSource.Factory(store.api.streamHttp)
            .setDefaultRequestProperties(
                mapOf(
                    store.api.authHeader().first to store.api.authHeader().second,
                    "User-Agent" to "ZayiFilms",
                )
            )
        ExoPlayer.Builder(context)
            .setRenderersFactory(
                DefaultRenderersFactory(context)
                    .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            )
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            .build()
    }

    fun savePlace(finished: Boolean = false) {
        val pos = (player.currentPosition / 1000).coerceAtLeast(0)
        val dur = if (player.duration > 0) player.duration / 1000 else film.duration_seconds
        val done = finished || (dur > 0 && pos >= dur - 30 && pos > 60)
        store.saveProgress(film.id, film.title, if (done) 0 else pos, done)
    }

    fun loadSource() {
        error = null
        buffering = true
        val item = when {
            localFile != null -> MediaItem.Builder()
                .setUri(android.net.Uri.fromFile(localFile))
                .setMimeType(
                    when (localFile.extension.lowercase()) {
                        "mkv" -> "video/x-matroska"
                        "mov" -> "video/quicktime"
                        else -> MimeTypes.VIDEO_MP4
                    }
                )
                .build()
            smallerCopy -> MediaItem.Builder()
                .setUri(store.api.hlsUrl(film.id))
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .build()
            else -> {
                val builder = MediaItem.Builder().setUri(store.api.streamUrl(film.id))
                if (film.subtitle_tracks.isNotEmpty()) {
                    builder.setSubtitleConfigurations(
                        film.subtitle_tracks.mapNotNull { track ->
                            val index = track.index ?: return@mapNotNull null
                            MediaItem.SubtitleConfiguration.Builder(
                                android.net.Uri.parse(store.api.subtitleUrl(film.id, index))
                            )
                                .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                                .setLanguage(track.language.ifBlank { "und" })
                                .setLabel(track.title.ifBlank { "Subtitles" })
                                .apply {
                                    if (track.default) {
                                        setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                                    }
                                }
                                .build()
                        }
                    )
                }
                builder.build()
            }
        }
        val resumeMs = maxOf(player.currentPosition, startSeconds * 1000)
        player.setMediaItem(item)
        player.prepare()
        if (resumeMs > 5000) player.seekTo(resumeMs)
        player.playWhenReady = true
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) {
                    savePlace(finished = true)
                    playing = false
                    controls = true
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                if (!isPlaying) savePlace()
            }

            override fun onPlayerError(e: PlaybackException) {
                buffering = false
                controls = true
                error = "This film did not play. " +
                    if (localFile != null) {
                        "The download may be damaged. Delete it and download again."
                    } else if (!smallerCopy) {
                        "Try the smaller copy, or check your connection."
                    } else {
                        "Check your connection and try again."
                    }
            }

            override fun onTracksChanged(tracks: Tracks) {
                fun choices(type: Int): List<TrackChoice> {
                    val out = mutableListOf<TrackChoice>()
                    tracks.groups.forEachIndexed { groupIndex, group ->
                        if (group.type != type) return@forEachIndexed
                        for (i in 0 until group.length) {
                            if (!group.isTrackSupported(i)) continue
                            val format = group.getTrackFormat(i)
                            val label = listOfNotNull(
                                format.label,
                                format.language?.uppercase(),
                                format.codecs,
                            ).filter { it.isNotBlank() }.joinToString(" · ")
                                .ifBlank { "Track ${out.size + 1}" }
                            out += TrackChoice(
                                groupIndex, i, label, group.isTrackSelected(i)
                            )
                        }
                    }
                    return out
                }
                audioChoices = choices(C.TRACK_TYPE_AUDIO)
                textChoices = choices(C.TRACK_TYPE_TEXT)
            }
        }
        player.addListener(listener)
        loadSource()
        onDispose {
            savePlace()
            player.removeListener(listener)
            player.release()
        }
    }

    // Subtitles on or off, from the setting.
    LaunchedEffect(settings.subtitlesOn) {
        trackSelector.parameters = trackSelector.parameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !settings.subtitlesOn)
            .build()
    }

    // Position ticker and a place save every 10 seconds.
    LaunchedEffect(player) {
        var tick = 0
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0)
            if (player.duration > 0) durationMs = player.duration
            tick++
            if (tick % 20 == 0 && player.isPlaying) savePlace()
            delay(500)
        }
    }

    // Controls hide after a few seconds of play.
    LaunchedEffect(controls, playing, showMenu) {
        if (controls && playing && !showMenu) {
            delay(4000)
            controls = false
        }
    }

    // Full screen, landscape first, screen stays on when set.
    DisposableEffect(landscape, settings.keepScreenOn) {
        val window = activity?.window
        activity?.requestedOrientation = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (settings.keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            if (window != null) {
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Picture in picture when the viewer leaves the app.
    DisposableEffect(settings.pictureInPicture) {
        PlayerSession.onUserLeave = {
            if (settings.pictureInPicture && player.isPlaying) {
                runCatching {
                    activity?.enterPictureInPictureMode(
                        PictureInPictureParams.Builder()
                            .setAspectRatio(Rational(16, 9))
                            .build()
                    )
                }
            }
        }
        onDispose { PlayerSession.onUserLeave = null }
    }

    BackHandler {
        savePlace()
        onBack()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    subtitleView?.setStyle(
                        CaptionStyleCompat(
                            Color.White.hashCode(),
                            Color(0xB3000000).hashCode(),
                            Color.Transparent.hashCode(),
                            CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                            Color.Black.hashCode(),
                            null,
                        )
                    )
                }
            },
            update = { view ->
                view.subtitleView?.setFractionalTextSize(
                    0.0533f * settings.subtitleSize.scale
                )
            },
            modifier = Modifier.fillMaxSize()
                .clickable { controls = !controls },
        )

        if (buffering && error == null) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(76.dp)
                        .shadow(10.dp, CircleShape, clip = false)
                        .clip(CircleShape)
                        .background(Color(0xCC1C1F25))
                        .border(1.dp, House.Copper, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = House.Copper,
                        modifier = Modifier.size(40.dp),
                        strokeWidth = 3.5.dp,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("Loading film", color = Color.White,
                    style = MaterialTheme.typography.labelLarge)
            }
        }

        val reduceMotion = LocalReduceMotion.current
        AnimatedVisibility(
            visible = controls && !PlayerSession.inPictureInPicture.value,
            enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(200)),
            exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(160)),
        ) {
            Box(Modifier.fillMaxSize()) {
                // Scrims purpose: controls stay readable over bright scenes.
                Box(
                    Modifier.fillMaxWidth().height(120.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xCC000000), Color.Transparent)
                            )
                        )
                )
                Box(
                    Modifier.fillMaxWidth().height(190.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xD9000000))
                            )
                        )
                )
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconDiscButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        description = "Back",
                        onClick = { savePlace(); onBack() },
                        container = Color(0xCC1C1F25),
                        content = Color.White,
                        borderColor = House.Copper,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        film.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconDiscButton(
                        icon = Icons.Filled.ScreenRotation,
                        description = "Turn screen",
                        onClick = { landscape = !landscape },
                        container = Color(0xCC1C1F25),
                        content = Color.White,
                        borderColor = House.Copper,
                    )
                    Spacer(Modifier.width(10.dp))
                    BorderedButton(
                        "Tracks",
                        icon = Icons.Filled.Tune,
                        onClick = { showMenu = true },
                    )
                }

                Spacer(Modifier.weight(1f))

                if (error != null) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                            .shadow(8.dp, RoundedCornerShape(16.dp), clip = false)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xE61C1F25))
                            .border(1.dp, House.Copper, RoundedCornerShape(16.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("This film did not play",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(error.orEmpty(), color = Color(0xFFD9D4CB))
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (localFile == null && !smallerCopy) {
                                PrimaryButton("Play smaller copy", onClick = {
                                    smallerCopy = true
                                    loadSource()
                                })
                            }
                            BorderedButton("Try again", onClick = { loadSource() })
                            BorderedButton("Back", onClick = { savePlace(); onBack() })
                        }
                    }
                    Spacer(Modifier.weight(1f))
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconDiscButton(
                        icon = Icons.Filled.Replay10,
                        description = "Back 10 seconds",
                        onClick = {
                            player.seekTo(
                                (player.currentPosition - 10_000).coerceAtLeast(0)
                            )
                        },
                        size = 64.dp,
                        container = Color(0xCC1C1F25),
                        content = Color.White,
                        borderColor = House.Copper,
                    )
                    Spacer(Modifier.width(24.dp))
                    IconDiscButton(
                        icon = if (playing) Icons.Filled.Pause
                        else Icons.Filled.PlayArrow,
                        description = if (playing) "Pause" else "Play",
                        onClick = {
                            if (player.isPlaying) player.pause() else player.play()
                        },
                        size = 80.dp,
                        container = House.Copper,
                        content = House.OnCopper,
                        borderColor = House.CopperBright,
                    )
                    Spacer(Modifier.width(24.dp))
                    IconDiscButton(
                        icon = Icons.Filled.Forward10,
                        description = "Forward 10 seconds",
                        onClick = { player.seekTo(player.currentPosition + 10_000) },
                        size = 64.dp,
                        container = Color(0xCC1C1F25),
                        content = Color.White,
                        borderColor = House.Copper,
                    )
                }

                Spacer(Modifier.height(10.dp))
                var scrubbing by remember { mutableStateOf<Float?>(null) }
                Slider(
                    value = scrubbing ?: positionMs.toFloat(),
                    onValueChange = { scrubbing = it },
                    onValueChangeFinished = {
                        scrubbing?.let { player.seekTo(it.toLong()) }
                        scrubbing = null
                        savePlace()
                    },
                    valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = House.Copper,
                        activeTrackColor = House.Copper,
                        inactiveTrackColor = Color(0x66FFFFFF),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatClock((scrubbing?.toLong() ?: positionMs) / 1000),
                        color = House.CopperBright,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "of ${formatClock(durationMs / 1000)}",
                        color = Color(0xFFD9D4CB),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "-${formatClock((durationMs - positionMs).coerceAtLeast(0) / 1000)} left",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            }
        }
    }

    if (showMenu) {
        AlertDialog(
            shape = RoundedCornerShape(House.DialogRadius),
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = { showMenu = false },
            title = { Text("Tracks and speed") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Speed", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                            ActionChip(
                                if (value == 1f) "1x" else "${value}x",
                                onClick = {
                                    speed = value
                                    player.setPlaybackSpeed(value)
                                },
                                selected = speed == value,
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Audio", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    if (audioChoices.isEmpty()) {
                        Text(
                            "One audio track.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        audioChoices.forEach { choice ->
                            ActionChip(
                                choice.label,
                                onClick = {
                                    val group = player.currentTracks.groups[choice.groupIndex]
                                    trackSelector.parameters =
                                        trackSelector.parameters.buildUpon()
                                            .setOverrideForType(
                                                TrackSelectionOverride(
                                                    group.mediaTrackGroup, choice.trackIndex
                                                )
                                            )
                                            .build()
                                },
                                selected = choice.selected,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Subtitles", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionChip(
                            "Off",
                            onClick = {
                                store.settingsStore.update { it.copy(subtitlesOn = false) }
                            },
                            selected = !settings.subtitlesOn,
                        )
                        ActionChip(
                            "On",
                            onClick = {
                                store.settingsStore.update { it.copy(subtitlesOn = true) }
                            },
                            selected = settings.subtitlesOn,
                        )
                    }
                    if (textChoices.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "This film has no subtitle tracks.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        textChoices.forEach { choice ->
                            ActionChip(
                                choice.label,
                                onClick = {
                                    store.settingsStore.update { it.copy(subtitlesOn = true) }
                                    val group = player.currentTracks.groups[choice.groupIndex]
                                    trackSelector.parameters =
                                        trackSelector.parameters.buildUpon()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                            .setOverrideForType(
                                                TrackSelectionOverride(
                                                    group.mediaTrackGroup, choice.trackIndex
                                                )
                                            )
                                            .build()
                                },
                                selected = choice.selected && settings.subtitlesOn,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                    if (localFile == null) {
                        Spacer(Modifier.height(18.dp))
                        Text("Copy", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActionChip(
                                "Original",
                                onClick = {
                                    if (smallerCopy) {
                                        smallerCopy = false
                                        loadSource()
                                    }
                                },
                                selected = !smallerCopy,
                            )
                            ActionChip(
                                "Smaller copy",
                                onClick = {
                                    if (!smallerCopy) {
                                        smallerCopy = true
                                        loadSource()
                                    }
                                },
                                selected = smallerCopy,
                            )
                        }
                        Text(
                            "The smaller copy is made by the server. " +
                                "Use it on a slow connection, or when the original does not play.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                PrimaryButton("Done", onClick = { showMenu = false })
            },
        )
    }
}
