package com.youtubly.app.playback

import android.content.Context
import android.util.Log
import com.youtubly.app.core.ConnectivityObserver
import com.youtubly.app.core.ErrorLog
import com.youtubly.app.core.ExtractorHealth
import com.youtubly.app.core.StreamHealth
import com.youtubly.app.data.remote.newpipe.ClientProfileStore
import com.youtubly.app.domain.model.StreamInfoResult
import com.youtubly.app.domain.usecase.GetStreamInfoUseCase
import com.youtubly.app.update.UpdateCheckWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps a streamed video playing when its links stop working: fetches fresh ones, moves to another source, renews the
 * engine's client list, waits for the network, and puts the video back at the same second.
 *
 * It belongs to the app, not to the player screen. This used to live in the screen's view model, so with the app
 * swiped away (only the background service left) nobody was listening and playback ended at the first expired link.
 * [PlaybackService] and MainActivity both inject it, so it exists whenever something can play.
 */
@Singleton
class PlaybackKeeper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val controller: PlayerController,
    private val getStreamInfo: GetStreamInfoUseCase,
    private val profiles: ClientProfileStore,
    private val connectivity: ConnectivityObserver,
    private val queuePlayer: QueuePlayer,
) {
    sealed interface Event {
        val videoId: String
        /** Playing again; [info] holds the links now in use. */
        data class Recovered(override val videoId: String, val info: StreamInfoResult, val message: String) : Event
        /** Everything was tried. */
        data class Failed(override val videoId: String, val message: String) : Event
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val policy = RecoveryPolicy()
    private val wake = WakeHold(context, "recovery")
    private var job: Job? = null
    private var videoId: String? = null
    /** Only the newest rescue may clear the label and wake lock: a cancelled one finishes after its successor started. */
    private var generation = 0

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 4)
    val events: SharedFlow<Event> = _events

    private val _working = MutableStateFlow<String?>(null)
    /** What the engine is doing right now, for the label over the video. Null = nothing to report. */
    val status: StateFlow<String?> = combine(_working, controller.waitingForNetwork) { working, waiting ->
        working ?: if (waiting) "Waiting for connection…" else null
    }.stateIn(scope, SharingStarted.Eagerly, null)

    init {
        scope.launch { controller.streamFailed.collect(::onFailure) }
        scope.launch { controller.healthy.collect { policy.onHealthy() } }
        // Another video was opened (or playback was closed): stop working on the old one.
        scope.launch { controller.nowPlayingId.collect { id -> if (id != videoId) job?.cancel() } }
    }

    private fun onFailure(failure: StreamFailure) {
        // A rescue is already under way; it ends by loading new links, so this failure of the old ones changes nothing.
        if (job?.isActive == true && failure.videoId == videoId) return
        if (failure.videoId != videoId) { policy.reset(); videoId = failure.videoId }
        job?.cancel()
        job = scope.launch { rescue(failure) }
    }

    private suspend fun rescue(failure: StreamFailure) {
        val mine = ++generation
        val id = failure.videoId
        var played = failure.played
        var lastProblem = failure.reason
        wake.acquire(WAKE_LIMIT_MS)
        try {
            while (true) {
                val old = controller.loadedInfo?.takeIf { it.video.id == id } ?: return
                val step = policy.next(played)
                Log.w(TAG, "$id: $step after '$lastProblem' (source ${old.sourceClient})")
                when (step) {
                    is RecoveryPolicy.Step.GiveUp -> { giveUp(id, lastProblem); return }
                    is RecoveryPolicy.Step.Refresh -> _working.value = "Reconnecting…"
                    is RecoveryPolicy.Step.SwitchSource -> {
                        _working.value = "Trying another source…"
                        old.sourceClient?.let { StreamHealth.markRefused(id, it) }
                    }
                    is RecoveryPolicy.Step.RenewEngine -> _working.value = "Updating the playback engine…"
                }
                delay(step.delayMs)
                awaitNetwork()
                if (step is RecoveryPolicy.Step.RenewEngine) {
                    profiles.refreshNow()
                    StreamHealth.clear(id)
                }

                val result = withTimeoutOrNull(RESOLVE_TIMEOUT_MS) { getStreamInfo(old.video.url) }
                if (controller.loadedInfo?.video?.id != id) return
                played = false
                val fresh = result?.getOrNull()
                if (fresh == null) {
                    val error = result?.exceptionOrNull()
                    lastProblem = error?.message ?: "no answer in time"
                    val kind = error?.let(ExtractorHealth::classify)
                    if (kind == ExtractorHealth.Kind.AGE_RESTRICTED || kind == ExtractorHealth.Kind.REGION_BLOCKED) {
                        policy.reset(); giveUp(id, lastProblem); return
                    }
                    continue
                }
                val loaded = controller.resumeWith(fresh)
                if (loaded == null) { lastProblem = "the new links could not be opened"; continue }
                val message = if (step is RecoveryPolicy.Step.Refresh) "Reconnected" else "Switched to another source"
                _events.tryEmit(Event.Recovered(id, loaded, message))
                return
            }
        } finally {
            if (mine == generation) { _working.value = null; wake.release() }
        }
    }

    /** Waits until there is a connection. A network Android can't "validate" is tried anyway after a while. */
    private suspend fun awaitNetwork() {
        while (!connectivity.isOnline.value) {
            _working.value = "Waiting for connection…"
            withTimeoutOrNull(NETWORK_RECHECK_MS) { connectivity.isOnline.first { it } }
            if (controller.isOnline()) return
        }
    }

    private fun giveUp(id: String, problem: String) {
        ErrorLog.record("Player source", IllegalStateException("Gave up on $id: $problem"))
        // YouTube changed something the current build can't handle: look for a newer one straight away.
        UpdateCheckWorker.runNow(context)
        if (queuePlayer.skipFailed(id)) return
        controller.player.pause()
        _events.tryEmit(Event.Failed(id, FAILED_MESSAGE))
    }

    private companion object {
        const val TAG = "YoutublyKeeper"
        const val RESOLVE_TIMEOUT_MS = 60_000L
        const val NETWORK_RECHECK_MS = 20_000L
        const val WAKE_LIMIT_MS = 10 * 60_000L
        const val FAILED_MESSAGE =
            "YouTube refused this video on every source, even after updating the engine.\n" +
                "Youtubly is checking for a newer version now. Try again in a few minutes."
    }
}
