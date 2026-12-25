package com.youtubly.app.data.remote.newpipe

import com.youtubly.app.core.ErrorLog
import com.youtubly.app.core.StreamHeaders
import com.youtubly.app.domain.model.StreamInfoResult
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The app's own way to get a video's stream links, independent of the extractor library.
 *
 * The library is pinned to one release, and YouTube changes things between releases (at the moment even the newest
 * release is answered "This video is not available" for ordinary videos). This asks YouTube's player endpoint
 * directly as the visionOS app does — a client that needs neither a proof-of-origin token nor YouTube's JavaScript
 * player — with the current profile list (see [ClientProfileStore]), and verifies the links before returning them.
 * Returns null when no profile gives links that are actually served, so the caller reports the extractor's error.
 */
@Singleton
class PlayerFallback @Inject constructor(
    http: OkHttpClient,
    json: Json,
    private val profiles: ClientProfileStore,
) {
    private val client = NativePlayerClient(http, json)

    /** @param skip profile ids that must not be tried (links they gave were already refused for this video). */
    suspend fun fetch(videoUrl: String, skip: Set<String> = emptySet()): StreamInfoResult? {
        val id = videoId(videoUrl) ?: return null
        var result = client.resolve(id, profiles.ordered(), skip)
        // Every client refused although the phone is online: the list may be out of date. Get the newest one now and,
        // if it really changed, ask once more, so the video opens on this very tap instead of hours later.
        if (result.info == null && result.problems.any(::isFinding) && refreshDue() &&
            profiles.refreshNow() == ClientProfileStore.Refresh.CHANGED) {
            result = client.resolve(id, profiles.ordered(), skip)
        }
        val info = result.info
        val profile = result.profile
        if (info == null || profile == null) {
            // One line per profile for the Diagnostics page: this is what to send when playback breaks again.
            // (Not when the only trouble is having no connection: that is not a finding.)
            if (result.problems.any(::isFinding)) {
                ErrorLog.record("Player source", IllegalStateException(result.problems.joinToString("; ")))
            }
            return null
        }
        // The kids-video helper is not made the first choice: it only serves H.264/AAC, so normal videos keep visionOS.
        if (profile.clientName != "IOS_PRODUCER") profiles.markGood(profile.id)
        // The player and the downloader must use the same user-agent these links were checked with.
        StreamHeaders.registerNative(profile.clientName, profile.userAgent)
        if (profile.clientName == "VISIONOS") StreamHeaders.visionOsUserAgent = profile.userAgent
        return info
    }

    private fun isFinding(problem: String) = OFFLINE_MARKERS.none { it in problem }

    /** One private or removed video after another must not cause a download each. */
    @Volatile private var lastForcedMs = 0L
    private fun refreshDue(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastForcedMs < FORCED_REFRESH_GAP_MS) return false
        lastForcedMs = now
        return true
    }

    companion object {
        private const val FORCED_REFRESH_GAP_MS = 5 * 60_000L
        private val OFFLINE_MARKERS = listOf("UnknownHostException", "ConnectException", "SocketTimeoutException", "InterruptedIOException", "SSLException")

        /** The 11-character id from a watch, short, shorts or embed link, or the bare id itself. */
        fun videoId(url: String): String? {
            val patterns = listOf(
                Regex("[?&]v=([A-Za-z0-9_-]{11})"),
                Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
                Regex("/(?:shorts|embed|live)/([A-Za-z0-9_-]{11})"),
                Regex("^([A-Za-z0-9_-]{11})$"),
            )
            return patterns.firstNotNullOfOrNull { it.find(url)?.groupValues?.get(1) }
        }
    }
}
