package com.youtubly.app.data

import com.youtubly.app.data.remote.newpipe.ClientProfiles
import com.youtubly.app.data.remote.newpipe.NativePlayerClient
import okhttp3.OkHttpClient
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * The real thing: asks YouTube for a real video through the app's own native client AND fetches the links, so a
 * pass means a phone could really play it. Runs only when LIVE_TESTS=1 (the build workflows set it). When the
 * PROFILES_JSON environment variable names a file, the profiles in it are tried first, exactly as the app would.
 */
class LiveNativeClientTest {
    @Test fun `YouTube serves a video to the native client`() {
        assumeTrue("Live check: set LIVE_TESTS=1 to run it", System.getenv("LIVE_TESTS") == "1")
        val downloaded = System.getenv("PROFILES_JSON")?.takeIf { it.isNotBlank() }
            ?.let { runCatching { ClientProfiles.decode(File(it).readText()) }.getOrDefault(emptyList()) }.orEmpty()
        // "Me at the zoo": the first video ever uploaded to YouTube, always public and never removed.
        val r = NativePlayerClient(OkHttpClient()).resolve("jNQXAC9IVRw", ClientProfiles.merge(downloaded))
        println("native client: used=${r.profile?.id} problems=${r.problems}")
        assertNotNull("No client profile got playable links: ${r.problems}", r.info)
    }
}
