package com.youtubly.app.domain

import com.youtubly.app.domain.model.CaptionTrack
import com.youtubly.app.domain.model.Chapter
import com.youtubly.app.domain.model.StreamInfoResult
import com.youtubly.app.domain.model.Video
import com.youtubly.app.domain.model.withDetailsFrom
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamDetailsTest {
    private fun video(id: String, date: String? = null) = Video(id, "https://www.youtube.com/watch?v=$id", "Title", "Channel", null, null, 60, 1, date)
    private fun info(id: String, hls: String, date: String? = null, chapters: List<Chapter> = emptyList(), captions: List<CaptionTrack> = emptyList(), likes: Long? = null, source: String) =
        StreamInfoResult(video(id, date), null, hls, null, emptyList(), emptyList(), emptyList(), likes, captions, chapters, sourceClient = source)

    private val rich = info("aaaaaaaaaaa", "old", "3 days ago", listOf(Chapter("Intro", 0)), listOf(CaptionTrack("old", "en", "English", false)), 5, "extractor")

    @Test fun `new links, old details`() {
        val r = info("aaaaaaaaaaa", "new", source = "visionos-web").withDetailsFrom(rich)
        assertEquals("new", r.hlsUrl)
        assertEquals("visionos-web", r.sourceClient)
        assertEquals(rich.chapters, r.chapters)
        assertEquals(rich.captions, r.captions)
        assertEquals(5L, r.likeCount)
        assertEquals("3 days ago", r.video.uploadDate)
    }

    @Test fun `details the new source does have win`() {
        val fresh = listOf(CaptionTrack("new", "ar", "Arabic", false))
        assertEquals(fresh, info("aaaaaaaaaaa", "new", captions = fresh, source = "x").withDetailsFrom(rich).captions)
    }

    @Test fun `another video's details are never mixed in`() {
        val other = info("bbbbbbbbbbb", "new", source = "x")
        assertEquals(other, other.withDetailsFrom(rich))
    }
}
