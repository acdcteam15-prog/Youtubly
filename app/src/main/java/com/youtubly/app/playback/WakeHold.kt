package com.youtubly.app.playback

import android.content.Context
import android.os.PowerManager

/**
 * Keeps the processor awake while the app fetches links with the screen off. ExoPlayer only holds its own wake lock
 * while it is playing or buffering, so between two videos, or while links are being replaced, the phone could fall
 * asleep in the middle and the music simply stopped. Always has a time limit.
 */
class WakeHold(context: Context, name: String) {
    private val lock = runCatching {
        context.getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Youtubly:$name")
            ?.apply { setReferenceCounted(false) }
    }.getOrNull()

    fun acquire(maxMs: Long) { runCatching { lock?.acquire(maxMs) } }
    fun release() { runCatching { if (lock?.isHeld == true) lock.release() } }
}
