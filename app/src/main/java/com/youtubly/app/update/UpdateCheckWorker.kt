package com.youtubly.app.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.youtubly.app.AppActivity
import com.youtubly.app.R
import com.youtubly.app.data.local.datastore.UserPreferences
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Every six hours (on any network): updates the playback engine's client list, then looks for a new build and posts one notification per build. */
@HiltWorker
class UpdateCheckWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted params: WorkerParameters,
    private val repository: UpdateRepository,
    private val prefs: UserPreferences,
    private val engineProfiles: com.youtubly.app.data.remote.newpipe.ClientProfileStore
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        // The playback engine's client list, even when app update checks are switched off.
        engineProfiles.refreshNow()
        if (!prefs.autoUpdateCheck.first()) return Result.success()
        val state = repository.check()
        val info = (state as? UpdateState.Available)?.info ?: (state as? UpdateState.Ready)?.info
        if (info != null) {
            val build = info.build
            // Wi-Fi only: fetch the new build now so installing it later is one tap.
            var ready = state is UpdateState.Ready
            if (!ready && prefs.autoDownloadUpdates.first() && repository.canInstall() && !isMetered()) {
                ready = repository.download(info) is UpdateState.Ready
            }
            if (build != prefs.skippedBuild.first() && build != prefs.notifiedBuild.first()) {
                notify(info, ready)
                prefs.setNotifiedBuild(build)
            }
        }
        // A failed check (offline, rate limit) is not worth retrying: the next run is in 6 hours.
        return Result.success()
    }

    private fun isMetered(): Boolean =
        appContext.getSystemService(android.net.ConnectivityManager::class.java)?.isActiveNetworkMetered != false

    private fun notify(info: ReleaseInfo, ready: Boolean) {
        val granted = android.os.Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted || !NotificationManagerCompat.from(appContext).areNotificationsEnabled()) return

        val manager = appContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "App updates", NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(Intent.ACTION_VIEW, Uri.parse("youtubly://updates"))
            .setClass(appContext, AppActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(appContext, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_play)
            .setColor(com.youtubly.app.look.Themes.notifyColor(appContext))
            .setContentTitle(if (ready) "Youtubly ${info.versionName} is ready to install" else "Youtubly ${info.versionName} is available")
            .setContentText(if (ready) "Tap to install it now" else if (info.required) "Required update - tap to install" else "Tap to see what is new and update")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val CHANNEL_ID = "app_updates"
        private const val NOTIFICATION_ID = 7001
        private const val WORK_NAME = "update-check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        /** Once, as soon as there is a network: playback just failed everywhere, so a fixed build may be waiting. */
        fun runNow(context: Context) {
            runCatching {
                val request = androidx.work.OneTimeWorkRequestBuilder<UpdateCheckWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
                WorkManager.getInstance(context).enqueueUniqueWork("$WORK_NAME-now", androidx.work.ExistingWorkPolicy.KEEP, request)
            }
        }
    }
}
