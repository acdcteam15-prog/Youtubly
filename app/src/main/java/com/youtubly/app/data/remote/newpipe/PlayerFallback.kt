package com.youtubly.app.data.remote.newpipe

import com.youtubly.app.domain.model.AudioStreamOption
import com.youtubly.app.domain.model.StreamInfoResult
import com.youtubly.app.domain.model.Video
import com.youtubly.app.domain.model.VideoStreamOption
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Backup way to get a video's streams, used only when the built-in extractor fails.
 *
 * The extractor library is pinned to one version, and YouTube regularly changes things until a new
 * version ships (in December 2026 even the newest release answered "This video is not available" for
 * every video). This asks YouTube's player endpoint directly, the way its own Android VR and iOS apps
 * do, and tries each client in turn. Those clients return plain stream links that need no extra
 * decoding. It returns null when none of them gives a playable answer, so the caller keeps the
 * extractor's original error.
 */
@Singleton
class PlayerFallback @Inject constructor(
    private val http: OkHttpClient,
    private val json: Json,
) {
    private class Client(
        val name: String, val version: String, val headerId: String, val userAgent: String,
        val extra: Map<String, String>, val androidSdk: Int? = null,
    )

    private val clients = listOf(
        Client(
            name = "ANDROID_VR", version = "1.62.27", headerId = "28",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            extra = mapOf("deviceMake" to "Oculus", "deviceModel" to "Quest 3", "osName" to "Android", "osVersion" to "12L"),
            androidSdk = 32,
        ),
        Client(
            name = "IOS", version = "20.10.4", headerId = "5",
            userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            extra = mapOf("deviceMake" to "Apple", "deviceModel" to "iPhone16,2", "osName" to "iPhone", "osVersion" to "18.3.2.22D82"),
        ),
    )

    fun fetch(videoUrl: String): StreamInfoResult? {
        val id = videoId(videoUrl) ?: return null
        for (c in clients) {
            val result = runCatching { fetchWith(c, id) }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    private fun fetchWith(c: Client, id: String): StreamInfoResult? {
        val body = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", c.name)
                    put("clientVersion", c.version)
                    c.extra.forEach { (k, v) -> put(k, v) }
                    c.androidSdk?.let { put("androidSdkVersion", it) }
                    put("hl", "en")
                    put("gl", "US")
                }
            }
            put("videoId", id)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }.toString()

        val request = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .header("User-Agent", c.userAgent)
            .header("X-YouTube-Client-Name", c.headerId)
            .header("X-YouTube-Client-Version", c.version)
            .header("Origin", "https://www.youtube.com")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        val text = http.newCall(request).execute().use { if (it.isSuccessful) it.body?.string() else null } ?: return null
        val root = json.parseToJsonElement(text).jsonObject
        if (root["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.content != "OK") return null
        val streaming = root["streamingData"]?.jsonObject ?: return null
        val details = root["videoDetails"]?.jsonObject ?: return null

        val videoStreams = mutableListOf<VideoStreamOption>()
        val audioStreams = mutableListOf<AudioStreamOption>()
        fun add(formats: JsonArray?, adaptive: Boolean) {
            formats.orEmpty().forEach { el ->
                val f = el.jsonObject
                val url = f["url"]?.jsonPrimitive?.content ?: return@forEach   // ciphered links are not usable here
                val mime = f["mimeType"]?.jsonPrimitive?.content ?: return@forEach
                val codec = Regex("codecs=\"([^\"]+)\"").find(mime)?.groupValues?.get(1)?.substringBefore(',')?.trim()
                if (mime.startsWith("audio/")) {
                    audioStreams += AudioStreamOption(
                        url = url,
                        averageBitrate = ((f["averageBitrate"] ?: f["bitrate"])?.jsonPrimitive?.intOrNull ?: 0) / 1000,
                        format = if (mime.startsWith("audio/mp4")) "M4A" else "WEBMA",
                        isOriginal = f["audioTrack"]?.jsonObject?.get("audioIsDefault")?.jsonPrimitive?.content != "false",
                        languageTag = f["audioTrack"]?.jsonObject?.get("id")?.jsonPrimitive?.content?.substringBefore('.'),
                    )
                } else if (mime.startsWith("video/")) {
                    val h = f["height"]?.jsonPrimitive?.intOrNull ?: 0
                    val fps = f["fps"]?.jsonPrimitive?.intOrNull ?: 30
                    videoStreams += VideoStreamOption(
                        url = url,
                        resolution = if (fps > 30) "${h}p$fps" else "${h}p",
                        format = if (mime.startsWith("video/mp4")) "MPEG_4" else "WEBM",
                        isVideoOnly = adaptive,
                        codec = codec,
                    )
                }
            }
        }
        add(streaming["formats"] as? JsonArray, adaptive = false)
        add(streaming["adaptiveFormats"] as? JsonArray, adaptive = true)

        val hls = streaming["hlsManifestUrl"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        if (videoStreams.isEmpty() && audioStreams.isEmpty() && hls == null) return null

        val thumbs = details["thumbnail"]?.jsonObject?.get("thumbnails") as? JsonArray
        val video = Video(
            id = id,
            url = "https://www.youtube.com/watch?v=$id",
            title = details["title"]?.jsonPrimitive?.content ?: "",
            uploaderName = details["author"]?.jsonPrimitive?.content ?: "",
            uploaderUrl = details["channelId"]?.jsonPrimitive?.content?.let { "https://www.youtube.com/channel/$it" },
            thumbnailUrl = thumbs?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.content,
            duration = details["lengthSeconds"]?.jsonPrimitive?.longOrNull ?: 0L,
            viewCount = details["viewCount"]?.jsonPrimitive?.longOrNull ?: 0L,
            uploadDate = null,
            isLive = details["isLiveContent"]?.jsonPrimitive?.content == "true" && hls != null,
        )
        return StreamInfoResult(
            video = video,
            description = details["shortDescription"]?.jsonPrimitive?.content,
            hlsUrl = hls,
            dashUrl = null,
            videoStreams = videoStreams,
            audioStreams = audioStreams,
            relatedVideos = emptyList(),
            likeCount = null,
        )
    }

    private fun JsonArray?.orEmpty(): List<JsonElement> = this?.toList() ?: emptyList()

    companion object {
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
