package com.youtubly.app.look

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper

/**
 * The launcher icon in the colours of the active theme, by day or by night. Every look has an activity-alias in the manifest
 * and exactly one is enabled; the icons and aliases are made by tools/make_theme_icons.py.
 *
 * Android closes the recent-apps entry an app was opened from when that entry is switched off, so the change is only made
 * while no screen is open and nothing plays (not in picture-in-picture, not in background audio). Until then it waits.
 */
object AppIcon {
    private const val PKG = "com.youtubly.app"

    /** The icon that has been on home screens since the first version. */
    private const val ORIGINAL = "$PKG.MainActivity"

    fun alias(theme: String, night: Boolean): String = "$PKG.icon.$theme" + if (night) ".night" else ""

    @Volatile private var started = 0
    /** True while another app was opened for an answer (choosing a file, the app installer). */
    @Volatile var waiting = false

    /** True while the app only disappeared because the phone was locked: it must still be there after unlocking. */
    @Volatile private var locked = false

    fun onStart() { started++; waiting = false; locked = false }
    fun onStop(ctx: Context) {
        started = (started - 1).coerceAtLeast(0)
        locked = ctx.getSystemService(android.os.PowerManager::class.java)?.isInteractive == false
        if (!locked) sync(ctx)
    }

    private val main = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null

    /** Makes the icon the right one a little later, when nothing is going on by then. Safe to call at any time. */
    fun sync(ctx: Context) {
        val app = ctx.applicationContext
        main.post {
            pending?.let(main::removeCallbacks)
            val r = Runnable { if (free()) Thread { runCatching { apply(app) }.onFailure { com.youtubly.app.core.ErrorLog.record("App icon", it) } }.start() }
            pending = r
            main.postDelayed(r, 1_500L)
        }
    }

    private fun free() = started == 0 && !waiting && !locked && !com.youtubly.app.playback.PlaybackService.isAlive && !com.youtubly.app.playback.PipState.inPip.value

    @Synchronized
    private fun apply(app: Context) {
        val pm = app.packageManager
        val want = if (Themes.prefs(app).value.iconFollows) alias(Themes.active(app).theme, Themes.isNight(app)) else ORIGINAL
        // only entries that are switched on are found
        val on = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(app.packageName), 0).map { it.activityInfo.name }
        fun set(name: String, state: Int) = pm.setComponentEnabledSetting(ComponentName(app.packageName, name), state, PackageManager.DONT_KILL_APP)
        // the new one first, so there is never a moment without an icon
        if (want !in on) set(want, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        for (name in on) if (name != want && (name == ORIGINAL || name.startsWith("$PKG.icon."))) set(name, PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
    }
}
