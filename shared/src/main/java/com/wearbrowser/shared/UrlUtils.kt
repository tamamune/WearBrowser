package com.wearbrowser.shared

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * URL や検索キーワードの正規化ユーティリティ。
 */
object UrlUtils {
    /**
     * 入力文字列が URL らしければ https:// を補完し、検索語であれば Google 検索 URL に変換する。
     */
    fun normalizeInputToUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "https://www.google.com"
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        // スペースを含まずドットを含む場合はドメインとみなす
        if (!trimmed.contains(" ") && trimmed.contains(".")) {
            return "https://$trimmed"
        }
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        return "https://www.google.com/search?q=$encoded"
    }
}
