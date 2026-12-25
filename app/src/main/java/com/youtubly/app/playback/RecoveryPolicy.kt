package com.youtubly.app.playback

/**
 * Decides what to do each time a streamed video's links stop working. Plain Kotlin, no Android types, so the whole
 * ladder is covered by unit tests.
 *
 * The first failure of a video that was playing is nearly always links that expired (they live a few hours) or a
 * network change, so fresh links from the same source are enough. After that the source itself is suspect: another
 * one is asked, with growing pauses, and half-way the engine's client list is downloaded again and every source gets
 * a second chance. The ladder has an end, so a video YouTube really refuses can never loop forever.
 */
class RecoveryPolicy(private val now: () -> Long = System::currentTimeMillis) {

    sealed interface Step {
        val delayMs: Long
        /** Fresh links, same source. */
        data class Refresh(override val delayMs: Long) : Step
        /** Mark the current source as refused for this video and ask another one. */
        data class SwitchSource(override val delayMs: Long) : Step
        /** Update the engine's client list, forget what was refused, and start again. */
        data class RenewEngine(override val delayMs: Long) : Step
        data object GiveUp : Step { override val delayMs = 0L }
    }

    private var attempt = 0
    private val refreshes = ArrayDeque<Long>()

    /** @param played the links that just failed had been playing. */
    fun next(played: Boolean): Step {
        attempt++
        if (attempt == 1 && played) {
            val t = now()
            while (refreshes.isNotEmpty() && t - refreshes.first() > REFRESH_WINDOW_MS) refreshes.removeFirst()
            refreshes.addLast(t)
            // A source that is cut off again and again (YouTube stops some after a minute) is not worth a third refresh.
            if (refreshes.size <= MAX_REFRESHES) return Step.Refresh(0)
        }
        if (attempt == 1) attempt = 2
        val step = LADDER.getOrNull(attempt - 2)
        if (step == null) { reset(); return Step.GiveUp }
        return step
    }

    /** Playback has been fine for a while: the next problem starts from the first step again. */
    fun onHealthy() { attempt = 0 }

    /** Another video, or the user pressed play again after everything failed. */
    fun reset() { attempt = 0; refreshes.clear() }

    companion object {
        /** Uninterrupted playback after which a video counts as healthy again. */
        const val HEALTHY_AFTER_MS = 45_000L
        const val REFRESH_WINDOW_MS = 10 * 60_000L
        const val MAX_REFRESHES = 2

        private val LADDER = listOf(
            Step.SwitchSource(0),
            Step.SwitchSource(1_500),
            Step.SwitchSource(3_000),
            Step.RenewEngine(5_000),
            Step.SwitchSource(10_000),
            Step.SwitchSource(20_000),
        )
    }
}

/** Pauses between attempts to reconnect the same links after a dropped connection. */
object ReconnectBackoff {
    private val DELAYS = longArrayOf(1_000, 2_000, 4_000, 8_000)
    /** Null = the network works but this server keeps failing: get fresh links instead. */
    fun delayFor(attempt: Int): Long? = DELAYS.getOrNull(attempt)
}
