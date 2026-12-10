package com.example

import com.example.data.remote.BackendClientFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendUrlValidatorTest {

    @Test
    fun `rejects empty, placeholder, and Google Drive URLs`() {
        assertFalse(BackendClientFactory.isValidBackendBaseUrl(""))
        assertFalse(BackendClientFactory.isValidBackendBaseUrl("YOUR_ZING_BACKEND_URL"))
        assertFalse(BackendClientFactory.isValidBackendBaseUrl("1ZyrNHGH_gaKmqWkjwIDkr6p4OTDLieUD"))
        assertFalse(BackendClientFactory.isValidBackendBaseUrl("https://drive.google.com/drive/u/2/folders/1ZyrNHGH_gaKmqWkjwIDkr6p4OTDLieUD"))
        assertFalse(BackendClientFactory.isValidBackendBaseUrl("ftp://music.example.com"))
    }

    @Test
    fun `accepts valid https and http backend URLs`() {
        assertTrue(BackendClientFactory.isValidBackendBaseUrl("https://backend-d9ne.vercel.app/"))
        assertTrue(BackendClientFactory.isValidBackendBaseUrl("https://zing-music-api.a.run.app"))
        assertTrue(BackendClientFactory.isValidBackendBaseUrl("https://zing-music-api.onrender.com/"))
        assertTrue(BackendClientFactory.isValidBackendBaseUrl("http://192.168.1.50:8080"))
    }

    @Test
    fun `parses total size from Content-Range response headers`() {
        assertEquals(
            10_485_760L,
            BackendClientFactory.parseContentRangeTotal(
                mapOf("content-range" to listOf("bytes 0-3145727/10485760"))
            )
        )
        assertEquals(
            5_000_000L,
            BackendClientFactory.parseContentRangeTotalHeader("bytes */5000000")
        )
        assertNull(BackendClientFactory.parseContentRangeTotalHeader("bytes 0-100/*"))
        assertNull(BackendClientFactory.parseContentRangeTotalHeader(null))
        assertNull(BackendClientFactory.parseContentRangeTotal(emptyMap()))
    }
}
