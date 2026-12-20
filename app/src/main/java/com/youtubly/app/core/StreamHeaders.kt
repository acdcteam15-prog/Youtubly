package com.youtubly.app.core

/**
 * The request headers YouTube's video servers expect for a stream link. A link is only served to the same kind of
 * client that asked for it (visionOS app, Android app, web…), and the link itself says which one in its `c=` value,
 * so the player and the downloader both ask here instead of each guessing.
 *
 * Plain Kotlin on purpose (no Android types) so it is covered by ordinary unit tests.
 */
object StreamHeaders {
    /**
     * The User-Agent of the visionOS client profile that produced the links now in use, set by the built-in player
     * client ([com.youtubly.app.data.remote.newpipe.PlayerFallback]). Null = the links came from the extractor
     * library, which then supplies its own.
     */
    @Volatile var visionOsUserAgent: String? = null

    /** User-Agent of the profile that produced the current links, by the client name in the link ("c=IOS"). */
    private val nativeUserAgents = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** Forgets every registered client (tests). */
    fun resetNative() = nativeUserAgents.clear()

    /** Called by the built-in player client after its links passed the check, so playback and downloads match. */
    fun registerNative(clientName: String, userAgent: String) {
        nativeUserAgents[clientName.uppercase()] = userAgent
        // The producer app's links carry the short name of the iOS family.
        if (clientName.equals("IOS_PRODUCER", ignoreCase = true)) nativeUserAgents["IOS"] = userAgent
    }

    /** Looks up the extractor library's own user-agent for a client; replaced in tests. */
    @Volatile var extractorUserAgent: (method: String) -> String? = { method ->
        runCatching {
            Class.forName("org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper")
                .getMethod(method, org.schabi.newpipe.extractor.localization.Localization::class.java)
                .invoke(null, null) as String
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    const val WEB_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"
    const val ANDROID_VR_UA =
        "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    const val IOS_UA = "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
    const val VISIONOS_UA =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"

    /** Matches "&c=IOS" in stream URLs and "/c/IOS/" in HLS manifest paths. */
    private val CLIENT_REGEX = Regex("[?&/]c[=/]([A-Za-z_]+)")

    fun clientOf(url: String): String? = CLIENT_REGEX.find(url)?.groupValues?.get(1)?.uppercase()

    fun forUrl(url: String): Map<String, String> = forClient(clientOf(url))

    private fun forClient(client: String?): Map<String, String> {
        client?.let { nativeUserAgents[it] }?.let { return mapOf("User-Agent" to it) }
        return builtInFor(client)
    }

    private fun builtInFor(client: String?): Map<String, String> = when (client) {
        "ANDROID_VR" -> mapOf("User-Agent" to ANDROID_VR_UA)
        "ANDROID" -> mapOf("User-Agent" to (extractorUserAgent("getAndroidUserAgent") ?: ANDROID_VR_UA))
        "IOS" -> mapOf("User-Agent" to (extractorUserAgent("getIosUserAgent") ?: IOS_UA))
        "VISIONOS" -> mapOf("User-Agent" to (visionOsUserAgent ?: extractorUserAgent("getVisionOsUserAgent") ?: VISIONOS_UA))
        else -> mapOf(
            "User-Agent" to WEB_UA,
            "Origin" to "https://www.youtube.com",
            "Referer" to "https://www.youtube.com/",
        )
    }
}

/**
 * Remembers, for the length of one app run, which sources YouTube refused for which video, so that the next try
 * for the same video goes to a different source instead of asking the same one again.
 */
object StreamHealth {
    private const val MAX_VIDEOS = 64
    private val refused = object : LinkedHashMap<String, MutableSet<String>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MutableSet<String>>?) = size > MAX_VIDEOS
    }

    /** Source names: "extractor" for the library, otherwise a client profile id. */
    const val EXTRACTOR = "extractor"

    @Synchronized fun markRefused(videoId: String, source: String) {
        refused.getOrPut(videoId) { mutableSetOf() }.add(source)
    }

    @Synchronized fun refusedSources(videoId: String): Set<String> = refused[videoId]?.toSet() ?: emptySet()

    @Synchronized fun clear(videoId: String) { refused.remove(videoId) }

    @Synchronized fun clearAll() = refused.clear()
}
