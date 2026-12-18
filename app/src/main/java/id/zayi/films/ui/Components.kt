package id.zayi.films.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.zIndex
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import id.zayi.films.data.FilmCard
import id.zayi.films.data.Settings

/** "1h 23m", "45m", or empty when unknown. */
fun formatDuration(seconds: Long): String {
    if (seconds <= 0) return ""
    val mins = (seconds / 60).toInt()
    return if (mins >= 60) "${mins / 60}h ${"%02d".format(mins % 60)}m" else "${mins}m"
}

/** "12:34" or "1:02:34" for the player. */
fun formatClock(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec)
    else "%d:%02d".format(m, sec)
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) "%.1f GB".format(mb / 1024) else "%.0f MB".format(mb)
}

// ------------------------------------------------------------- buttons

/**
 * One button engine for the whole app. Every button gets the same
 * pressed, hover, focus, disabled, and loading states, a shadow,
 * and a 48dp-plus target. No screen rolls its own button.
 */
@Composable
private fun PremiumButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    icon: ImageVector?,
    enabled: Boolean,
    loading: Boolean,
    container: Color,
    content: Color,
    borderColor: Color,
    borderWidth: Dp,
    minHeight: Dp,
    elevation: Dp,
) {
    val reduceMotion = LocalReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableIntStateOf(0) }
    val active = enabled && !loading
    val scale by animateFloatAsState(
        targetValue = if (pressed && active && !reduceMotion) 0.98f else 1f,
        animationSpec = tween(120),
        label = "buttonScale",
    )
    val scheme = MaterialTheme.colorScheme
    val fill = when {
        !enabled -> scheme.surfaceVariant.copy(alpha = 0.55f)
        pressed -> lerp(container, Color.Black, 0.14f)
        hovered -> lerp(container, scheme.primary, 0.10f)
        else -> container
    }
    val ink = if (enabled) content else scheme.onSurfaceVariant
    val shape = RoundedCornerShape(House.ButtonRadius)
    Box(
        modifier
            .heightIn(min = minHeight)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (enabled) elevation else 0.dp, shape, clip = false)
            .clip(shape)
            .background(fill)
            .border(
                if (focused == 1 && active) 2.dp else borderWidth,
                if (focused == 1 && active) scheme.primary else borderColor,
                shape,
            )
            .hoverable(interaction, enabled = active)
            .onFocusChanged { focused = if (it.isFocused) 1 else 0 }
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = ink),
                enabled = active,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                role = Role.Button
                contentDescription = if (loading) "$text, loading" else text
            }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            when {
                loading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = ink,
                        strokeWidth = 2.5.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                icon != null -> {
                    Icon(icon, contentDescription = null, tint = ink,
                        modifier = Modifier.size(21.dp))
                    Spacer(Modifier.width(9.dp))
                }
            }
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Primary action: copper fill, dark words, raised shadow. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    PremiumButton(
        text, onClick, modifier, icon, enabled, loading,
        container = scheme.primary,
        content = scheme.onPrimary,
        borderColor = lerp(scheme.primary, Color.Black, 0.22f),
        borderWidth = 1.dp,
        minHeight = 54.dp,
        elevation = 6.dp,
    )
}

/** Second action: raised panel, clear border, soft shadow. */
@Composable
fun BorderedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    loading: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    PremiumButton(
        text, onClick, modifier, icon, enabled, loading,
        container = if (selected) scheme.primaryContainer
        else scheme.surfaceContainerHigh,
        content = if (selected) scheme.primary else scheme.onSurface,
        borderColor = if (selected) scheme.primary else scheme.outline,
        borderWidth = if (selected) 2.dp else 1.dp,
        minHeight = 52.dp,
        elevation = 3.dp,
    )
}

/** Destructive action: danger words on panel, danger border. */
@Composable
fun DangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    PremiumButton(
        text, onClick, modifier, icon, enabled, loading,
        container = scheme.surfaceContainerHigh,
        content = scheme.error,
        borderColor = scheme.error,
        borderWidth = 1.dp,
        minHeight = 52.dp,
        elevation = 3.dp,
    )
}

/** Round disc control: row arrows, player chrome, back buttons. */
@Composable
fun IconDiscButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    enabled: Boolean = true,
) {
    val reduceMotion = LocalReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableIntStateOf(0) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.94f else 1f,
        animationSpec = tween(120),
        label = "discScale",
    )
    val fill = when {
        !enabled -> container.copy(alpha = 0.4f)
        pressed -> lerp(container, Color.Black, 0.16f)
        hovered -> lerp(container, MaterialTheme.colorScheme.primary, 0.14f)
        else -> container
    }
    Box(
        modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (enabled) 6.dp else 0.dp, CircleShape, clip = false)
            .clip(CircleShape)
            .background(fill)
            .border(
                if (focused == 1) 2.dp else 1.dp,
                if (focused == 1) MaterialTheme.colorScheme.primary else borderColor,
                CircleShape,
            )
            .hoverable(interaction, enabled = enabled)
            .onFocusChanged { focused = if (it.isFocused) 1 else 0 }
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = content),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { role = Role.Button; contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) content
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(size * 0.46f),
        )
    }
}

/** Filter and choice chip. Full 48dp target, icon plus words. */
@Composable
fun ActionChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val reduceMotion = LocalReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableIntStateOf(0) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.97f else 1f,
        animationSpec = tween(120),
        label = "chipScale",
    )
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(999.dp)
    val container = when {
        !enabled -> scheme.surfaceVariant.copy(alpha = 0.5f)
        selected && pressed -> lerp(scheme.primary, Color.Black, 0.14f)
        selected -> scheme.primary
        pressed -> lerp(scheme.surfaceContainerHigh, Color.Black, 0.12f)
        hovered -> lerp(scheme.surfaceContainerHigh, scheme.primary, 0.10f)
        else -> scheme.surfaceContainerHigh
    }
    val ink = when {
        !enabled -> scheme.onSurfaceVariant
        selected -> scheme.onPrimary
        else -> scheme.onSurface
    }
    Box(
        modifier
            .heightIn(min = House.MinTarget)
            .widthIn(min = House.MinTarget)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (selected && enabled) 4.dp else 1.dp, shape, clip = false)
            .clip(shape)
            .background(container)
            .border(
                if (focused == 1 || selected) 2.dp else 1.dp,
                when {
                    focused == 1 -> scheme.primary
                    selected -> lerp(scheme.primary, Color.Black, 0.22f)
                    else -> scheme.outline
                },
                shape,
            )
            .hoverable(interaction, enabled = enabled)
            .onFocusChanged { focused = if (it.isFocused) 1 else 0 }
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = ink),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                role = Role.Button
                contentDescription = if (selected) "$text, selected" else text
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = ink,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Small fact pill: year, length, size, state. Never tappable. */
@Composable
fun FactPill(text: String, icon: ImageVector? = null, strong: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (strong) scheme.primary else scheme.surfaceContainerHigh
            )
            .border(
                1.dp,
                if (strong) lerp(scheme.primary, Color.Black, 0.22f)
                else scheme.outlineVariant,
                RoundedCornerShape(999.dp),
            )
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon, contentDescription = null,
                tint = if (strong) scheme.onPrimary else scheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (strong) scheme.onPrimary else scheme.onSurface,
            maxLines = 1,
        )
    }
}

/** Copper play disc. The Films mark, used on login and home. */
@Composable
fun BrandMark(size: Dp = 52.dp) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(size)
            .shadow(8.dp, CircleShape, clip = false)
            .clip(CircleShape)
            .background(scheme.primary)
            .border(2.dp, lerp(scheme.primary, Color.Black, 0.25f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = scheme.onPrimary,
            modifier = Modifier.size(size * 0.54f),
        )
    }
}

// ------------------------------------------------------------- headings

@Composable
fun SectionTitle(title: String, note: String = "", action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (note.isNotBlank()) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        action?.invoke()
    }
}

// ------------------------------------------------------------- states

@Composable
fun LoadingState(text: String = "Loading") {
    val reduceMotion = LocalReduceMotion.current
    val scheme = MaterialTheme.colorScheme
    val alpha = if (reduceMotion) {
        0.65f
    } else {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val value by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
            label = "skeletonAlpha",
        )
        value
    }
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) {
                Box(
                    Modifier
                        .width(96.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(House.Radius))
                        .background(scheme.surfaceContainerHigh.copy(alpha = alpha))
                        .border(1.dp, scheme.outlineVariant,
                            RoundedCornerShape(House.Radius))
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        CircularProgressIndicator(
            color = scheme.primary,
            modifier = Modifier.size(34.dp),
            strokeWidth = 3.dp,
        )
        Spacer(Modifier.height(12.dp))
        Text(text, color = scheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(16.dp), clip = false)
                .clip(RoundedCornerShape(16.dp))
                .background(scheme.surface)
                .border(1.dp, scheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(56.dp).clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
                    .border(1.dp, scheme.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.CloudOff, contentDescription = null,
                    tint = scheme.error, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("That did not load", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(message, textAlign = TextAlign.Center,
                color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(18.dp))
            PrimaryButton("Try again", onRetry)
        }
    }
}

@Composable
fun EmptyState(
    message: String,
    title: String = "Nothing here yet",
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(scheme.surface)
                .border(1.dp, scheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(56.dp).clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
                    .border(1.dp, scheme.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.VideoLibrary, contentDescription = null,
                    tint = scheme.primary, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                message,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(18.dp))
                BorderedButton(actionLabel, onAction)
            }
        }
    }
}

// ------------------------------------------------------------- posters

/**
 * Poster with its title placeholder BELOW the image, by z-index.
 * A failed load retries once with a fresh cache key, then the
 * placeholder stays. The placeholder never paints over a poster.
 */
@Composable
fun PosterImage(
    coverUrl: String,
    authHeader: Pair<String, String>,
    title: String,
    hasCover: Boolean,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    var attempt by remember(coverUrl) { mutableIntStateOf(0) }
    val request = remember(coverUrl, authHeader.second, attempt, reduceMotion) {
        ImageRequest.Builder(context)
            .data(coverUrl)
            .addHeader(authHeader.first, authHeader.second)
            .memoryCacheKey("$coverUrl#$attempt")
            .diskCacheKey("$coverUrl#$attempt")
            .crossfade(if (reduceMotion) 0 else 180)
            .build()
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Box(
            Modifier.fillMaxSize().zIndex(0f).padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (hasCover) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = contentScale,
                onError = { if (attempt == 0) attempt = 1 },
                modifier = Modifier.fillMaxSize().zIndex(1f),
            )
        }
    }
}

/**
 * One film card. Cover first, title under it, facts under that.
 * Pressed state shrinks the card a touch. Badges sit above all.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilmCardView(
    film: FilmCard,
    coverUrl: String,
    authHeader: Pair<String, String>,
    settings: Settings,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit = onClick,
    downloaded: Boolean = false,
) {
    val reduceMotion = LocalReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableIntStateOf(0) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.97f else 1f,
        animationSpec = tween(140),
        label = "cardScale",
    )
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(House.Radius)
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .hoverable(interaction)
            .onFocusChanged { focused = if (it.isFocused) 1 else 0 }
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(color = scheme.primary),
                role = Role.Button, onClick = onClick, onLongClick = onLongClick,
            )
            .semantics {
                role = Role.Button
                contentDescription = film.title
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .shadow(if (hovered || focused == 1) 10.dp else 5.dp, shape,
                    clip = false)
                .clip(shape)
                .border(
                    if (focused == 1) 2.dp else 1.dp,
                    if (focused == 1) scheme.primary else scheme.outlineVariant,
                    shape,
                ),
        ) {
            PosterImage(
                coverUrl = coverUrl,
                authHeader = authHeader,
                title = film.title,
                hasCover = film.has_cover,
                modifier = Modifier.fillMaxSize(),
            )
            if (downloaded) {
                BadgeDisc(
                    Icons.Filled.Download, "Downloaded",
                    Modifier.align(Alignment.TopStart).zIndex(2f),
                )
            }
            if (settings.showWatchedMark && film.watched) {
                BadgeDisc(
                    Icons.Filled.Check, "Watched",
                    Modifier.align(Alignment.TopEnd).zIndex(2f),
                )
            }
            if (settings.showProgressBar && film.progress_percent > 0 && !film.watched) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .zIndex(2f)
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(Color(0x99000000))
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(
                                (film.progress_percent / 100.0).toFloat()
                                    .coerceIn(0f, 1f)
                            )
                            .height(5.dp)
                            .background(House.Copper)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            film.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(40.dp),
        )
        val facts = listOfNotNull(
            film.year?.toString(),
            if (settings.showDuration) formatDuration(film.duration_seconds)
                .takeIf { it.isNotBlank() } else null,
            if (film.position_seconds > 0 && !film.watched) {
                "${formatDuration(film.remainingSeconds)} left"
            } else null,
        ).joinToString(" · ")
        if (facts.isNotBlank()) {
            Text(
                facts,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (film.tagLine.isNotBlank()) {
            Text(
                film.tagLine,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BadgeDisc(icon: ImageVector, description: String, modifier: Modifier) {
    Box(
        modifier
            .padding(6.dp)
            .size(28.dp)
            .shadow(4.dp, CircleShape, clip = false)
            .clip(CircleShape)
            .background(Color(0xE614161A))
            .border(1.dp, House.Copper, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = House.CopperBright,
            modifier = Modifier.size(16.dp),
        )
    }
}

/**
 * Floating continue pill: play disc, words, film title.
 * One tap resumes. It names what it will play.
 */
@Composable
fun ContinueFloatingButton(
    filmTitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableIntStateOf(0) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.97f else 1f,
        animationSpec = tween(120),
        label = "continueScale",
    )
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier
            .heightIn(min = 60.dp)
            .widthIn(max = 280.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(10.dp, shape, clip = false)
            .clip(shape)
            .background(
                if (hovered) lerp(scheme.surfaceContainerHigh, scheme.primary, 0.12f)
                else scheme.surfaceContainerHigh
            )
            .border(
                if (focused == 1) 2.dp else 1.dp,
                if (focused == 1) scheme.primary else scheme.outline,
                shape,
            )
            .hoverable(interaction)
            .onFocusChanged { focused = if (it.isFocused) 1 else 0 }
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = scheme.primary),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                role = Role.Button
                contentDescription = "Continue watching $filmTitle"
            }
            .padding(start = 8.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(scheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                "Continue",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.primary,
            )
            Text(
                filmTitle,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ------------------------------------------------------------- settings rows

@Composable
fun ToggleRow(
    title: String,
    note: String = "",
    checked: Boolean,
    icon: ImageVector? = null,
    onChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .shadow(2.dp, RoundedCornerShape(House.Radius), clip = false)
            .clip(RoundedCornerShape(House.Radius))
            .background(
                when {
                    pressed -> lerp(scheme.surface, Color.Black, 0.10f)
                    hovered -> lerp(scheme.surface, scheme.primary, 0.06f)
                    else -> scheme.surface
                }
            )
            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(House.Radius))
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = scheme.primary),
                role = Role.Switch,
            ) { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
                    .border(1.dp, scheme.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = scheme.primary,
                    modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (note.isNotBlank()) {
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = scheme.onPrimary,
                checkedTrackColor = scheme.primary,
                checkedBorderColor = lerp(scheme.primary, Color.Black, 0.25f),
                uncheckedThumbColor = scheme.onSurfaceVariant,
                uncheckedTrackColor = scheme.surfaceContainerHigh,
                uncheckedBorderColor = scheme.outline,
            ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceRow(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    icon: ImageVector? = null,
    onSelect: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(House.Radius), clip = false)
            .clip(RoundedCornerShape(House.Radius))
            .background(scheme.surface)
            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(House.Radius))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = scheme.primary,
                    modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(9.dp))
            }
            Text(title, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEachIndexed { index, label ->
                ActionChip(label, onClick = { onSelect(index) },
                    selected = index == selectedIndex)
            }
        }
    }
}
