package com.wearbrowser.app.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.wearbrowser.shared.Bookmark
import com.wearbrowser.shared.SyncPaths
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import java.util.UUID

/**
 * スマホ側のブックマーク永続化および Watch との DataClient 双方向同期リポジトリ。
 */
object MobileBookmarkRepository {
    private const val TAG = "MobileBookmarkRepo"
    private const val PREFS_NAME = "mobile_bookmarks"
    private const val KEY_LIST = "bookmarks_json"
    private const val KEY_UPDATED_AT = "updated_at"

    private val _bookmarks = MutableStateFlow<List<Bookmark>>(emptyList())
    val bookmarks: StateFlow<List<Bookmark>> = _bookmarks.asStateFlow()

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_LIST, null)
            val list = if (saved.isNullOrBlank()) {
                defaultBookmarks()
            } else {
                Bookmark.listFromJsonString(saved)
            }
            _bookmarks.value = list
            if (saved.isNullOrBlank()) {
                saveLocal(context, list, System.currentTimeMillis())
            }
            initialized = true
        }
    }

    private fun defaultBookmarks(): List<Bookmark> {
        val now = System.currentTimeMillis()
        return listOf(
            Bookmark(id = "default-google", title = "Google", url = "https://www.google.com", updatedAt = now),
            Bookmark(id = "default-wiki", title = "Wikipedia", url = "https://ja.wikipedia.org", updatedAt = now),
            Bookmark(id = "default-yahoo", title = "Yahoo! JAPAN", url = "https://www.yahoo.co.jp", updatedAt = now)
        )
    }

    private fun saveLocal(context: Context, list: List<Bookmark>, updatedAt: Long) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LIST, Bookmark.listToJsonString(list))
            .putLong(KEY_UPDATED_AT, updatedAt)
            .apply()
        _bookmarks.value = list
    }

    suspend fun addOrUpdateBookmark(context: Context, title: String, url: String) {
        init(context)
        val now = System.currentTimeMillis()
        val current = _bookmarks.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.url.equals(url, ignoreCase = true) }
        if (existingIdx >= 0) {
            current[existingIdx] = current[existingIdx].copy(
                title = title.ifBlank { url },
                updatedAt = now
            )
        } else {
            current.add(
                0,
                Bookmark(
                    id = UUID.randomUUID().toString(),
                    title = title.ifBlank { url },
                    url = url,
                    updatedAt = now
                )
            )
        }
        saveLocal(context, current, now)
        pushToWatch(context, current, now)
    }

    suspend fun removeBookmark(context: Context, id: String) {
        init(context)
        val now = System.currentTimeMillis()
        val updated = _bookmarks.value.filterNot { it.id == id }
        saveLocal(context, updated, now)
        pushToWatch(context, updated, now)
    }

    fun applyRemoteBookmarks(context: Context, json: String, updatedAt: Long) {
        init(context)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val localUpdatedAt = prefs.getLong(KEY_UPDATED_AT, 0L)
        if (updatedAt <= localUpdatedAt && _bookmarks.value.isNotEmpty()) {
            return
        }
        val remoteList = Bookmark.listFromJsonString(json)
        saveLocal(context, remoteList, updatedAt)
    }

    suspend fun syncWithWatch(context: Context) {
        init(context)
        try {
            val uri = Uri.Builder()
                .scheme("wear")
                .path(SyncPaths.PATH_BOOKMARKS)
                .build()
            val dataItems = Wearable.getDataClient(context.applicationContext).getDataItems(uri).await()
            var foundRemote = false
            dataItems.use { buffer ->
                for (item in buffer) {
                    val dataMap = DataMapItem.fromDataItem(item).dataMap
                    val json = dataMap.getString(SyncPaths.KEY_BOOKMARKS_JSON) ?: continue
                    val updatedAt = dataMap.getLong(SyncPaths.KEY_UPDATED_AT, 0L)
                    applyRemoteBookmarks(context, json, updatedAt)
                    foundRemote = true
                }
            }
            if (!foundRemote) {
                pushToWatch(context, _bookmarks.value, System.currentTimeMillis())
            }
        } catch (e: Exception) {
            Log.w(TAG, "Watch とのブックマーク同期エラー: ${e.message}")
        }
    }

    suspend fun pushToWatch(
        context: Context,
        list: List<Bookmark> = _bookmarks.value,
        updatedAt: Long = System.currentTimeMillis()
    ) {
        try {
            val request = PutDataMapRequest.create(SyncPaths.PATH_BOOKMARKS).apply {
                dataMap.putString(SyncPaths.KEY_BOOKMARKS_JSON, Bookmark.listToJsonString(list))
                dataMap.putLong(SyncPaths.KEY_UPDATED_AT, updatedAt)
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context.applicationContext).putDataItem(request).await()
        } catch (e: Exception) {
            Log.w(TAG, "Watch へのブックマーク送信エラー: ${e.message}")
        }
    }

    /**
     * 現在のブックマーク一覧を整形済み JSON 文字列として出力する。
     */
    fun exportBookmarksJson(context: Context): String {
        init(context)
        val arr = JSONArray()
        _bookmarks.value.forEach { arr.put(it.toJson()) }
        return arr.toString(2)
    }

    /**
     * JSON 文字列からブックマークを読み込み、既存リストとマージして保存・Watch 同期する。
     */
    suspend fun importBookmarksFromJson(context: Context, json: String): Result<Int> {
        init(context)
        val imported = runCatching { Bookmark.listFromJsonString(json) }
            .getOrElse { return Result.failure(it) }
        if (imported.isEmpty()) {
            return Result.failure(IllegalArgumentException("有効なブックマークが見つかりませんでした"))
        }

        val now = System.currentTimeMillis()
        val merged = _bookmarks.value.toMutableList()
        imported.forEach { item ->
            val existingIdx = merged.indexOfFirst { it.url.equals(item.url, ignoreCase = true) }
            if (existingIdx >= 0) {
                merged[existingIdx] = merged[existingIdx].copy(
                    title = item.title.ifBlank { item.url },
                    updatedAt = now
                )
            } else {
                merged.add(
                    item.copy(
                        id = item.id.ifBlank { UUID.randomUUID().toString() },
                        title = item.title.ifBlank { item.url },
                        updatedAt = now
                    )
                )
            }
        }
        saveLocal(context, merged, now)
        pushToWatch(context, merged, now)
        return Result.success(imported.size)
    }
}
