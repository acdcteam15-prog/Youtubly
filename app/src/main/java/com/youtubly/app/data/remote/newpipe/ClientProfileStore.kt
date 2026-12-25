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
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
    private val refreshLock = kotlinx.coroutines.sync.Mutex()

    /** What the engine runs on now, for Settings > App updates. */
    data class EngineInfo(val listDate: String?, val checkedAtMs: Long, val lastGood: String?)

    private val _engine = kotlinx.coroutines.flow.MutableStateFlow<EngineInfo?>(null)
    val engine: kotlinx.coroutines.flow.StateFlow<EngineInfo?> = _engine

    private fun publishInfo() {
        _engine.value = EngineInfo(memory.getString(KEY_LIST_DATE, null), memory.getLong(KEY_LAST_OK, 0L), memory.getString(KEY_LAST_GOOD, null))
    }

    /** The profiles in the order to try: the one that worked last time first, then the rest. Never touches the network. */
    fun ordered(): List<ClientProfile> {
        refreshInBackground()
        val all = ClientProfiles.merge(downloadedProfiles())
        val good = memory.getString(KEY_LAST_GOOD, null)
        return if (good == null) all else all.sortedBy { if (it.id == good) 0 else 1 }
    }

    fun markGood(id: String) { memory.edit().putString(KEY_LAST_GOOD, id).apply(); publishInfo() }

    private fun downloadedProfiles(): List<ClientProfile> {
        downloaded?.let { return it }
        val fromDisk = runCatching { ClientProfiles.decode(file.readText()) }.getOrDefault(emptyList())
        downloaded = fromDisk
        return fromDisk
    }

    /** Downloads the list when the last good copy is a few hours old. Returns at once. */
    fun refreshInBackground() {
        if (_engine.value == null) publishInfo()
        val now = System.currentTimeMillis()
        if (now - memory.getLong(KEY_LAST_OK, 0L) in 0 until REFRESH_OK_MS) return
        if (now - lastAttemptMs < REFRESH_RETRY_MS) return
        lastAttemptMs = now
        scope.launch { refreshNow() }
    }

    enum class Refresh { CHANGED, SAME, FAILED }

    /**
     * Downloads the list right now: when every source fails, on the background schedule, and from the "Update engine"
     * button. The current list stays in use if anything goes wrong.
     */
    suspend fun refreshNow(): Refresh = refreshLock.withLock {
        withContext(Dispatchers.IO) {
            val repo = BuildConfig.UPDATE_REPO
            if (repo.isBlank() || repo.startsWith("CHANGE_ME")) return@withContext Refresh.FAILED
            lastAttemptMs = System.currentTimeMillis()
            try {
                val token = prefs.githubToken.first()
                val request = Request.Builder()
                    .url("https://raw.githubusercontent.com/$repo/HEAD/$FILE_NAME")
                    .header("Cache-Control", "no-cache")
                    .apply { if (token.isNotBlank()) header("Authorization", "token $token") }
                    .build()
                quickHttp.newCall(request).execute().use { r ->
                    if (!r.isSuccessful) { Log.w(TAG, "Profile list: HTTP ${r.code}"); return@withContext Refresh.FAILED }
                    val text = r.body.string()
                    val list = ClientProfiles.decode(text)
                    if (list.isEmpty()) return@withContext Refresh.FAILED
                    val changed = list != downloadedProfiles()
                    if (changed) {
                        // Whole file or nothing: a crash half-way must not leave a broken copy.
                        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
                        tmp.writeText(text)
                        if (!tmp.renameTo(file)) { file.writeText(text); tmp.delete() }
                        downloaded = list
                    }
                    memory.edit().putLong(KEY_LAST_OK, System.currentTimeMillis()).putString(KEY_LIST_DATE, ClientProfiles.dateOf(text)).apply()
                    publishInfo()
                    if (changed) Refresh.CHANGED else Refresh.SAME
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Profile list download failed: ${e.message}")
                Refresh.FAILED
            }
        }
    }

    /** The shared client may wait a minute for an answer; a rescue in progress can't. */
    private val quickHttp by lazy { http.newBuilder().callTimeout(15, java.util.concurrent.TimeUnit.SECONDS).build() }

    private companion object {
        const val TAG = "YoutublyClients"
        const val FILE_NAME = "youtube-clients.json"
        const val KEY_LAST_GOOD = "last_good"
        const val KEY_LAST_OK = "last_ok"
        const val KEY_LIST_DATE = "list_date"
        const val REFRESH_OK_MS = 6L * 60 * 60 * 1000
        const val REFRESH_RETRY_MS = 15L * 60 * 1000
    }
}
