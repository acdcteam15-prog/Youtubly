package com.youtubly.app.look

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The one place that knows which theme, accent and pattern are active now. Screens, widgets, notifications, the launcher
 * icon and the splash screen all ask it. Kept in a small preferences file that can be read at once, so nothing flashes
 * in the wrong colours while the app starts.
 */
object Themes {
    private const val FILE = "look"
    @Volatile private var flow: MutableStateFlow<LookPrefs>? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun sp(ctx: Context): SharedPreferences = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun state(ctx: Context): MutableStateFlow<LookPrefs> =
        flow ?: synchronized(this) { flow ?: MutableStateFlow(read(sp(ctx))).also { flow = it } }

    /** What the person chose; changes at once when a choice is made. */
    fun prefs(ctx: Context): StateFlow<LookPrefs> = state(ctx)

    /** The look on screen now. */
    fun active(ctx: Context, now: Long = System.currentTimeMillis()): ActiveLook = LookResolver.active(state(ctx).value, now)

    /** True when the phone itself is in dark mode. */
    fun phoneIsDark(ctx: Context): Boolean =
        (ctx.applicationContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    /** True when the app is dark now: the choice in Appearance, or the phone's own setting. */
    fun isNight(ctx: Context): Boolean = when (state(ctx).value.appearance) {
        Appearance.DARK -> true
        Appearance.LIGHT -> false
        else -> phoneIsDark(ctx)
    }

    /** The colour of the app in a notification. A notification follows the phone's light or dark, not the app's. */
    fun notifyColor(ctx: Context): Int = active(ctx).colors(phoneIsDark(ctx)).kAccentDark

    /** Saves a choice and brings everything outside the app's own screens up to date. */
    fun update(ctx: Context, change: (LookPrefs) -> LookPrefs) {
        val s = state(ctx)
        synchronized(this) {
            val next = change(s.value)
            if (next == s.value) return
            write(sp(ctx), next)
            s.value = next
        }
        LookAlarm.schedule(ctx)
        refreshOutside(ctx)
    }

    /** Called with every alarm and when the app opens: when the look has changed (at Fajr), the widgets are drawn again. */
    fun onTick(ctx: Context) {
        val now = signature(ctx)
        val file = sp(ctx)
        if (file.getString("shown", "") == now) return
        refreshOutside(ctx)
    }

    private fun signature(ctx: Context) = active(ctx).toString() + isNight(ctx) + state(ctx).value.language

    private fun refreshOutside(ctx: Context) {
        val app = ctx.applicationContext
        sp(app).edit().putString("shown", signature(app)).apply()
        AppIcon.sync(app)
        scope.launch {
            com.youtubly.app.widget.YoutublyWidget.refresh(app)
            com.youtubly.app.widget.PlaylistsWidget.refresh(app)
        }
    }

    // ---------------- first start after the update from the old theme settings ----------------

    fun isNew(ctx: Context): Boolean = !sp(ctx).contains("appearance")

    /** Takes over the old light / dark choice ("SYSTEM", "LIGHT", "DARK", "BLACK"). Black becomes the Black theme in dark. */
    fun takeOver(ctx: Context, oldMode: String) {
        if (!isNew(ctx)) return
        val p = state(ctx).value
        val next = when (oldMode) {
            "LIGHT" -> p.copy(appearance = Appearance.LIGHT)
            "DARK" -> p.copy(appearance = Appearance.DARK)
            "BLACK" -> p.copy(appearance = Appearance.DARK, theme = "black")
            else -> p
        }
        write(sp(ctx), next)
        state(ctx).value = next
    }

    // ---------------- backup ----------------

    private val notInBackup = setOf("shown", "note_day", "swap_day", "swap_key")

    fun dump(ctx: Context): Map<String, Any> {
        val out = HashMap<String, Any>()
        for ((k, v) in sp(ctx).all) if (v != null && k !in notInBackup) out[k] = v
        return out
    }

    /** Returns how many values were restored. */
    fun restore(ctx: Context, values: Map<String, Any>): Int {
        if (values.isEmpty()) return 0
        var n = 0
        val e = sp(ctx).edit()
        for ((k, v) in values) {
            if (k in notInBackup) continue
            when (v) {
                is Boolean -> e.putBoolean(k, v)
                is Int -> e.putInt(k, v)
                is String -> e.putString(k, v)
                is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
                else -> continue
            }
            n++
        }
        e.commit()
        val fresh = read(sp(ctx))
        update(ctx) { fresh }
        return n
    }

    // ---------------- file ----------------

    private fun read(s: SharedPreferences): LookPrefs {
        val d = LookPrefs()
        return LookPrefs(
            appearance = Appearance.valid(s.getString("appearance", null)),
            theme = ThemeCatalog.theme(s.getString("theme", null).orEmpty()).key,
            accent = s.getString("accent", null).orEmpty().takeIf(ThemeCatalog::hasAccent).orEmpty(),
            pattern = Pattern.valid(s.getString("pattern", null)),
            corners = Corners.valid(s.getString("corners", null)),
            gradients = s.getBoolean("gradients", d.gradients),
            daily = s.getBoolean("daily", d.daily),
            specialDays = s.getBoolean("special", d.specialDays),
            morningNote = s.getBoolean("note", d.morningNote),
            excluded = s.getStringSet("excluded", null)?.toSet() ?: d.excluded,
            swapDay = s.getLong("swap_day", d.swapDay),
            swapKey = s.getString("swap_key", null).orEmpty(),
            city = s.getString("city", null) ?: d.city,
            hijriShift = s.getInt("hijri_shift", 0).coerceIn(-2, 2),
            iconFollows = s.getBoolean("icon_follows", d.iconFollows),
            language = s.getString("language", null) ?: d.language,
            saved = SavedLook.decode(s.getString("saved", null))
        )
    }

    private fun write(s: SharedPreferences, p: LookPrefs) {
        s.edit()
            .putString("appearance", p.appearance).putString("theme", p.theme).putString("accent", p.accent)
            .putString("pattern", p.pattern).putString("corners", p.corners).putBoolean("gradients", p.gradients)
            .putBoolean("daily", p.daily).putBoolean("special", p.specialDays).putBoolean("note", p.morningNote)
            .putStringSet("excluded", p.excluded).putLong("swap_day", p.swapDay).putString("swap_key", p.swapKey)
            .putString("city", p.city).putInt("hijri_shift", p.hijriShift).putBoolean("icon_follows", p.iconFollows)
            .putString("language", p.language).putString("saved", SavedLook.encode(p.saved))
            .apply()
    }

    /** True the first time it is asked on [day]: the morning note comes once a day. */
    internal fun firstNoteOf(ctx: Context, day: Long): Boolean {
        if (sp(ctx).getLong("note_day", Long.MIN_VALUE) == day) return false
        sp(ctx).edit().putLong("note_day", day).apply()
        return true
    }
}

/** English or Arabic for the parts of the app that speak both: the theme pages, the widgets and the morning note. */
object L {
    fun isAr(ctx: Context): Boolean = isAr(Themes.prefs(ctx).value.language)
    fun isAr(language: String): Boolean = when (language) {
        "ar" -> true
        "en" -> false
        else -> java.util.Locale.getDefault().language == "ar"
    }

    /** "Rose", or "Friday · Emerald" on a special day. */
    fun title(look: ActiveLook, arabic: Boolean): String {
        val theme = ThemeCatalog.theme(look.theme).label(arabic)
        return look.occasion?.let { it.label(arabic) + " · " + theme } ?: theme
    }
}
