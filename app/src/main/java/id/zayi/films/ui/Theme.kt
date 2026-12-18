package id.zayi.films.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * House tokens, same as Zayi Reader and the films site.
 * Dark is the cinema default. Light is a Look choice.
 * Radius 12. No gradients, no glass, no emoji icons.
 */
object House {
    val Bg = Color(0xFF14161A)
    val Panel = Color(0xFF1C1F25)
    val Bar = Color(0xFF262B33)
    val Line = Color(0xFF2C313A)
    val Text = Color(0xFFD9D4CB)
    val Muted = Color(0xFF9A948A)
    val Copper = Color(0xFFD08A4E)
    val OnCopper = Color(0xFF1C130A)
    val Danger = Color(0xFFE08A7A)
    val Outline = Color(0xFF7A7568)
    val Raised = Color(0xFF23272F)
    val CopperBright = Color(0xFFE09A5E)
    val CopperDeep = Color(0xFFB97840)

    val LightBg = Color(0xFFF6F1E7)
    val LightPanel = Color(0xFFFFFDF8)
    val LightText = Color(0xFF24211C)
    val LightMuted = Color(0xFF6B6455)
    val LightAccent = Color(0xFF8A4B1F)
    val LightLine = Color(0xFFC4B294)
    val LightRaised = Color(0xFFEFE6D2)
    val LightBar = Color(0xFFEEE3CE)

    val Radius = 12.dp
    val ButtonRadius = 14.dp
    val DialogRadius = 20.dp
    val BoxGap = 8.dp
    val MinTarget = 48.dp
}

private fun fullScheme(
    dark: Boolean, primary: Color, onPrimary: Color, bg: Color, panel: Color,
    bar: Color, line: Color, text: Color, muted: Color, error: Color,
    outline: Color,
): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary, onPrimary = onPrimary,
        primaryContainer = bar, onPrimaryContainer = text,
        inversePrimary = primary,
        secondary = muted, onSecondary = bg,
        secondaryContainer = primary, onSecondaryContainer = onPrimary,
        tertiary = primary, onTertiary = onPrimary,
        tertiaryContainer = bar, onTertiaryContainer = text,
        background = bg, onBackground = text,
        surface = panel, onSurface = text,
        surfaceVariant = bar, onSurfaceVariant = muted,
        surfaceTint = panel,
        inverseSurface = text, inverseOnSurface = bg,
        error = error, onError = bg,
        errorContainer = bar, onErrorContainer = error,
        outline = outline, outlineVariant = line, scrim = Color.Black,
        surfaceBright = bar, surfaceDim = bg,
        surfaceContainer = panel, surfaceContainerHigh = bar,
        surfaceContainerHighest = bar, surfaceContainerLow = panel,
        surfaceContainerLowest = bg,
    )
}

private fun houseStyle(
    family: FontFamily, size: Int, lineHeight: Int,
    weight: FontWeight = FontWeight.Normal,
) = TextStyle(
    fontFamily = family, fontSize = size.sp,
    lineHeight = lineHeight.sp, fontWeight = weight,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.Both,
    ),
)

private val houseTypography = Typography(
    displayLarge = houseStyle(FontFamily.Serif, 57, 64),
    displayMedium = houseStyle(FontFamily.Serif, 45, 52),
    displaySmall = houseStyle(FontFamily.Serif, 36, 44),
    headlineLarge = houseStyle(FontFamily.Serif, 32, 40, FontWeight.SemiBold),
    headlineMedium = houseStyle(FontFamily.Serif, 24, 32, FontWeight.SemiBold),
    headlineSmall = houseStyle(FontFamily.Serif, 24, 32, FontWeight.SemiBold),
    titleLarge = houseStyle(FontFamily.Serif, 20, 28, FontWeight.SemiBold),
    titleMedium = houseStyle(FontFamily.Serif, 16, 24, FontWeight.SemiBold),
    titleSmall = houseStyle(FontFamily.SansSerif, 14, 20, FontWeight.SemiBold),
    bodyLarge = houseStyle(FontFamily.SansSerif, 16, 24),
    bodyMedium = houseStyle(FontFamily.SansSerif, 14, 20),
    bodySmall = houseStyle(FontFamily.SansSerif, 12, 16),
    labelLarge = houseStyle(FontFamily.SansSerif, 15, 20, FontWeight.SemiBold),
    labelMedium = houseStyle(FontFamily.SansSerif, 12, 16, FontWeight.Medium),
    labelSmall = houseStyle(FontFamily.SansSerif, 11, 16, FontWeight.Medium),
)

@Composable
fun ZayiFilmsTheme(light: Boolean, content: @Composable () -> Unit) {
    val scheme = if (light) {
        fullScheme(
            dark = false, primary = House.LightAccent, onPrimary = Color.White,
            bg = House.LightBg, panel = House.LightPanel, bar = House.LightBar,
            line = House.LightLine, text = House.LightText,
            muted = House.LightMuted, error = House.LightAccent,
            outline = House.LightMuted,
        )
    } else {
        fullScheme(
            dark = true, primary = House.Copper, onPrimary = House.OnCopper,
            bg = House.Bg, panel = House.Panel, bar = House.Bar, line = House.Line,
            text = House.Text, muted = House.Muted, error = House.Danger,
            outline = House.Outline,
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = houseTypography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(House.Radius),
            medium = RoundedCornerShape(House.ButtonRadius),
            large = RoundedCornerShape(16.dp),
            extraLarge = RoundedCornerShape(House.DialogRadius),
        ),
        content = content,
    )
}

/** True removes press scale, fades, and poster crossfade. */
val LocalReduceMotion = compositionLocalOf { false }
