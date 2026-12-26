package com.youtubly.app.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.unit.ColorProvider
import com.youtubly.app.look.Appearance
import com.youtubly.app.look.Corners
import com.youtubly.app.look.L
import com.youtubly.app.look.ThemeColors
import com.youtubly.app.look.Themes

/** The active theme for the home-screen widgets. With "System" they turn dark and light together with the phone, by themselves. */
class WidgetLook private constructor(private val day: ThemeColors, private val night: ThemeColors, val corner: Dp, val arabic: Boolean) {
    private fun pick(token: (ThemeColors) -> Int): ColorProvider =
        androidx.glance.color.ColorProvider(day = Color(token(day)), night = Color(token(night)))

    val card get() = pick { it.kCardBg }
    val text get() = pick { it.kTextPrimary }
    val dim get() = pick { it.kTextSecondary }
    val accentText get() = pick { it.kAccentDark }
    val accent get() = pick { it.kAccent }
    val onAccent get() = pick { it.kTextOnAccent }
    val track get() = pick { it.kProgressTrack }
    val placeholder get() = pick { it.kSurfaceVariant }

    fun t(en: String, ar: String) = if (arabic) ar else en

    companion object {
        fun of(ctx: Context): WidgetLook {
            val look = Themes.active(ctx)
            val mode = Themes.prefs(ctx).value.appearance
            return WidgetLook(
                day = look.colors(night = mode == Appearance.DARK), night = look.colors(night = mode != Appearance.LIGHT),
                corner = Corners.card(look.corners).dp, arabic = L.isAr(ctx)
            )
        }
    }
}
