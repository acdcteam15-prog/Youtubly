package com.youtubly.app.data

import com.youtubly.app.data.remote.newpipe.ClientProfiles
import com.youtubly.app.data.remote.newpipe.NativePlayerClient
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The whole native path against a fake YouTube: no network, answers chosen per test. */
class NativePlayerClientTest {
    private val ok = """{"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"jNQXAC9IVRw","title":"t","author":"a","lengthSeconds":"19"},
        "streamingData":{"adaptiveFormats":[
          {"url":"https://rr1.googlevideo.com/videoplayback?c=VISIONOS&itag=140","mimeType":"audio/mp4; codecs=\"mp4a.40.2\"","averageBitrate":128000},
          {"url":"https://rr1.googlevideo.com/videoplayback?c=VISIONOS&itag=134","mimeType":"video/mp4; codecs=\"avc1.4d401e\"","height":360}]}}"""
    private val notAvailable = """{"playabilityStatus":{"status":"UNPLAYABLE","reason":"This video is not available"}}"""

    /** Recorded requests, and a fake server: [player] answers by profile (matched on the request), [media] gives the status of a link check. */
    private class Fake(val player: (Request, String) -> String, val media: (Request) -> Int) {
        val seen = mutableListOf<Request>()
        val bodies = mutableListOf<String>()
        fun client(): OkHttpClient = OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
            val req = chain.request()
            seen += req
            val body = req.body?.let { b -> Buffer().also { b.writeTo(it) }.readUtf8() }.orEmpty()
            bodies += body
            val (code, text) = when {
                req.url.encodedPath.endsWith("/visitor_id") -> 200 to """{"responseContext":{"visitorData":"VISITOR123"}}"""
                req.url.encodedPath.endsWith("/player") -> 200 to player(req, body)
                else -> media(req) to ""
            }
            Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(code).message("x")
                .body(text.toResponseBody("application/json".toMediaType())).build()
        }).build()
    }

    @Test fun firstProfileThatWorksIsUsed() {
        val fake = Fake({ _, _ -> ok }, { 206 })
        val r = NativePlayerClient(fake.client()).resolve("jNQXAC9IVRw", ClientProfiles.DEFAULTS)
        assertNotNull(r.info)
        assertEquals("visionos-web", r.profile?.id)
        assertEquals("visionos-web", r.info?.sourceClient)
        assertTrue(r.problems.isEmpty())
    }

    @Test fun kidsVideoFallsThroughToTheIosProducerProfile() {
        // YouTube refuses both visionOS profiles for a "made for kids" video; only the producer client gets links.
        val fake = Fake({ req, body -> if (body.contains("IOS_PRODUCER")) ok else notAvailable }, { 206 })
        val r = NativePlayerClient(fake.client()).resolve("jNQXAC9IVRw", ClientProfiles.DEFAULTS)
        assertEquals("ios-producer", r.profile?.id)
        assertEquals(2, r.problems.size)
        val sent = fake.bodies.first { it.contains("IOS_PRODUCER") }
        assertTrue(sent, sent.contains("\"clientVersion\":\"0.147.945\"") && sent.contains("\"osName\":\"iPhone\""))
        assertTrue(fake.seen.any { it.header("X-YouTube-Client-Name") == "92" })
    }

    @Test fun profileYouTubeRefusesIsSkippedForTheNext() {
        val fake = Fake({ req, _ -> if (req.url.host == "www.youtube.com") notAvailable else ok }, { 206 })
        val r = NativePlayerClient(fake.client()).resolve("jNQXAC9IVRw", ClientProfiles.DEFAULTS)
        assertEquals("visionos-app", r.profile?.id)
        assertEquals(1, r.problems.size)
        assertTrue(r.problems[0], r.problems[0].startsWith("visionos-web: UNPLAYABLE: This video is not available"))
    }

    @Test fun linksYouTubeRefusesAreCaughtBeforeThePlayerSeesThem() {
        // Answer looks fine on both profiles, but the first profile's links are refused (403) when fetched.
        val fake = Fake({ _, _ -> ok }, { req -> if (req.header("User-Agent") == ClientProfiles.DEFAULTS[0].userAgent) 403 else 206 })
        val r = NativePlayerClient(fake.client()).resolve("jNQXAC9IVRw", ClientProfiles.DEFAULTS)
        assertEquals("visionos-app", r.profile?.id)
        assertTrue(r.problems[0], r.problems[0].contains("refused (HTTP 403)"))
    }

    @Test fun nothingPlayableGivesNoResultAndAReasonPerProfile() {
        val fake = Fake({ _, _ -> notAvailable }, { 206 })
        val r = NativePlayerClient(fake.client()).resolve("jNQXAC9IVRw", ClientProfiles.DEFAULTS)
        assertNull(r.info)
        assertEquals(3, r.problems.size)
    }

    @Test fun skippedProfilesAreNotAsked() {
        val fake = Fake({ _, _ -> ok }, { 206 })
        val r = NativePlayerClient(fake.client()).resolve("jNQXAC9IVRw", ClientProfiles.DEFAULTS, skip = setOf("visionos-web"))
        assertEquals("visionos-app", r.profile?.id)
        assertTrue(fake.seen.none { it.header("User-Agent") == ClientProfiles.DEFAULTS[0].userAgent })
    }

    @Test fun requestsLookLikeTheClientTheyImitate() {
        val fake = Fake({ _, _ -> ok }, { 206 })
        NativePlayerClient(fake.client()).resolve("jNQXAC9IVRw", ClientProfiles.DEFAULTS)
        val web = fake.seen.first { it.url.encodedPath.endsWith("/player") }
        assertEquals("https://www.youtube.com/youtubei/v1/player?prettyPrint=false", web.url.toString())
        assertEquals("101", web.header("X-YouTube-Client-Name"))
        assertEquals("1.02", web.header("X-YouTube-Client-Version"))
        assertEquals("VISITOR123", web.header("X-Goog-Visitor-Id"))
        assertEquals("https://www.youtube.com", web.header("Origin"))
        val body = fake.bodies[fake.seen.indexOf(web)]
        assertTrue(body, body.contains("\"clientName\":\"VISIONOS\"") && body.contains("\"videoId\":\"jNQXAC9IVRw\"") && body.contains("\"visitorData\":\"VISITOR123\""))
        assertTrue(body, body.contains("HTML5_PREF_WANTS") && body.contains("\"contentCheckOk\":true"))
        // The link check uses the same user-agent and asks for two bytes only.
        val check = fake.seen.first { it.url.host.endsWith("googlevideo.com") }
        assertEquals(ClientProfiles.DEFAULTS[0].userAgent, check.header("User-Agent"))
        assertEquals("bytes=0-1", check.header("Range"))
    }

    @Test fun appStyleRequestUsesTheAppHostAndQuery() {
        val fake = Fake({ _, _ -> ok }, { 206 })
        NativePlayerClient(fake.client()).resolve("jNQXAC9IVRw", listOf(ClientProfiles.DEFAULTS[1]))
        val app = fake.seen.first { it.url.encodedPath.endsWith("/player") }
        assertEquals("youtubei.googleapis.com", app.url.host)
        assertEquals("false", app.url.queryParameter("prettyPrint"))
        assertEquals("jNQXAC9IVRw", app.url.queryParameter("id"))
        assertEquals(12, app.url.queryParameter("t")?.length)
        assertEquals("2", app.header("X-Goog-Api-Format-Version"))
        assertNull(app.header("Origin"))
        val body = fake.bodies[fake.seen.indexOf(app)]
        assertTrue(body, body.contains("\"cpn\":") && body.contains("\"clientScreen\":\"WATCH\"") && !body.contains("playbackContext"))
        // The visitor id is always asked from the website's host.
        assertEquals("www.youtube.com", fake.seen.first { it.url.encodedPath.endsWith("/visitor_id") }.url.host)
    }

    @Test fun serverErrorsAreReportedNotThrown() {
        val client = OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(500).message("x")
                .body("".toResponseBody(null)).build()
        }).build()
        val r = NativePlayerClient(client).resolve("jNQXAC9IVRw", ClientProfiles.DEFAULTS)
        assertNull(r.info)
        assertEquals(3, r.problems.size)
        assertTrue(r.problems[0], r.problems[0].contains("HTTP 500"))
    }

    @Test fun anAnswerWithVideoButNoAudioIsSkippedForTheNextProfile() {
        val noAudio = """{"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"jNQXAC9IVRw","title":"t","author":"a","lengthSeconds":"19"},
            "streamingData":{"adaptiveFormats":[{"url":"https://rr1.googlevideo.com/videoplayback?itag=248","mimeType":"video/webm; codecs=\"vp9\"","height":720}]}}"""
        val fake = Fake({ req, _ -> if (req.url.host == "www.youtube.com") noAudio else ok }, { 206 })
        val r = NativePlayerClient(fake.client()).resolve("jNQXAC9IVRw", ClientProfiles.DEFAULTS)
        assertEquals("visionos-app", r.profile?.id)
        assertTrue(r.problems.first(), r.problems.first().contains("no usable links"))
    }
}
