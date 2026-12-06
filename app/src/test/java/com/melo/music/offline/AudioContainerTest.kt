package com.melo.music.offline

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioContainerTest {

    @Test
    fun `detects WebM EBML header`() {
        val webm = byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte(), 0x01, 0x00, 0x00, 0x00)
        assertEquals(AudioFormat.WEBM, AudioContainer.detect(webm))
    }

    @Test
    fun `detects MP4 ftyp header`() {
        val mp4 = byteArrayOf(0x00, 0x00, 0x00, 0x18, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())
        assertEquals(AudioFormat.MP4, AudioContainer.detect(mp4))
    }

    @Test
    fun `detects OGG OggS header`() {
        val ogg = "OggS\u0000\u0002\u0000\u0000".toByteArray(Charsets.ISO_8859_1)
        assertEquals(AudioFormat.OGG, AudioContainer.detect(ogg))
    }

    @Test
    fun `detects MP3 with ID3v2 header`() {
        // ID3v2.3 header with synchsafe size = 4, followed by 4 zero bytes + MP3 frame sync (FF FB)
        val id3Mp3 = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
            0x03, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x04,
            0x00, 0x00, 0x00, 0x00,
            0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x00,
        )
        assertEquals(AudioFormat.MP3, AudioContainer.detect(id3Mp3))
    }

    @Test
    fun `returns UNKNOWN for garbage or short input`() {
        assertEquals(AudioFormat.UNKNOWN, AudioContainer.detect(byteArrayOf(1, 2)))
        assertEquals(AudioFormat.UNKNOWN, AudioContainer.detect("NOT_AUDIO_DATA".toByteArray()))
    }
}
