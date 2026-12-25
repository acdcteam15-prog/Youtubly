package com.youtubly.app.data.remote.newpipe

import com.youtubly.app.core.StreamHealth
import com.youtubly.app.data.remote.innertube.InnertubeClient
import com.youtubly.app.data.remote.innertube.InnertubeParser
import com.youtubly.app.domain.model.AudioStreamOption
import com.youtubly.app.domain.model.CaptionTrack
import com.youtubly.app.domain.model.Chapter
import com.youtubly.app.domain.model.PreviewFrameSet
import com.youtubly.app.domain.model.StreamInfoResult
import com.youtubly.app.domain.model.Video
import com.youtubly.app.domain.model.VideoStreamOption
import com.youtubly.app.domain.model.describeLinks
import com.youtubly.app.domain.model.hasPlayableLinks
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.StreamingService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.put
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StreamExtractorService @Inject constructor(
    private val streamingService: StreamingService,
    private val fallback: PlayerFallback,
    private val innertube: InnertubeClient,
) {
    /** When the extractor library last failed in a way that looks like a broken library (0 = it is fine). */
    @Volatile private var extractorBrokenAtMs = 0L

    /**
     * Two independent ways to get a video's links, so one breaking never takes playback down:
     *  - the extractor library (it also gives chapters, seek previews and related videos), and
     *  - the app's own native client ([PlayerFallback]), which asks YouTube as its visionOS app does and checks that
     *    the links are really served before using them.
     * Normally the library goes first. After it has failed on an ordinary video, the native client goes first for
     * a while (no wasted round trip per video) and the library is tried again every few minutes, so a library
     * update that fixes it is picked up on its own. A source YouTube refused for this video is not asked again.
     */
    suspend fun extractStreamInfo(videoUrl: String): StreamInfoResult {
        // The network calls below block their thread and ignore cancellation, so a time limit set by the caller did
        // nothing until they returned. Running them on the side lets the caller leave on time; and two requests for the
        // same video (tapping it while the playlist prepares it) share one answer.
        val task = synchronized(running) {
            running[videoUrl]?.takeIf { it.isActive } ?: work.async { extract(videoUrl) }.also { running[videoUrl] = it }
        }
        try {
            return task.await()
        } finally {
            if (task.isCompleted) synchronized(running) { running.remove(videoUrl, task) }
        }
    }

    private val work = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = HashMap<String, Deferred<StreamInfoResult>>()

    /** The library's answer, or an error once it has taken too long: a hanging library must not block the native client. */
    private suspend fun libraryAnswer(videoUrl: String): StreamInfoResult {
        val call = work.async { extractPlayable(videoUrl) }
        return withTimeoutOrNull(LIBRARY_TIMEOUT_MS) { call.await() } ?: run {
            call.cancel()
            extractorBrokenAtMs = System.currentTimeMillis()
            throw java.io.IOException("The extractor took too long")
        }
    }

    private suspend fun extract(videoUrl: String): StreamInfoResult {
        val id = PlayerFallback.videoId(videoUrl)
        val refused = id?.let { StreamHealth.refusedSources(it) }.orEmpty()
        val libraryAllowed = StreamHealth.EXTRACTOR !in refused
        val nativeFirst = !libraryAllowed ||
            (extractorBrokenAtMs != 0L && System.currentTimeMillis() - extractorBrokenAtMs < LIBRARY_RETRY_MS)

        var libraryError: Exception? = null
        if (!nativeFirst) {
            try {
                return libraryAnswer(videoUrl)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException || e is InterruptedException) throw e
                libraryError = e
                if (looksLikeBrokenLibrary(e)) extractorBrokenAtMs = System.currentTimeMillis()
            }
        }

        val own = try {
            fallback.fetch(videoUrl, skip = refused)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        }
        if (own != null) return withRelated(own)

        if (libraryAllowed && libraryError == null) {
            // Native client came first and had nothing: the library gets its turn (and gives its own error).
            try {
                return libraryAnswer(videoUrl)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException || e is InterruptedException) throw e
                libraryError = e
            }
        }
        throw libraryError ?: IllegalStateException("YouTube did not give any playable link for this video")
    }

    /** Ordinary "this video can't be played" answers (private, age limit, country…) don't mean the library is broken. */
    private fun looksLikeBrokenLibrary(e: Exception): Boolean = when {
        e is java.io.IOException -> false
        e is ContentNotAvailableException -> e.javaClass == ContentNotAvailableException::class.java
        else -> e is ExtractionException
    }

    /** Related videos for a result that came without any, from YouTube's own watch-page data. Best effort. */
    private suspend fun withRelated(info: StreamInfoResult): StreamInfoResult {
        if (info.relatedVideos.isNotEmpty()) return info
        val related = try {
            kotlinx.coroutines.withTimeoutOrNull(RELATED_TIMEOUT_MS) {
                InnertubeParser.parseFeed(innertube.post("next", allowAnonymous = true) { put("videoId", info.video.id) }).videos
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        }.orEmpty().filter { it.id != info.video.id }.take(MAX_RELATED)
        return if (related.isEmpty()) info else info.copy(relatedVideos = related)
    }

    /** The library's answer, but only when it holds links the player can use; otherwise it counts as a failure. */
    private fun extractPlayable(videoUrl: String): StreamInfoResult {
        val info = extractWithNewPipe(videoUrl)
        if (!info.hasPlayableLinks()) {
            extractorBrokenAtMs = System.currentTimeMillis()
            throw IllegalStateException("The extractor gave no usable links (${info.describeLinks()})")
        }
        extractorBrokenAtMs = 0L
        return info
    }

    private fun extractWithNewPipe(videoUrl: String): StreamInfoResult {
        val info = StreamInfo.getInfo(streamingService, videoUrl)

        val video = Video(
            id = info.id,
            url = info.url,
            title = info.name,
            uploaderName = info.uploaderName ?: "",
            uploaderUrl = info.uploaderUrl,
            thumbnailUrl = info.thumbnails.maxByOrNull { it.height }?.url,
            duration = info.duration,
            viewCount = info.viewCount,
            uploadDate = info.textualUploadDate,
            isLive = info.streamType == StreamType.LIVE_STREAM || info.streamType == StreamType.AUDIO_LIVE_STREAM
        )

        val videoStreams = (info.videoStreams + info.videoOnlyStreams).map {
            VideoStreamOption(
                url = it.content,
                resolution = it.getResolution(),
                format = it.format?.name ?: "unknown",
                isVideoOnly = it.isVideoOnly(),
                codec = it.codec
            )
        }

        val audioStreams = info.audioStreams.map {
            AudioStreamOption(
                url = it.content,
                averageBitrate = it.averageBitrate,
                format = it.format?.name ?: "unknown",
                // Videos with auto-dubs list one track per language. ORIGINAL = the uploader's own
                // audio; null = YouTube didn't label it (single-track videos) → treat as original.
                isOriginal = it.audioTrackType == null || it.audioTrackType == AudioTrackType.ORIGINAL,
                languageTag = it.audioLocale?.toLanguageTag()
            )
        }

        return StreamInfoResult(
            video = video,
            description = info.description?.content,
            hlsUrl = info.hlsUrl?.takeIf { it.isNotBlank() },
            dashUrl = info.dashMpdUrl?.takeIf { it.isNotBlank() },
            videoStreams = videoStreams,
            audioStreams = audioStreams,
            relatedVideos = info.relatedItems.filterIsInstance<StreamInfoItem>().toVideosWithoutShorts(),
            likeCount = info.likeCount.takeIf { it >= 0 },
            captions = info.subtitles
                .filter { it.format == MediaFormat.VTT }
                .map {
                    CaptionTrack(
                        url = it.content,
                        languageTag = it.languageTag,
                        label = it.displayLanguageName + if (it.isAutoGenerated) " (auto)" else "",
                        autoGenerated = it.isAutoGenerated
                    )
                }
                .distinctBy { it.label }
                .sortedWith(compareBy({ it.autoGenerated }, { it.label })),
            chapters = info.streamSegments.map { Chapter(it.title, it.startTimeSeconds, it.previewUrl?.takeIf { u -> u.isNotBlank() }) },
            sourceClient = StreamHealth.EXTRACTOR,
            previewFrames = runCatching {
                PreviewFrameSet.best(
                    info.previewFrames.orEmpty().map {
                        PreviewFrameSet(
                            urls = it.urls,
                            frameWidth = it.frameWidth,
                            frameHeight = it.frameHeight,
                            totalCount = it.totalCount,
                            durationPerFrameMs = it.durationPerFrame,
                            columns = it.framesPerPageX,
                            rows = it.framesPerPageY
                        )
                    }
                )
            }.getOrNull()
        )
    }

    private companion object {
        /** After the library failed, how long the native client goes first before the library is tried again. */
        const val LIBRARY_RETRY_MS = 20L * 60 * 1000
        const val LIBRARY_TIMEOUT_MS = 20_000L
        const val RELATED_TIMEOUT_MS = 6_000L
        const val MAX_RELATED = 30
    }
}
