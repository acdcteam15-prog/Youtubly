package com.youtubly.app.playback

import com.youtubly.app.playback.RecoveryPolicy.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryPolicyTest {
    private var clock = 0L
    private val policy = RecoveryPolicy { clock }

    @Test fun `links that expired while playing are simply renewed`() {
        assertEquals(Step.Refresh(0), policy.next(played = true))
    }

    @Test fun `links refused before anything played go straight to another source`() {
        assertEquals(Step.SwitchSource(0), policy.next(played = false))
    }

    @Test fun `a failed renewal is followed by another source`() {
        policy.next(played = true)
        assertTrue(policy.next(played = false) is Step.SwitchSource)
    }

    @Test fun `every ladder ends, renews the engine once, and waits longer and longer`() {
        val steps = generateSequence { policy.next(played = false) }.take(50).toList()
        val end = steps.indexOf(Step.GiveUp)
        assertTrue("must give up", end in 3..12)
        val ladder = steps.take(end)
        assertEquals(1, ladder.count { it is Step.RenewEngine })
        assertEquals(ladder.map { it.delayMs }.sorted(), ladder.map { it.delayMs })
        // Something is still tried after the engine was renewed.
        assertTrue(ladder.indexOfFirst { it is Step.RenewEngine } < ladder.lastIndex)
    }

    @Test fun `after giving up, pressing play starts from the beginning`() {
        while (policy.next(played = false) != Step.GiveUp) Unit
        assertEquals(Step.SwitchSource(0), policy.next(played = false))
    }

    @Test fun `hours of playback only ever need renewals`() {
        repeat(20) {
            assertEquals(Step.Refresh(0), policy.next(played = true))
            policy.onHealthy()
            clock += 5 * 3600_000L
        }
    }

    @Test fun `a source that keeps cutting off is replaced`() {
        repeat(RecoveryPolicy.MAX_REFRESHES) {
            assertEquals(Step.Refresh(0), policy.next(played = true))
            policy.onHealthy()
            clock += 60_000L
        }
        assertTrue(policy.next(played = true) is Step.SwitchSource)
    }

    @Test fun `reconnecting waits longer each time and then asks for fresh links`() {
        val waits = generateSequence(0) { it + 1 }.map(ReconnectBackoff::delayFor).takeWhile { it != null }.map { it!! }.toList()
        assertEquals(waits.sorted(), waits)
        assertTrue(waits.sum() < 30_000)
        assertNull(ReconnectBackoff.delayFor(waits.size))
    }
}
