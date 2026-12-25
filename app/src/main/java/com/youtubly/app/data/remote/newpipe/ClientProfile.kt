package com.youtubly.app.data.remote.newpipe

import com.youtubly.app.core.StreamHeaders
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Everything that makes YouTube treat a request as coming from one particular official app. YouTube changes these
 * details from time to time; keeping them as data (not code) means a change is a small file edit that the app picks
 * up by itself (see [ClientProfileStore]) rather than a new APK.
 *
 * Only clients that need no "proof of origin" token and no JavaScript player are listed: the visionOS app client
 * (and, for "made for kids" videos, the iOS producer client). The Android VR and iOS clients now need a token and are
 * answered with 403.
 */
data class ClientProfile(
    val id: String,
    val clientName: String,
    val clientVersion: String,
    /** The numeric client id sent as X-YouTube-Client-Name (visionOS = 101). */
    val clientId: String,
    val userAgent: String,
    /** Which server answers: the website's API host, or the one the phone apps use. */
    val host: Host = Host.WWW,
    val deviceMake: String? = null,
    val deviceModel: String? = null,
    val osName: String? = null,
    val osVersion: String? = null,
    val clientScreen: String? = null,
    val platform: String? = null,
    /** The phone-app request shape: "&t=…&id=…" in the address, a cpn in the body, API format header 2. */
    val appStyle: Boolean = false,
) {
    enum class Host(val code: String, val base: String) {
        WWW("www", "https://www.youtube.com/youtubei/v1/"),
        GAPIS("gapis", "https://youtubei.googleapis.com/youtubei/v1/");

        companion object { fun of(code: String?): Host? = entries.firstOrNull { it.code == code } }
    }
}

object ClientProfiles {
    /**
     * Built in, used until a newer list has been downloaded and whenever the download is unavailable. Order = the
     * order tried (a profile that worked last time is moved to the front at run time).
     *
     * 1. "visionos-web": exactly what yt-dlp sends for the visionOS client (the default of the most-used downloader).
     * 2. "visionos-app": exactly what NewPipe's extractor sends for it.
     * 3. "ios-producer": exactly what yt-dlp sends for it; the only one of these that serves "made for kids" videos.
     */
    val DEFAULTS: List<ClientProfile> = listOf(
        ClientProfile(
            id = "visionos-web", clientName = "VISIONOS", clientVersion = "1.02", clientId = "101",
            userAgent = StreamHeaders.VISIONOS_UA, host = ClientProfile.Host.WWW,
            deviceMake = "Apple", deviceModel = "RealityDevice17,1", osName = "visionOS", osVersion = "26.5.23O471",
        ),
        ClientProfile(
            id = "visionos-app", clientName = "VISIONOS", clientVersion = "1.04", clientId = "101",
            userAgent = "com.google.visionos.youtube/1.04(RealityDevice17,1; U; CPU visionOS 26_6_0 like Mac OS X; US)",
            host = ClientProfile.Host.GAPIS,
            deviceMake = "Apple", deviceModel = "RealityDevice17,1", osName = "visionOS", osVersion = "26.6.0.23O770",
            clientScreen = "WATCH", platform = "MOBILE", appStyle = true,
        ),
        // YouTube does not serve "made for kids" videos to the visionOS client. yt-dlp uses this one for them: it needs
        // no token and no JavaScript, and only offers H.264/AAC, which is why it is tried after the visionOS ones.
        ClientProfile(
            id = "ios-producer", clientName = "IOS_PRODUCER", clientVersion = "0.147.945", clientId = "92",
            userAgent = "com.google.ios.youtubeproducer/0.147.945 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            host = ClientProfile.Host.WWW,
            deviceMake = "Apple", deviceModel = "iPhone16,2", osName = "iPhone", osVersion = "18.3.2.22D82",
        ),
    )

    private val NAME = Regex("^[A-Z][A-Z0-9_]{2,31}$")
    private val TOKEN = Regex("^[A-Za-z0-9._-]{1,48}$")
    private val ID = Regex("^[a-z0-9][a-z0-9_.-]{1,31}$")
    private const val MAX_PROFILES = 8
    const val SCHEMA = 1

    /**
     * Reads a downloaded profile list. Anything malformed is dropped (never trusted halfway), so a broken file can
     * only ever mean "use the built-in profiles". Returns an empty list for unusable input.
     */
    fun decode(text: String, json: Json = Json { ignoreUnknownKeys = true }): List<ClientProfile> = runCatching {
        val root = json.parseToJsonElement(text).jsonObject
        if (root["schema"]?.let { (it as? JsonPrimitive)?.intOrNull } != SCHEMA) return emptyList()
        val items = root["profiles"] as? JsonArray ?: return emptyList()
        items.mapNotNull { (it as? JsonObject)?.let(::decodeOne) }.distinctBy { it.id }.take(MAX_PROFILES)
    }.getOrDefault(emptyList())

    /** The day the list was last changed ("updated"), if the file says so. */
    fun dateOf(text: String): String? = runCatching {
        Json.parseToJsonElement(text).jsonObject.str("updated")?.takeIf { it.length in 8..20 }
    }.getOrNull()

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    private fun JsonObject.flag(key: String): Boolean = (this[key] as? JsonPrimitive)?.contentOrNull == "true"

    private fun decodeOne(o: JsonObject): ClientProfile? {
        val id = o.str("id")?.takeIf(ID::matches) ?: return null
        val name = o.str("clientName")?.takeIf(NAME::matches) ?: return null
        val version = o.str("clientVersion")?.takeIf(TOKEN::matches) ?: return null
        val clientId = o.str("clientId")?.takeIf { it.length in 1..4 && it.all(Char::isDigit) } ?: return null
        val ua = o.str("userAgent")?.takeIf { it.length in 8..300 && it.none { c -> c < ' ' || c == '\u007f' } } ?: return null
        val host = ClientProfile.Host.of(o.str("host")) ?: return null
        fun opt(key: String): String? = o.str(key)?.takeIf { it.isNotBlank() && it.length <= 48 && it.none { c -> c < ' ' } }
        return ClientProfile(
            id = id, clientName = name, clientVersion = version, clientId = clientId, userAgent = ua, host = host,
            deviceMake = opt("deviceMake"), deviceModel = opt("deviceModel"), osName = opt("osName"), osVersion = opt("osVersion"),
            clientScreen = opt("clientScreen"), platform = opt("platform"), appStyle = o.flag("appStyle"),
        )
    }

    /**
     * Downloaded profiles first (they are the newest), then any built-in profile the download did not replace, so a
     * downloaded list can add or correct profiles but never leave the app with none.
     */
    fun merge(downloaded: List<ClientProfile>, builtIn: List<ClientProfile> = DEFAULTS): List<ClientProfile> =
        (downloaded + builtIn).distinctBy { it.id }
}
