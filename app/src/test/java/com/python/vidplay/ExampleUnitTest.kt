package com.python.vidplay

import com.python.vidplay.util.FormatUtils
import com.python.vidplay.util.PinCryptoHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("00:00", FormatUtils.formatDuration(0L))
        assertEquals("01:05", FormatUtils.formatDuration(65_000L))
        assertEquals("1:01:05", FormatUtils.formatDuration(3_665_000L))
    }

    @Test
    fun isValidStreamUrl_acceptsSupportedProtocols() {
        assertTrue(FormatUtils.isValidStreamUrl("http://example.com/video.mp4"))
        assertTrue(FormatUtils.isValidStreamUrl("https://example.com/live.m3u8"))
        assertTrue(FormatUtils.isValidStreamUrl("rtsp://camera.local/stream"))
        assertFalse(FormatUtils.isValidStreamUrl("ftp://invalid.com/file"))
        assertFalse(FormatUtils.isValidStreamUrl("not a url"))
    }

    @Test
    fun pinCryptoHelper_saltsAndVerifiesCorrectly() {
        val hash1 = PinCryptoHelper.hashPin("2580")
        val hash2 = PinCryptoHelper.hashPin("2580")
        assertNotEquals(hash1, hash2)
        assertTrue(hash1.contains(':'))
        assertTrue(PinCryptoHelper.verifyPin("2580", hash1))
        assertTrue(PinCryptoHelper.verifyPin("2580", hash2))
        assertFalse(PinCryptoHelper.verifyPin("0000", hash1))
        assertFalse(PinCryptoHelper.verifyPin("2580", null))
        assertFalse(PinCryptoHelper.verifyPin("2580", "malformed"))
    }
}
