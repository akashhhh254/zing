package com.example

import com.example.data.remote.BackendClientFactory
import org.junit.Assert.assertFalse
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
        assertTrue(BackendClientFactory.isValidBackendBaseUrl("https://zing-music-api.a.run.app"))
        assertTrue(BackendClientFactory.isValidBackendBaseUrl("https://zing-music-api.onrender.com/"))
        assertTrue(BackendClientFactory.isValidBackendBaseUrl("http://192.168.1.50:8080"))
    }
}
