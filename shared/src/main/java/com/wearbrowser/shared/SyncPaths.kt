package com.wearbrowser.shared

/**
 * スマホと Pixel Watch (Wear OS) 間の Wearable Data Layer 通信パス・キー定義。
 */
object SyncPaths {
    const val CAPABILITY_MOBILE = "wear_browser_mobile"
    const val CAPABILITY_WEAR = "wear_browser_watch"

    // DataClient パス（ブックマーク双方向同期）
    const val PATH_BOOKMARKS = "/bookmarks"
    const val KEY_BOOKMARKS_JSON = "bookmarks_json"
    const val KEY_UPDATED_AT = "updated_at"

    // MessageClient パス
    const val PATH_OPEN_URL = "/open_url"
    const val PATH_REQUEST_CREDENTIALS = "/request_credentials"
    const val PATH_FILL_CREDENTIALS = "/fill_credentials"
    const val PATH_SEND_TEXT = "/send_text"
    const val PATH_PING = "/ping"
    const val PATH_PONG = "/pong"
}
