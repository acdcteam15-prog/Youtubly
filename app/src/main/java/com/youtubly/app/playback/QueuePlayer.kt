package com.youtubly.app.playback

import android.content.Context
import com.youtubly.app.core.ConnectivityObserver
import com.youtubly.app.core.ExtractorHealth
import com.youtubly.app.data.local.datastore.UserPreferences
import com.youtubly.app.domain.model.StreamInfoResult
import com.youtubly.app.domain.model.Video
import com.youtubly.app.domain.repository.VideoRepository
import com.youtubly.app.domain.usecase.GetStreamInfoUseCase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Plays through [PlayerController.queue]. This is the only place that advances the queue, so
 * it works the same whether the full player is open, minimised to the floating player,
 * in system PiP, or playing in the background with the screen off.
 *
 * It loads the next stream and hands it to the singleton player. An open player screen sees
 * [PlayerController.nowPlayingId] change and re-attaches to what's already playing (no restart).
 *
 * The next video's links are fetched shortly before the current one ends, so there is no gap, and a lost connection
 * makes the queue wait instead of skipping through every item.
 */
@Singleton
class QueuePlayer @Inject constructor(
    @ApplicationContext context: Context,
    private val controller: PlayerController,
    private val getStreamInfo: GetStreamInfoUseCase,
    private val videoRepository: VideoRepository,
    private val userPreferences: UserPreferences,
    private val connectivity: ConnectivityObserver,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val wake = WakeHold(context, "queue")
    private var job: Job? = null
    /** Videos in a row that could not be played. */
    private var failuresInRow = 0
    /** Only the newest load may release the wake lock: a cancelled one finishes after its successor has started. */
    private var generation = 0

    private class Prefetched(val info: StreamInfoResult, val atMs: Long)
    private var prefetched: Prefetched? = null

    private val autoplay = userPreferences.autoplayNext.stateIn(scope, SharingStarted.Eagerly, true)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** Short status lines ("Couldn't play X — skipped") for the player to toast. */
    val messages: SharedFlow<String> = _messages

    init {
        // Next / previous on the notification, watch, headset and car move through the playlist.
        controller.queueNavigator = object : QueueNavigator {
            override fun hasNext() = controller.queue.value?.hasNext == true
            override fun hasPrevious() = controller.queue.value?.hasPrevious == true
            override fun next() = skip(+1)
            override fun previous() = skip(-1)
        }
        scope.launch {
            controller.playbackEnded.collect {
                // Only streamed videos that belong to the queue (downloads clear it).
                val q = controller.queue.value ?: return@collect
                if (q.current?.id != controller.currentVideoId) return@collect
                failuresInRow = 0
                // Autoplay off: stop at the end of this video. Next/previous still work by hand.
                if (!userPreferences.autoplayNext.first()) return@collect
                skip(+1)
            }
        }
        scope.launch {
            controller.queue.collectLatest { q ->
                val next = q?.items?.getOrNull(q.index + 1) ?: return@collectLatest
                while (true) {
                    delay(5_000)
                    if (freshPrefetch(next.id) != null) continue
                    val p = controller.player
                    val left = p.duration - p.currentPosition
                    if (!autoplay.value || !p.isPlaying || p.duration <= 0 || left > PREFETCH_BEFORE_END_MS) continue
                    val info = getStreamInfo(next.url).getOrNull()
                    if (info != null) prefetched = Prefetched(info, System.currentTimeMillis()) else delay(10_000)
                }
            }
        }
    }

    private fun freshPrefetch(id: String): StreamInfoResult? =
        prefetched?.takeIf { it.info.video.id == id && System.currentTimeMillis() - it.atMs < PREFETCH_VALID_MS }?.info

    /** +1 = next, -1 = previous. No-op at either end. */
    fun skip(direction: Int) {
        val next = (if (direction > 0) controller.queueNext() else controller.queuePrevious()) ?: return
        playItem(next, direction)
    }

    /** Jump straight to [index] in the current queue (tapping an item in the queue list). */
    fun jumpTo(index: Int) {
        val q = controller.queue.value ?: return
        if (index !in q.items.indices || index == q.index) return
        controller.setQueue(q.title, q.items, index)
        failuresInRow = 0
        playItem(q.items[index], if (index > q.index) 1 else -1)
    }

    /** The playing item could not be rescued. Moves on when there is a next one; false = nothing to move on to. */
    fun skipFailed(videoId: String): Boolean {
        val q = controller.queue.value ?: return false
        val current = q.current ?: return false
        if (current.id != videoId || !q.hasNext || !autoplay.value || failuresInRow >= MAX_FAILURES_IN_ROW) return false
        failAndSkip(current, +1)
        return true
    }

    private fun playItem(video: Video, direction: Int) {
        job?.cancel()
        val mine = ++generation
        job = scope.launch {
            wake.acquire(WAKE_LIMIT_MS)
            try {
                val info = freshPrefetch(video.id) ?: resolve(video)
                prefetched = null
                if (info == null) { failAndSkip(video, direction); return@launch }
                runCatching { controller.play(info, controller.currentOptions.copy(qualityHeight = null, caption = null, translateTo = null), 0L) }
                    .onSuccess { videoRepository.recordWatched(info.video) }
                    .onFailure { failAndSkip(video, direction) }
            } finally {
                if (mine == generation) wake.release()
            }
        }
    }

    /** Gets the links, waiting for the network and retrying; null = this video really can't be played. */
    private suspend fun resolve(video: Video): StreamInfoResult? {
        var tries = 0
        while (tries < MAX_TRIES) {
            val result = getStreamInfo(video.url)
            result.getOrNull()?.let { return it }
            if (!connectivity.isOnline.value) {
                _messages.tryEmit("Waiting for connection to play the next video")
                while (!connectivity.isOnline.value) {
                    withTimeoutOrNull(20_000) { connectivity.isOnline.first { it } }
                    if (controller.isOnline()) break
                }
                delay(1_000)
                // Counted only when the phone does have a network that Android merely can't confirm.
                if (!connectivity.isOnline.value) tries++
                continue
            }
            when (result.exceptionOrNull()?.let(ExtractorHealth::classify)) {
                ExtractorHealth.Kind.AGE_RESTRICTED, ExtractorHealth.Kind.REGION_BLOCKED -> return null
                else -> Unit
            }
            tries++
            if (tries < MAX_TRIES) delay(1_500L * tries)
        }
        return null
    }

    private fun failAndSkip(video: Video, direction: Int) {
        failuresInRow++
        if (failuresInRow > MAX_FAILURES_IN_ROW) {
            _messages.tryEmit("Several videos in a row couldn't be played, so the playlist stopped")
            failuresInRow = 0
            return
        }
        _messages.tryEmit("Couldn't play \"${video.title}\" — skipped")
        // Not from inside the job being replaced: playItem() cancels it.
        scope.launch { yield(); skip(direction) }
    }

    private companion object {
        const val MAX_TRIES = 3
        const val MAX_FAILURES_IN_ROW = 4
        const val PREFETCH_BEFORE_END_MS = 40_000L
        const val PREFETCH_VALID_MS = 20 * 60_000L
        const val WAKE_LIMIT_MS = 5 * 60_000L
    }
}
