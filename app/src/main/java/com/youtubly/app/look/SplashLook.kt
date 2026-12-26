package com.youtubly.app.look

import android.app.Activity
import android.os.Build
import com.youtubly.app.R

/** The splash screen of the next start, in the active theme (Android 12+). Made by tools/make_theme_icons.py: do not edit. */
object SplashLook {
    fun apply(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching { activity.splashScreen.setSplashScreenTheme(style(Themes.active(activity).theme)) }
    }

    private fun style(theme: String): Int = when (theme) {
        "classic" -> R.style.Theme_Youtubly_Starting_Classic
        "paper" -> R.style.Theme_Youtubly_Starting_Paper
        "sky" -> R.style.Theme_Youtubly_Starting_Sky
        "mint" -> R.style.Theme_Youtubly_Starting_Mint
        "ocean" -> R.style.Theme_Youtubly_Starting_Ocean
        "forest" -> R.style.Theme_Youtubly_Starting_Forest
        "rose" -> R.style.Theme_Youtubly_Starting_Rose
        "graphite" -> R.style.Theme_Youtubly_Starting_Graphite
        "black" -> R.style.Theme_Youtubly_Starting_Black
        "emerald" -> R.style.Theme_Youtubly_Starting_Emerald
        "midnight" -> R.style.Theme_Youtubly_Starting_Midnight
        "lavender" -> R.style.Theme_Youtubly_Starting_Lavender
        "sunset" -> R.style.Theme_Youtubly_Starting_Sunset
        "coffee" -> R.style.Theme_Youtubly_Starting_Coffee
        "olive" -> R.style.Theme_Youtubly_Starting_Olive
        "cherry" -> R.style.Theme_Youtubly_Starting_Cherry
        "arctic" -> R.style.Theme_Youtubly_Starting_Arctic
        "turquoise" -> R.style.Theme_Youtubly_Starting_Turquoise
        "coral" -> R.style.Theme_Youtubly_Starting_Coral
        else -> R.style.Theme_Youtubly_Starting_Booky
    }
}
