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
import java.util.UUID

/**
 * Watch 側のブックマーク永続化およびスマホとの DataClient 同期を管理するリポジトリ。
 */
object BookmarkRepository {
    private const val TAG = "WearBookmarkRepo"
    private const val PREFS_NAME = "wear_bookmarks"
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
        pushToPhone(context, current, now)
    }

    suspend fun removeBookmark(context: Context, id: String) {
        init(context)
        val now = System.currentTimeMillis()
        val updated = _bookmarks.value.filterNot { it.id == id }
        saveLocal(context, updated, now)
        pushToPhone(context, updated, now)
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

    suspend fun syncFromDataLayer(context: Context) {
        init(context)
        try {
            val uri = Uri.Builder()
                .scheme("wear")
                .path(SyncPaths.PATH_BOOKMARKS)
                .build()
            val dataItems = Wearable.getDataClient(context.applicationContext).getDataItems(uri).await()
            dataItems.use { buffer ->
                for (item in buffer) {
                    val dataMap = DataMapItem.fromDataItem(item).dataMap
                    val json = dataMap.getString(SyncPaths.KEY_BOOKMARKS_JSON) ?: continue
                    val updatedAt = dataMap.getLong(SyncPaths.KEY_UPDATED_AT, 0L)
                    applyRemoteBookmarks(context, json, updatedAt)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "DataLayer からのブックマーク取得に失敗: ${e.message}")
        }
    }

    private suspend fun pushToPhone(context: Context, list: List<Bookmark>, updatedAt: Long) {
        try {
            val request = PutDataMapRequest.create(SyncPaths.PATH_BOOKMARKS).apply {
                dataMap.putString(SyncPaths.KEY_BOOKMARKS_JSON, Bookmark.listToJsonString(list))
                dataMap.putLong(SyncPaths.KEY_UPDATED_AT, updatedAt)
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context.applicationContext).putDataItem(request).await()
        } catch (e: Exception) {
            Log.w(TAG, "スマホへのブックマーク同期に失敗: ${e.message}")
        }
    }
}
