package com.youtubly.app.data.remote.newpipe

import com.youtubly.app.domain.model.AudioStreamOption
import com.youtubly.app.domain.model.CaptionTrack
import com.youtubly.app.domain.model.StreamInfoResult
import com.youtubly.app.domain.model.Video
import com.youtubly.app.domain.model.VideoStreamOption
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Turns one YouTube player answer ("/youtubei/v1/player") into the app's [StreamInfoResult], or says why it can't.
 * No network and no Android types, so it is tested against recorded answers.
 */
object PlayerResponseParser {

    sealed interface Outcome {
        data class Playable(val info: StreamInfoResult) : Outcome
        /** [status] is YouTube's own word (UNPLAYABLE, LOGIN_REQUIRED…) or one of ours (WRONG_VIDEO, NO_LINKS…). */
        data class Unplayable(val status: String, val reason: String?) : Outcome {
            override fun toString() = if (reason.isNullOrBlank()) status else "$status: $reason"
        }
    }

    fun parse(root: JsonObject, videoId: String, source: String): Outcome {
        val playability = root.obj("playabilityStatus") ?: return Outcome.Unplayable("NO_ANSWER", "no playability status")
        val status = playability.str("status") ?: "UNKNOWN"
        if (!status.equals("OK", ignoreCase = true)) return Outcome.Unplayable(status, playability.str("reason"))

        val details = root.obj("videoDetails") ?: return Outcome.Unplayable("NO_ANSWER", "no video details")
        // YouTube sometimes answers with a different video than the one asked for; never play that.
        if (details.str("videoId") != videoId) return Outcome.Unplayable("WRONG_VIDEO", "answer was for ${details.str("videoId")}")

        val streaming = root.obj("streamingData") ?: return Outcome.Unplayable("NO_LINKS", "no streaming data")

        val videoStreams = mutableListOf<VideoStreamOption>()
        val audioStreams = mutableListOf<AudioStreamOption>()
        fun add(formats: JsonArray?, adaptive: Boolean) {
            formats?.forEach { el ->
                val f = el as? JsonObject ?: return@forEach
                // Ciphered links (signatureCipher, no plain url) can't be played without the JavaScript player.
                val url = f.str("url")?.takeIf { it.startsWith("https://") } ?: return@forEach
                val mime = f.str("mimeType") ?: return@forEach
                // "DRC" audio is a second, compressed-loudness copy of the same track.
                if (f.bool("isDrc") == true) return@forEach
                val codec = CODEC.find(mime)?.groupValues?.get(1)?.substringBefore(',')?.trim()
                if (mime.startsWith("audio/")) {
                    val track = f.obj("audioTrack")
                    audioStreams += AudioStreamOption(
                        url = url,
                        averageBitrate = ((f.int("averageBitrate") ?: f.int("bitrate")) ?: 0) / 1000,
                        format = if (mime.startsWith("audio/mp4")) "M4A" else "WEBMA",
                        isOriginal = track?.bool("audioIsDefault") != false,
                        languageTag = track?.str("id")?.substringBefore('.'),
                    )
                } else if (mime.startsWith("video/")) {
                    val h = f.int("height") ?: 0
                    val fps = f.int("fps") ?: 30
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

        val hls = streaming.str("hlsManifestUrl")?.takeIf { it.isNotBlank() }
        if (videoStreams.isEmpty() && audioStreams.isEmpty() && hls == null) {
            // The answer only carries links of the kind that need YouTube's newer "SABR" protocol or a cipher.
            return Outcome.Unplayable("NO_LINKS", "the answer has no directly playable links")
        }

        val thumbs = details.obj("thumbnail")?.get("thumbnails") as? JsonArray
        val isLive = details.bool("isLive") == true || (details.bool("isLiveContent") == true && hls != null)
        val video = Video(
            id = videoId,
            url = "https://www.youtube.com/watch?v=$videoId",
            title = details.str("title").orEmpty(),
            uploaderName = details.str("author").orEmpty(),
            uploaderUrl = details.str("channelId")?.let { "https://www.youtube.com/channel/$it" },
            thumbnailUrl = (thumbs?.lastOrNull() as? JsonObject)?.str("url"),
            duration = details.long("lengthSeconds") ?: 0L,
            viewCount = details.long("viewCount") ?: 0L,
            uploadDate = null,
            isLive = isLive,
        )
        return Outcome.Playable(
            StreamInfoResult(
                video = video,
                description = details.str("shortDescription"),
                hlsUrl = hls,
                dashUrl = null,
                videoStreams = videoStreams,
                audioStreams = audioStreams,
                relatedVideos = emptyList(),
                likeCount = null,
                captions = parseCaptions(root),
                sourceClient = source,
            )
        )
    }

    private fun parseCaptions(root: JsonObject): List<CaptionTrack> {
        val tracks = root.obj("captions")?.obj("playerCaptionsTracklistRenderer")?.get("captionTracks") as? JsonArray ?: return emptyList()
        return tracks.mapNotNull { el ->
            val t = el as? JsonObject ?: return@mapNotNull null
            val base = t.str("baseUrl")?.takeIf { it.startsWith("https://") } ?: return@mapNotNull null
            val lang = t.str("languageCode") ?: return@mapNotNull null
            val auto = t.str("kind") == "asr"
            val name = t.obj("name")?.let { n -> n.str("simpleText") ?: ((n["runs"] as? JsonArray)?.firstOrNull() as? JsonObject)?.str("text") } ?: lang
            CaptionTrack(
                url = if ("fmt=" in base) base else "$base&fmt=vtt",
                languageTag = lang,
                label = name + if (auto && !name.contains("auto", ignoreCase = true)) " (auto)" else "",
                autoGenerated = auto,
            )
        }.distinctBy { it.label }.sortedWith(compareBy({ it.autoGenerated }, { it.label }))
    }

    private val CODEC = Regex("codecs=\"([^\"]+)\"")

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.prim(key: String): JsonPrimitive? = this[key] as? JsonPrimitive
    private fun JsonObject.str(key: String): String? = prim(key)?.takeIf { it.isString }?.contentOrNull
    private fun JsonObject.bool(key: String): Boolean? = prim(key)?.let { it.booleanOrNull ?: it.contentOrNull?.toBooleanStrictOrNull() }
    private fun JsonObject.int(key: String): Int? = prim(key)?.let { it.intOrNull ?: it.contentOrNull?.toIntOrNull() }
    private fun JsonObject.long(key: String): Long? = prim(key)?.let { it.longOrNull ?: it.contentOrNull?.toLongOrNull() }
}
