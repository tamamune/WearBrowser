package com.wearbrowser.shared

import org.json.JSONArray
import org.json.JSONObject

/**
 * 同期対象のブックマーク情報。
 */
data class Bookmark(
    val id: String,
    val title: String,
    val url: String,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("url", url)
        put("updatedAt", updatedAt)
    }

    companion object {
        fun fromJson(obj: JSONObject): Bookmark = Bookmark(
            id = obj.optString("id", ""),
            title = obj.optString("title", ""),
            url = obj.optString("url", ""),
            updatedAt = obj.optLong("updatedAt", 0L)
        )

        fun listToJsonString(list: List<Bookmark>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(json: String): List<Bookmark> {
            if (json.isBlank()) return emptyList()
            val arr = JSONArray(json)
            val result = ArrayList<Bookmark>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("url", "")
                if (url.isNotBlank()) {
                    result.add(fromJson(obj))
                }
            }
            return result
        }
    }
}

/**
 * Watch からスマホへログイン情報入力をリクエストする際のペイロード。
 */
data class CredentialRequest(
    val url: String,
    val title: String
) {
    fun toJsonString(): String = JSONObject().apply {
        put("url", url)
        put("title", title)
    }.toString()

    companion object {
        fun fromJsonString(json: String): CredentialRequest {
            val obj = JSONObject(json)
            return CredentialRequest(
                url = obj.optString("url", ""),
                title = obj.optString("title", "")
            )
        }
    }
}

/**
 * スマホから Watch へ送信するログイン情報ペイロード。
 */
data class CredentialPayload(
    val username: String,
    val password: String,
    val autoSubmit: Boolean = false
) {
    fun toJsonString(): String = JSONObject().apply {
        put("username", username)
        put("password", password)
        put("autoSubmit", autoSubmit)
    }.toString()

    companion object {
        fun fromJsonString(json: String): CredentialPayload {
            val obj = JSONObject(json)
            return CredentialPayload(
                username = obj.optString("username", ""),
                password = obj.optString("password", ""),
                autoSubmit = obj.optBoolean("autoSubmit", false)
            )
        }
    }
}

/**
 * スマホから Watch へ送信する汎用テキスト入力ペイロード。
 */
data class TextInputPayload(
    val text: String
) {
    fun toJsonString(): String = JSONObject().apply {
        put("text", text)
    }.toString()

    companion object {
        fun fromJsonString(json: String): TextInputPayload {
            val obj = JSONObject(json)
            return TextInputPayload(
                text = obj.optString("text", "")
            )
        }
    }
}
