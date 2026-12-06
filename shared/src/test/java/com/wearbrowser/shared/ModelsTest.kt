package com.wearbrowser.shared

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelsTest {
    @Test
    fun bookmarkListRoundTrip() {
        val list = listOf(
            Bookmark(id = "1", title = "Google", url = "https://www.google.com", updatedAt = 1000L),
            Bookmark(id = "2", title = "日本語サイト", url = "https://example.jp/login?a=1&b=2", updatedAt = 2000L)
        )
        val json = Bookmark.listToJsonString(list)
        val decoded = Bookmark.listFromJsonString(json)
        assertEquals(list, decoded)
    }

    @Test
    fun credentialPayloadRoundTrip() {
        val payload = CredentialPayload(
            username = "user@example.com",
            password = "p@ss\"word'123\n!",
            autoSubmit = true
        )
        val decoded = CredentialPayload.fromJsonString(payload.toJsonString())
        assertEquals(payload, decoded)
    }

    @Test
    fun urlNormalization() {
        assertEquals("https://example.com", UrlUtils.normalizeInputToUrl("example.com"))
        assertEquals("http://localhost:8080", UrlUtils.normalizeInputToUrl("http://localhost:8080"))
        assertEquals(
            "https://www.google.com/search?q=wear+os+browser",
            UrlUtils.normalizeInputToUrl("wear os browser")
        )
    }
}
