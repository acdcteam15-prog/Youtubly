package com.youtubly.app.data.remote.newpipe

import com.youtubly.app.domain.model.StreamInfoResult
import com.youtubly.app.domain.model.describeLinks
import com.youtubly.app.domain.model.hasPlayableLinks
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Asks YouTube's player endpoint for a video's stream links the way one of YouTube's own apps does, for each
 * [ClientProfile] in turn, and only accepts links that really are served.
 *
 * That last part is what the extractor library can't give: YouTube now often answers a player request happily and
 * then refuses the video links themselves (HTTP 403), which used to show up as an endless "Reconnecting". Here
 * every candidate is checked with a tiny range request before it is handed to the player, and a profile whose links
 * are refused is simply skipped.
 *
 * Plain JVM (OkHttp + kotlinx.serialization): runs in unit tests and in the daily live check of the build workflow.
 */
class NativePlayerClient(
    private val http: OkHttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    class Resolution(val info: StreamInfoResult?, val profile: ClientProfile?, val problems: List<String>)

    private val visitorCache = ConcurrentHashMap<String, Pair<String, Long>>()
    /** The shared client's timeouts are long (60 s reads); a dead connection must not hold up the next profile. */
    private val apiHttp: OkHttpClient by lazy { http.newBuilder().callTimeout(15, TimeUnit.SECONDS).build() }
    private val probeHttp: OkHttpClient by lazy {
        http.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /** Tries [profiles] in order (skipping ids in [skip]) and returns the first whose links are verified. */
    fun resolve(videoId: String, profiles: List<ClientProfile>, skip: Set<String> = emptySet(), verify: Boolean = true): Resolution {
        val problems = mutableListOf<String>()
        for (profile in profiles) {
            if (profile.id in skip) continue
            val outcome = try {
                attempt(profile, videoId, verify)
            } catch (e: InterruptedException) {
                throw e
            } catch (e: Exception) {
                problems += "${profile.id}: ${e.javaClass.simpleName}: ${e.message?.take(120)}"
                continue
            }
            when (outcome) {
                is Attempt.Good -> return Resolution(outcome.info, profile, problems)
                is Attempt.Bad -> problems += "${profile.id}: ${outcome.why}"
            }
        }
        return Resolution(null, null, problems)
    }

    private sealed interface Attempt {
        class Good(val info: StreamInfoResult) : Attempt
        class Bad(val why: String) : Attempt
    }

    private fun attempt(p: ClientProfile, videoId: String, verify: Boolean): Attempt {
        val visitor = visitorData(p)
        val answer = post(p, "player", visitor, videoId) { put("videoId", videoId); playerExtras(p, this) }
        return when (val parsed = PlayerResponseParser.parse(answer, videoId, p.id)) {
            is PlayerResponseParser.Outcome.Unplayable -> Attempt.Bad(parsed.toString())
            is PlayerResponseParser.Outcome.Playable -> if (!parsed.info.hasPlayableLinks()) {
                Attempt.Bad("answer had no usable links (${parsed.info.describeLinks()})")
            } else {
                val refusal = if (verify) probe(p, parsed.info) else null
                if (refusal == null) Attempt.Good(parsed.info) else Attempt.Bad(refusal)
            }
        }
    }

    private fun playerExtras(p: ClientProfile, b: JsonObjectBuilder) {
        if (p.appStyle) {
            b.put("cpn", randomNonce(16))
        } else {
            b.putJsonObject("playbackContext") {
                putJsonObject("contentPlaybackContext") { put("html5Preference", "HTML5_PREF_WANTS") }
            }
        }
        b.put("contentCheckOk", true)
        b.put("racyCheckOk", true)
    }

    // ------------------------------------------------------------------ requests

    private fun visitorData(p: ClientProfile): String? {
        visitorCache[p.id]?.let { (value, at) -> if (System.currentTimeMillis() - at < VISITOR_TTL_MS) return value }
        val value = runCatching {
            val answer = post(p, "visitor_id", null, null) { }
            (answer["responseContext"] as? JsonObject)?.get("visitorData")?.let { (it as? JsonPrimitive)?.content }
        }.getOrNull()?.takeIf { it.isNotBlank() }
        if (value != null) visitorCache[p.id] = value to System.currentTimeMillis()
        return value
    }

    private fun post(
        p: ClientProfile, endpoint: String, visitor: String?, videoId: String?,
        extra: JsonObjectBuilder.() -> Unit,
    ): JsonObject {
        val body = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", p.clientName)
                    put("clientVersion", p.clientVersion)
                    p.clientScreen?.let { put("clientScreen", it) }
                    p.platform?.let { put("platform", it) }
                    visitor?.let { put("visitorData", it) }
                    p.deviceMake?.let { put("deviceMake", it) }
                    p.deviceModel?.let { put("deviceModel", it) }
                    p.osName?.let { put("osName", it) }
                    p.osVersion?.let { put("osVersion", it) }
                    put("hl", "en")
                    put("gl", "US")
                    put("utcOffsetMinutes", 0)
                }
                putJsonObject("request") {
                    put("internalExperimentFlags", buildJsonArray { })
                    put("useSsl", true)
                }
                putJsonObject("user") { put("lockedSafetyMode", false) }
            }
            extra()
        }.toString()

        // The visitor id always comes from the website's host (that is where the extractor library asks too).
        val base = if (endpoint == "visitor_id") ClientProfile.Host.WWW.base else p.host.base
        var url = "$base$endpoint?prettyPrint=false"
        if (p.appStyle && endpoint == "player" && videoId != null) url += "&t=${randomNonce(12)}&id=$videoId"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", p.userAgent)
            .header("X-YouTube-Client-Name", p.clientId)
            .header("X-YouTube-Client-Version", p.clientVersion)
            .apply {
                if (!p.appStyle) header("Origin", "https://www.youtube.com")
                if (p.appStyle) header("X-Goog-Api-Format-Version", "2")
                visitor?.let { header("X-Goog-Visitor-Id", it) }
            }
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        apiHttp.newCall(request).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) error("HTTP ${r.code} from $endpoint")
            return json.parseToJsonElement(text).jsonObject
        }
    }

    // ------------------------------------------------------------------ verification

    /**
     * Fetches the first two bytes of the audio and of one video link (or the manifest of a live stream) with this
     * profile's user-agent. Returns null when YouTube serves them, otherwise a short reason.
     */
    private fun probe(p: ClientProfile, info: StreamInfoResult): String? {
        val targets = buildList {
            info.audioStreams.firstOrNull()?.let { add("audio" to it.url) }
            (info.videoStreams.firstOrNull { it.isVideoOnly && it.height in 144..720 } ?: info.videoStreams.firstOrNull())
                ?.let { add("video" to it.url) }
            if (isEmpty()) info.hlsUrl?.let { add("live manifest" to it) }
        }
        if (targets.isEmpty()) return "no links to check"
        for ((what, url) in targets) {
            val request = Request.Builder().url(url)
                .header("User-Agent", p.userAgent)
                .apply { if (what != "live manifest") header("Range", "bytes=0-1") }
                .build()
            val code = try {
                probeHttp.newCall(request).execute().use { it.code }
            } catch (e: InterruptedException) {
                throw e
            } catch (e: Exception) {
                return "$what link not reachable (${e.javaClass.simpleName})"
            }
            if (code != 200 && code != 206) return "$what link refused (HTTP $code)"
        }
        // A manifest that loads can still point at segments YouTube refuses (it asks for a proof-of-origin token
        // only there), so the first segment is fetched as well when the manifest is all there is.
        if (targets.size == 1 && targets[0].first == "live manifest") return probeManifestSegment(p, targets[0].second)
        return null
    }

    private fun probeManifestSegment(p: ClientProfile, manifestUrl: String): String? = try {
        fun get(url: String, range: Boolean): Pair<Int, String> {
            val req = Request.Builder().url(url).header("User-Agent", p.userAgent)
                .apply { if (range) header("Range", "bytes=0-1") }.build()
            return probeHttp.newCall(req).execute().use { it.code to (if (range) "" else it.body?.string().orEmpty()) }
        }
        fun firstUrl(text: String, base: String): String? = text.lineSequence().map { it.trim() }
            .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
            ?.let { runCatching { base.toHttpUrl().resolve(it)?.toString() }.getOrNull() }
        val master = get(manifestUrl, false)
        val variant = firstUrl(master.second, manifestUrl)
        val media = if (variant != null && master.second.contains("#EXT-X-STREAM-INF")) get(variant, false) else null
        val segment = if (media != null) firstUrl(media.second, variant!!) else variant
        if (segment == null) null else get(segment, true).first.let { if (it == 200 || it == 206) null else "live segment refused (HTTP $it)" }
    } catch (e: InterruptedException) {
        throw e
    } catch (e: Exception) {
        "live segment not reachable (${e.javaClass.simpleName})"
    }

    private fun randomNonce(length: Int): String = buildString(length) { repeat(length) { append(NONCE_ALPHABET[Random.nextInt(NONCE_ALPHABET.length)]) } }

    private companion object {
        const val VISITOR_TTL_MS = 6L * 60 * 60 * 1000
        const val NONCE_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    }
}
