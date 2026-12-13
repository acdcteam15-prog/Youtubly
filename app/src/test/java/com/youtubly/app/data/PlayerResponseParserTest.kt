package com.youtubly.app.data

import com.youtubly.app.data.remote.newpipe.PlayerResponseParser
import com.youtubly.app.data.remote.newpipe.PlayerResponseParser.Outcome
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerResponseParserTest {
    private fun parse(text: String, id: String = "jNQXAC9IVRw") =
        PlayerResponseParser.parse(Json.parseToJsonElement(text).jsonObject, id, "visionos-web")

    private val details = """"videoDetails":{"videoId":"jNQXAC9IVRw","title":"Me at the zoo","author":"jawed",
        "channelId":"UC4QobU6STFB0P71PMvOGN5A","lengthSeconds":"19","viewCount":"1000","shortDescription":"d",
        "thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/a.jpg"},{"url":"https://i.ytimg.com/b.jpg"}]}}"""

    @Test fun playableAnswerBecomesStreams() {
        val out = parse("""{"playabilityStatus":{"status":"OK"},$details,"streamingData":{
          "formats":[{"url":"https://rr1.googlevideo.com/v?c=VISIONOS&itag=18","mimeType":"video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"","height":360}],
          "adaptiveFormats":[
            {"url":"https://rr1.googlevideo.com/v?c=VISIONOS&itag=137","mimeType":"video/mp4; codecs=\"avc1.640028\"","height":1080,"fps":60},
            {"url":"https://rr1.googlevideo.com/v?c=VISIONOS&itag=251","mimeType":"audio/webm; codecs=\"opus\"","averageBitrate":130000},
            {"url":"https://rr1.googlevideo.com/v?c=VISIONOS&itag=140","mimeType":"audio/mp4; codecs=\"mp4a.40.2\"","averageBitrate":128000}
          ]}}""")
        out as Outcome.Playable
        val info = out.info
        assertEquals("Me at the zoo", info.video.title)
        assertEquals("https://i.ytimg.com/b.jpg", info.video.thumbnailUrl)
        assertEquals(19L, info.video.duration)
        assertEquals("visionos-web", info.sourceClient)
        assertEquals(2, info.videoStreams.size)
        assertFalse(info.videoStreams[0].isVideoOnly)           // muxed
        assertTrue(info.videoStreams[1].isVideoOnly)            // adaptive
        assertEquals("1080p60", info.videoStreams[1].resolution)
        assertEquals("MPEG_4", info.videoStreams[1].format)
        assertEquals(listOf("WEBMA", "M4A"), info.audioStreams.map { it.format })
        assertEquals(128, info.audioStreams[1].averageBitrate)
    }

    @Test fun anythingButOkIsReportedWithYouTubesOwnReason() {
        val out = parse("""{"playabilityStatus":{"status":"UNPLAYABLE","reason":"This video is not available"}}""")
        out as Outcome.Unplayable
        assertEquals("UNPLAYABLE", out.status)
        assertEquals("UNPLAYABLE: This video is not available", out.toString())
        assertTrue(parse("""{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Sign in to confirm you're not a bot"}}""") is Outcome.Unplayable)
        assertTrue(parse("""{}""") is Outcome.Unplayable)
    }

    @Test fun answerForAnotherVideoIsNeverPlayed() {
        val out = parse("""{"playabilityStatus":{"status":"OK"},$details,"streamingData":{"formats":[{"url":"https://x/v","mimeType":"video/mp4","height":360}]}}""", id = "AAAAAAAAAAA")
        assertEquals("WRONG_VIDEO", (out as Outcome.Unplayable).status)
    }

    @Test fun cipheredOnlyAnswerHasNoUsableLinks() {
        val out = parse("""{"playabilityStatus":{"status":"OK"},$details,"streamingData":{"adaptiveFormats":[
          {"signatureCipher":"s=abc&url=https%3A%2F%2Fx","mimeType":"video/mp4","height":720}]}}""")
        assertEquals("NO_LINKS", (out as Outcome.Unplayable).status)
    }

    @Test fun plainHttpAndDrcAudioAreIgnored() {
        val out = parse("""{"playabilityStatus":{"status":"OK"},$details,"streamingData":{"adaptiveFormats":[
          {"url":"http://insecure/v","mimeType":"video/mp4","height":720},
          {"url":"https://ok/a","mimeType":"audio/mp4; codecs=\"mp4a.40.2\"","averageBitrate":128000,"isDrc":true},
          {"url":"https://ok/b","mimeType":"audio/mp4; codecs=\"mp4a.40.2\"","averageBitrate":128000}]}}""") as Outcome.Playable
        assertEquals(0, out.info.videoStreams.size)
        assertEquals(listOf("https://ok/b"), out.info.audioStreams.map { it.url })
    }

    @Test fun liveStreamUsesTheManifest() {
        val live = details.replace("\"videoDetails\":{", "\"videoDetails\":{\"isLive\":true,")
        val out = parse("""{"playabilityStatus":{"status":"OK"},$live,"streamingData":{"hlsManifestUrl":"https://manifest.googlevideo.com/m.m3u8"}}""") as Outcome.Playable
        assertTrue(out.info.video.isLive)
        assertEquals("https://manifest.googlevideo.com/m.m3u8", out.info.hlsUrl)
    }

    @Test fun otherAudioTracksAreMarkedNotOriginal() {
        val out = parse("""{"playabilityStatus":{"status":"OK"},$details,"streamingData":{"adaptiveFormats":[
          {"url":"https://ok/en","mimeType":"audio/mp4","averageBitrate":128000,"audioTrack":{"id":"en.4","audioIsDefault":true}},
          {"url":"https://ok/de","mimeType":"audio/mp4","averageBitrate":128000,"audioTrack":{"id":"de.10","audioIsDefault":false}}]}}""") as Outcome.Playable
        assertEquals(listOf(true, false), out.info.audioStreams.map { it.isOriginal })
        assertEquals("de", out.info.audioStreams[1].languageTag)
    }

    @Test fun captionsKeepLanguageAndAutoFlag() {
        val out = parse("""{"playabilityStatus":{"status":"OK"},$details,"streamingData":{"formats":[{"url":"https://x/v","mimeType":"video/mp4","height":360}]},
          "captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[
            {"baseUrl":"https://www.youtube.com/api/timedtext?v=1","languageCode":"en","name":{"simpleText":"English"}},
            {"baseUrl":"https://www.youtube.com/api/timedtext?v=1&kind=asr","languageCode":"de","kind":"asr","name":{"runs":[{"text":"German"}]}}]}}}""") as Outcome.Playable
        val c = out.info.captions
        assertEquals(listOf("English", "German (auto)"), c.map { it.label })
        assertTrue(c[0].url.endsWith("&fmt=vtt"))
        assertTrue(c[1].autoGenerated)
        assertNotNull(c[1].languageTag)
    }
}
