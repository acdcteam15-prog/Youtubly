package com.youtubly.app.data.remote.newpipe

import android.content.Context
import android.util.Log
import com.youtubly.app.BuildConfig
import com.youtubly.app.data.local.datastore.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the list of YouTube client profiles ([ClientProfile]) current without a new APK.
 *
 * The app's own GitHub repository carries a small `youtube-clients.json`, rewritten every day by the
 * "Refresh YouTube clients" workflow from the values the extractor and yt-dlp projects currently use. This store
 * downloads it (at most every few hours, in the background, never blocking playback), keeps the last good copy on
 * disk, and merges it with the built-in profiles. Offline or without a repository configured, the built-in
 * profiles are used.
 */
@Singleton
class ClientProfileStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val http: OkHttpClient,
    private val prefs: UserPreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val file get() = File(context.filesDir, FILE_NAME)
    private val memory by lazy { context.getSharedPreferences("youtube_clients", Context.MODE_PRIVATE) }

    @Volatile private var downloaded: List<ClientProfile>? = null
    @Volatile private var lastAttemptMs = 0L
    @Volatile private var lastOkMs = 0L

    /** The profiles in the order to try: the one that worked last time first, then the rest. Never touches the network. */
    fun ordered(): List<ClientProfile> {
        refreshInBackground()
        val all = ClientProfiles.merge(downloadedProfiles())
        val good = memory.getString(KEY_LAST_GOOD, null)
        return if (good == null) all else all.sortedBy { if (it.id == good) 0 else 1 }
    }

    fun markGood(id: String) { memory.edit().putString(KEY_LAST_GOOD, id).apply() }

    private fun downloadedProfiles(): List<ClientProfile> {
        downloaded?.let { return it }
        val fromDisk = runCatching { ClientProfiles.decode(file.readText()) }.getOrDefault(emptyList())
        downloaded = fromDisk
        return fromDisk
    }

    private fun refreshInBackground() {
        val now = System.currentTimeMillis()
        val wait = if (lastOkMs > 0) REFRESH_OK_MS else REFRESH_RETRY_MS
        if (now - lastAttemptMs < wait) return
        val repo = BuildConfig.UPDATE_REPO
        if (repo.isBlank() || repo.startsWith("CHANGE_ME")) return
        lastAttemptMs = now
        scope.launch {
            runCatching {
                val token = prefs.githubToken.first()
                val request = Request.Builder()
                    .url("https://raw.githubusercontent.com/$repo/HEAD/$FILE_NAME")
                    .header("Cache-Control", "no-cache")
                    .apply { if (token.isNotBlank()) header("Authorization", "token $token") }
                    .build()
                http.newCall(request).execute().use { r ->
                    if (!r.isSuccessful) { Log.w(TAG, "Profile list: HTTP ${r.code}"); return@use }
                    val text = r.body?.string().orEmpty()
                    val list = ClientProfiles.decode(text)
                    if (list.isNotEmpty()) {
                        file.writeText(text)
                        downloaded = list
                        lastOkMs = System.currentTimeMillis()
                    }
                }
            }.onFailure { Log.w(TAG, "Profile list download failed: ${it.message}") }
        }
    }

    private companion object {
        const val TAG = "YoutublyClients"
        const val FILE_NAME = "youtube-clients.json"
        const val KEY_LAST_GOOD = "last_good"
        const val REFRESH_OK_MS = 6L * 60 * 60 * 1000
        const val REFRESH_RETRY_MS = 30L * 60 * 1000
    }
}
