package com.melo.music.extractor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewPipeFallbackTest {

    @Test
    fun `puts secondary mn cluster and alt rr server before other itag urls`() {
        val primary = "https://rr1---sn-xguxaxjvh-uwhs.googlevideo.com/videoplayback?itag=251&mn=sn-xguxaxjvh-uwhs%2Csn-gvnuxaxjvh-n8vz&mm=31%2C29"
        val other = "https://rr1---sn-xguxaxjvh-uwhs.googlevideo.com/videoplayback?itag=140&mn=sn-xguxaxjvh-uwhs%2Csn-gvnuxaxjvh-n8vz"

        val fallbacks = NewPipeResolver.buildFallbackAudioUrls(primary, listOf(other))

        assertEquals(3, fallbacks.size)
        assertTrue(fallbacks[0].startsWith("https://rr1---sn-gvnuxaxjvh-n8vz.googlevideo.com/"))
        assertTrue(fallbacks[0].contains("fallback_count=1"))
        assertTrue(fallbacks[1].startsWith("https://rr2---sn-xguxaxjvh-uwhs.googlevideo.com/"))
        assertEquals(other, fallbacks[2])
    }
}
