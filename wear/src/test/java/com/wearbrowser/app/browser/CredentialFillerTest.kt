package com.wearbrowser.app.browser

import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialFillerTest {
    @Test
    fun escapesQuotesAndNewlinesInCredentials() {
        val js = CredentialFiller.buildFillCredentialsJs(
            username = "user'\"name",
            password = "p@ss\\word\n123",
            autoSubmit = true
        )
        assertTrue(js.contains("var shouldSubmit = true;"))
        assertTrue(js.contains("user'\\\"name"))
        assertTrue(js.contains("p@ss\\\\word\\n123"))
    }

    @Test
    fun buildsSendTextJsSafely() {
        val js = CredentialFiller.buildSendTextJs("検索 \"テスト\"")
        assertTrue(js.contains("検索 \\\"テスト\\\""))
    }

    @Test
    fun convertsJsToSingleLineJavascriptUri() {
        val uri = CredentialFiller.toJavascriptUri("var a = 1;\nvar b = 2;")
        assertTrue(uri.startsWith("javascript:"))
        assertTrue(!uri.contains("\n"))
        assertTrue(uri.endsWith("void(0);"))
    }
}
