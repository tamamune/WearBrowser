package com.wearbrowser.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.wearbrowser.app.MainActivity
import com.wearbrowser.app.data.MobileBookmarkRepository
import com.wearbrowser.shared.CredentialRequest
import com.wearbrowser.shared.SyncPaths
import java.nio.charset.StandardCharsets

/**
 * Watch からのブックマーク変更・ログイン入力リクエスト・Pong を受信するサービス。
 */
class MobileDataListenerService : WearableListenerService() {

    companion object {
        private const val CHANNEL_ID = "wear_credential_requests"
        private const val NOTIFICATION_ID = 1001
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == SyncPaths.PATH_BOOKMARKS
            ) {
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                val json = dataMap.getString(SyncPaths.KEY_BOOKMARKS_JSON) ?: continue
                val updatedAt = dataMap.getLong(SyncPaths.KEY_UPDATED_AT, 0L)
                MobileBookmarkRepository.applyRemoteBookmarks(applicationContext, json, updatedAt)
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val dataStr = String(messageEvent.data, StandardCharsets.UTF_8)
        when (messageEvent.path) {
            SyncPaths.PATH_REQUEST_CREDENTIALS -> {
                val req = CredentialRequest.fromJsonString(dataStr)
                MobileEventBus.emitCredentialRequest(req)
                showCredentialRequestNotification(req)
            }

            SyncPaths.PATH_PONG -> {
                MobileEventBus.emitPong(messageEvent.sourceNodeId)
            }
        }
    }

    private fun showCredentialRequestNotification(req: CredentialRequest) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Watch からのログイン入力リクエスト",
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_CREDENTIALS)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Pixel Watch でログイン入力が要求されました")
            .setContentText(req.title.ifBlank { req.url })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }
}
