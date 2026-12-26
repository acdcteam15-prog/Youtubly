package com.youtubly.app.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.youtubly.app.look.Appearance
import com.youtubly.app.look.Corners
import com.youtubly.app.look.GradientMath
import com.youtubly.app.look.LookResolver
import com.youtubly.app.look.Themes

/** Booky's Material 3 mapping. Tones Material adds by itself (tints, extra containers) all point at a token. */
private fun KColors.toScheme(night: Boolean): ColorScheme {
    val base = if (night) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = kBrand, onPrimary = kOnBrand, primaryContainer = kSurfaceVariant, onPrimaryContainer = kTextPrimary, inversePrimary = kAccent,
        secondary = kAccent, onSecondary = kTextOnAccent, secondaryContainer = kAccent, onSecondaryContainer = kTextOnAccent,
        tertiary = kAccentDark, onTertiary = kOnBrand, tertiaryContainer = kSurfaceVariant, onTertiaryContainer = kTextPrimary,
        background = kBackground, onBackground = kTextPrimary,
        surface = kSurface, onSurface = kTextPrimary, surfaceVariant = kSurfaceVariant, onSurfaceVariant = kTextSecondary,
        surfaceTint = kSurface, inverseSurface = kScrim, inverseOnSurface = kTextOnDark,
        error = error, onError = onError, errorContainer = kSurfaceVariant, onErrorContainer = error,
        outline = kDivider, outlineVariant = kDivider, scrim = kScrim,
        surfaceBright = kSurface, surfaceDim = kBackground,
        // sheets, menus and dialogs take kSurface; text fields and quiet tiles kSurfaceVariant
        surfaceContainerLowest = kSurface, surfaceContainerLow = kSurface, surfaceContainer = kSurface,
        surfaceContainerHigh = kSurface, surfaceContainerHighest = kSurfaceVariant
    )
}

/** Chips, search boxes and other pills keep their shape whatever the corner setting says. */
val PillShape = RoundedCornerShape(32.dp)

/** Pictures of videos and playlists. */
val CoverShape = RoundedCornerShape(Corners.COVER.dp)

/** small/medium: covers and rows; large: cards; extraLarge: hero cards, sheets and dialogs. */
private fun shapesFor(corners: String) = Shapes(
    extraSmall = CoverShape,
    small = CoverShape,
    medium = CoverShape,
    large = RoundedCornerShape(Corners.card(corners).dp),
    extraLarge = RoundedCornerShape(Corners.hero(corners).dp)
)

/** What is on screen now: the person's choices, the day's theme and light or dark. [forceDark] is for Bedtime. */
@Composable
private fun rememberShownLook(forceDark: Boolean): ShownLook {
    val ctx = LocalContext.current
    val prefs by Themes.prefs(ctx).collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // The app can stay open over Fajr: look again then, and whenever it comes back to the screen.
    LaunchedEffect(prefs) {
        now = System.currentTimeMillis()
        while (true) {
            val wait = LookResolver.next(prefs, System.currentTimeMillis()).at - System.currentTimeMillis()
            kotlinx.coroutines.delay(wait.coerceIn(1_000L, 10 * 60_000L))
            now = System.currentTimeMillis()
        }
    }
    LifecycleResumeEffect(Unit) {
        now = System.currentTimeMillis()
        onPauseOrDispose { }
    }
    val system = isSystemInDarkTheme()
    val night = forceDark || when (prefs.appearance) { Appearance.DARK -> true; Appearance.LIGHT -> false; else -> system }
    val look = remember(prefs, now) { LookResolver.active(prefs, now) }
    return ShownLook(look, night)
}

/** App theme. Changes cross-fade over ~350 ms. */
@Composable
fun YoutublyTheme(forceDark: Boolean = false, content: @Composable () -> Unit) {
    val shown = rememberShownLook(forceDark)
    val colors = fadingColors(shown)
    val scheme = remember(colors) { colors.toScheme(shown.night) }

    // The clock and battery sit on the header band (kPrimary), the navigation bar on the page: each gets icons that show on it.
    val view = LocalView.current
    if (!view.isInEditMode) {
        // Keyed on the look only, so it doesn't stomp on a screen (e.g. the player) that temporarily overrides the icon colour.
        DisposableEffect(shown) {
            (view.context as? android.app.Activity)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    if (!StatusIcons.held) isAppearanceLightStatusBars = GradientMath.isLight(shown.colors.kPrimary)
                    isAppearanceLightNavigationBars = GradientMath.isLight(shown.colors.kBackground)
                }
            }
            onDispose { }
        }
    }
    CompositionLocalProvider(LocalLook provides shown, LocalKColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = YoutublyTypography, shapes = remember(shown.look.corners) { shapesFor(shown.look.corners) }) {
            CompositionLocalProvider(LocalContentColor provides colors.kTextPrimary, content = content)
        }
    }
}

/** The player holds the status bar icons white while it is open. */
object StatusIcons { var held = false }
