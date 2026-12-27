package com.youtubly.app.look

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.youtubly.app.AppActivity
import com.youtubly.app.R

/**
 * Wakes the app twice a day: at Fajr (the theme changes, so the widgets and the icon are drawn again) and at sunrise (the
 * silent morning note). No exact-alarm permission is needed: a few minutes late is fine. Also runs after a restart, an app
 * update and a clock change, because Android forgets alarms then.
 */
class LookAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext
        // Android may stop the app as soon as this returns: stay a moment longer, until the widgets and the icon are done.
        val pending = goAsync()
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ runCatching { pending.finish() } }, 5_000L)
        runCatching {
            Themes.onTick(app)
            note(app)
        }.onFailure { com.youtubly.app.core.ErrorLog.record("Theme of the day", it) }
        schedule(app)
    }

    companion object {
        private const val CHANNEL = "daily_theme"
        private const val NOTE_ID = 7240

        private fun intent(ctx: Context, flags: Int): PendingIntent? =
            PendingIntent.getBroadcast(ctx, 0, Intent(ctx, LookAlarm::class.java), flags or PendingIntent.FLAG_IMMUTABLE)

        /** Sets the next alarm (the old one is replaced), or none when the daily theme is off. */
        fun schedule(ctx: Context) {
            val app = ctx.applicationContext
            val manager = app.getSystemService(AlarmManager::class.java) ?: return
            val p = Themes.prefs(app).value
            if (!p.daily) {
                intent(app, PendingIntent.FLAG_NO_CREATE)?.let { manager.cancel(it); it.cancel() }
                return
            }
            val pending = intent(app, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
            runCatching { manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, LookResolver.next(p, System.currentTimeMillis()).at + 1_000L, pending) }
        }

        /** "Today's look: Rose". Silent, once a day, and it goes away by itself in the evening. */
        private fun note(app: Context) {
            val p = Themes.prefs(app).value
            val now = System.currentTimeMillis()
            if (!p.daily || !p.morningNote || !LookResolver.isMorning(p, now)) return
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val manager = NotificationManagerCompat.from(app)
            if (!manager.areNotificationsEnabled() || !Themes.firstNoteOf(app, LookResolver.day(p, now).toEpochDay())) return
            val ar = L.isAr(app)
            app.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, if (ar) "سمة اليوم" else "Theme of the day", NotificationManager.IMPORTANCE_LOW)
            )
            val open = PendingIntent.getActivity(
                app, NOTE_ID,
                Intent(Intent.ACTION_VIEW, Uri.parse("youtubly://appearance")).setClass(app, AppActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val n = NotificationCompat.Builder(app, CHANNEL)
                .setSmallIcon(R.drawable.ic_tile_play)
                .setColor(Themes.notifyColor(app))
                .setContentTitle(if (ar) "مظهر اليوم" else "Today's look")
                .setContentText(L.title(Themes.active(app, now), ar))
                .setContentIntent(open).setAutoCancel(true).setSilent(true).setLocalOnly(true)
                .setTimeoutAfter(16 * 60 * 60 * 1000L)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
            try { manager.notify(NOTE_ID, n) } catch (_: SecurityException) {}
        }
    }
}
