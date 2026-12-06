package com.wearbrowser.app.service

import android.content.Intent
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.wearbrowser.app.MainActivity
import com.wearbrowser.app.data.BookmarkRepository
import com.wearbrowser.app.data.WearSyncClient
import com.wearbrowser.shared.CredentialPayload
import com.wearbrowser.shared.SyncPaths
import com.wearbrowser.shared.TextInputPayload
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets

/**
 * スマホからのブックマーク同期・URL 送信・ログイン情報入力を受信するサービス。
 */
class WearDataListenerService : WearableListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == SyncPaths.PATH_BOOKMARKS
            ) {
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                val json = dataMap.getString(SyncPaths.KEY_BOOKMARKS_JSON) ?: continue
                val updatedAt = dataMap.getLong(SyncPaths.KEY_UPDATED_AT, 0L)
                BookmarkRepository.applyRemoteBookmarks(applicationContext, json, updatedAt)
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val dataStr = String(messageEvent.data, StandardCharsets.UTF_8)
        when (messageEvent.path) {
            SyncPaths.PATH_OPEN_URL -> {
                WearEventBus.emitOpenUrl(dataStr)
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(MainActivity.EXTRA_OPEN_URL, dataStr)
                }
                startActivity(intent)
            }

            SyncPaths.PATH_FILL_CREDENTIALS -> {
                val payload = CredentialPayload.fromJsonString(dataStr)
                WearEventBus.emitFillCredentials(payload)
            }

            SyncPaths.PATH_SEND_TEXT -> {
                val payload = TextInputPayload.fromJsonString(dataStr)
                WearEventBus.emitSendText(payload)
            }

            SyncPaths.PATH_PING -> {
                serviceScope.launch {
                    WearSyncClient.sendPong(applicationContext, messageEvent.sourceNodeId)
                }
            }
        }
    }
}
