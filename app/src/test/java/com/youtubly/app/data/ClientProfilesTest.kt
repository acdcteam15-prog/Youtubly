package com.youtubly.app.data

import com.youtubly.app.data.remote.newpipe.ClientProfile
import com.youtubly.app.data.remote.newpipe.ClientProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class ClientProfilesTest {
    private val good = """{"schema":1,"profiles":[
      {"id":"visionos-web","clientName":"VISIONOS","clientVersion":"1.05","clientId":"101","host":"www",
       "userAgent":"Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) Safari/605.1.15","deviceMake":"Apple",
       "deviceModel":"RealityDevice17,1","osName":"visionOS","osVersion":"26.6.0.23O770"},
      {"id":"visionos-app","clientName":"VISIONOS","clientVersion":"1.05","clientId":"101","host":"gapis",
       "userAgent":"com.google.visionos.youtube/1.05(RealityDevice17,1; U; CPU visionOS 26_6_0 like Mac OS X; US)",
       "clientScreen":"WATCH","platform":"MOBILE","appStyle":true}]}"""

    @Test fun builtInProfilesAreVisionOsAndComplete() {
        val d = ClientProfiles.DEFAULTS
        assertEquals(listOf("visionos-web", "visionos-app", "ios-producer"), d.map { it.id })
        assertTrue(d.take(2).all { it.clientName == "VISIONOS" && it.clientId == "101" && it.userAgent.isNotBlank() })
        assertEquals(ClientProfile.Host.GAPIS, d[1].host)
        // The kids-video client comes last and is the only one that is not visionOS.
        assertEquals("IOS_PRODUCER", d[2].clientName)
        assertEquals("92", d[2].clientId)
        assertTrue(d[1].appStyle && !d[0].appStyle)
    }

    @Test fun downloadedListIsReadAndWinsOverBuiltIn() {
        val list = ClientProfiles.decode(good)
        assertEquals(2, list.size)
        assertEquals("1.05", list[0].clientVersion)
        val merged = ClientProfiles.merge(list)
        assertEquals(listOf("visionos-web", "visionos-app", "ios-producer"), merged.map { it.id })
        assertEquals("1.05", merged[0].clientVersion)
    }

    @Test fun mergeKeepsBuiltInProfilesTheDownloadDoesNotMention() {
        val onlyOne = ClientProfiles.decode(good).take(1)
        val merged = ClientProfiles.merge(onlyOne)
        assertEquals(listOf("visionos-web", "visionos-app", "ios-producer"), merged.map { it.id })
        assertEquals("1.05", merged[0].clientVersion)   // downloaded one
        assertEquals("1.04", merged[1].clientVersion)   // built-in one
    }

    @Test fun brokenOrHostileFilesAreIgnored() {
        assertTrue(ClientProfiles.decode("not json").isEmpty())
        assertTrue(ClientProfiles.decode("""{"schema":2,"profiles":[]}""").isEmpty())
        assertTrue(ClientProfiles.decode("""{"profiles":[]}""").isEmpty())
        assertEquals(ClientProfiles.DEFAULTS, ClientProfiles.merge(ClientProfiles.decode("{}")))
    }

    @Test fun invalidEntriesAreDroppedNotTrustedHalfway() {
        fun one(patch: String) = ClientProfiles.decode("""{"schema":1,"profiles":[{"id":"x1","clientName":"VISIONOS","clientVersion":"1.0","clientId":"101","host":"www","userAgent":"Mozilla/5.0 (test)"$patch}]}""")
        assertEquals(1, one("").size)
        assertTrue(ClientProfiles.decode(good.replace("\"host\":\"www\"", "\"host\":\"evil.example.com\"")).none { it.id == "visionos-web" })
        assertTrue(ClientProfiles.decode(good.replace("\"clientId\":\"101\"", "\"clientId\":\"1x\"")).isEmpty())
        assertTrue(ClientProfiles.decode(good.replace("VISIONOS", "visionos")).isEmpty())
        assertTrue(ClientProfiles.decode(good.replace("Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) Safari/605.1.15", "bad\\nagent line here")).none { it.id == "visionos-web" })
    }

    @Test fun duplicateIdsAndOversizedListsAreCapped() {
        val one = """{"id":"a1","clientName":"VISIONOS","clientVersion":"1","clientId":"101","host":"www","userAgent":"Mozilla/5.0 (test)"}"""
        assertEquals(1, ClientProfiles.decode("""{"schema":1,"profiles":[$one,$one]}""").size)
        val many = (1..20).joinToString(",") { one.replace("a1", "p$it") }
        assertEquals(8, ClientProfiles.decode("""{"schema":1,"profiles":[$many]}""").size)
    }

    /** The file the daily workflow keeps in the repository must always be one the app accepts in full. */
    @Test fun committedProfileListIsReadableByTheApp() {
        val file = listOf(File("../youtube-clients.json"), File("youtube-clients.json")).firstOrNull { it.exists() }
        assumeTrue("no youtube-clients.json next to the project", file != null)
        val list = ClientProfiles.decode(file!!.readText())
        assertTrue("the app rejected profiles in youtube-clients.json", list.size >= 2)
        assertTrue(list.all { it.clientName == "VISIONOS" || it.clientName == "IOS_PRODUCER" })
        assertEquals("the kids-video client must be in the committed list", true, list.any { it.id == "ios-producer" })
    }

    @Test fun `the list date is read, and a broken file has none`() {
        assertEquals("2026-12-20", ClientProfiles.dateOf("""{"schema":1,"updated":"2026-12-20","profiles":[]}"""))
        org.junit.Assert.assertNull(ClientProfiles.dateOf("<html>"))
        org.junit.Assert.assertNull(ClientProfiles.dateOf("""{"schema":1}"""))
    }
}
