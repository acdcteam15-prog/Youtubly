package com.youtubly.app.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StreamHeadersTest {
    private val libraryAgents = mutableMapOf<String, String>()

    @Before fun setUp() {
        StreamHeaders.visionOsUserAgent = null
        StreamHeaders.resetNative()
        StreamHeaders.extractorUserAgent = { libraryAgents[it] }
        StreamHealth.clearAll()
    }

    @After fun tearDown() { StreamHeaders.visionOsUserAgent = null; StreamHeaders.resetNative(); StreamHealth.clearAll() }

    @Test fun clientIsReadFromTheLink() {
        assertEquals("VISIONOS", StreamHeaders.clientOf("https://rr1.googlevideo.com/videoplayback?id=1&c=VISIONOS&itag=18"))
        assertEquals("IOS", StreamHeaders.clientOf("https://manifest.googlevideo.com/api/manifest/hls_playlist/c/IOS/id/1"))
        assertEquals(null, StreamHeaders.clientOf("https://rr1.googlevideo.com/videoplayback?id=1"))
    }

    @Test fun producerLinksGetTheProducerUserAgent() {
        val ua = "com.google.ios.youtubeproducer/0.147.945 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
        StreamHeaders.registerNative("IOS_PRODUCER", ua)
        assertEquals(ua, StreamHeaders.forUrl("https://rr1.googlevideo.com/videoplayback?c=IOS&itag=18")["User-Agent"])
        assertEquals(ua, StreamHeaders.forUrl("https://rr1.googlevideo.com/videoplayback?c=IOS_PRODUCER")["User-Agent"])
        assertEquals(StreamHeaders.WEB_UA, StreamHeaders.forUrl("https://rr1.googlevideo.com/videoplayback?id=1")["User-Agent"])
    }

    @Test fun visionOsLinkGetsTheUserAgentThatFetchedIt() {
        val url = "https://rr1.googlevideo.com/videoplayback?c=VISIONOS"
        assertEquals(StreamHeaders.VISIONOS_UA, StreamHeaders.forUrl(url)["User-Agent"])          // nothing known: yt-dlp's
        libraryAgents["getVisionOsUserAgent"] = "lib-ua"
        assertEquals("lib-ua", StreamHeaders.forUrl(url)["User-Agent"])                            // the extractor's own
        StreamHeaders.visionOsUserAgent = "profile-ua"
        assertEquals("profile-ua", StreamHeaders.forUrl(url)["User-Agent"])                        // the profile that checked them
    }

    @Test fun webLinksGetBrowserHeadersAndAppLinksDoNot() {
        val web = StreamHeaders.forUrl("https://rr1.googlevideo.com/videoplayback?c=WEB")
        assertEquals("https://www.youtube.com", web["Origin"])
        assertEquals(StreamHeaders.WEB_UA, web["User-Agent"])
        assertFalse(StreamHeaders.forUrl("https://rr1.googlevideo.com/videoplayback?c=VISIONOS").containsKey("Origin"))
        assertTrue(StreamHeaders.forUrl("https://x/videoplayback?c=ANDROID_VR")["User-Agent"]!!.contains("oculus"))
    }

    @Test fun refusedSourcesAreRememberedPerVideoOnly() {
        assertTrue(StreamHealth.refusedSources("a").isEmpty())
        StreamHealth.markRefused("a", StreamHealth.EXTRACTOR)
        StreamHealth.markRefused("a", "visionos-web")
        assertEquals(setOf("extractor", "visionos-web"), StreamHealth.refusedSources("a"))
        assertTrue(StreamHealth.refusedSources("b").isEmpty())
        StreamHealth.clear("a")
        assertTrue(StreamHealth.refusedSources("a").isEmpty())
    }
}
