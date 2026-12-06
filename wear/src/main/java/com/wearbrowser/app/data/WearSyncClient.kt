package com.wearbrowser.app.data

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.Wearable
import com.wearbrowser.shared.CredentialRequest
import com.wearbrowser.shared.SyncPaths
import kotlinx.coroutines.tasks.await
import java.nio.charset.StandardCharsets

/**
 * Watch からスマホへメッセージを送信するクライアント。
 */
object WearSyncClient {
    private const val TAG = "WearSyncClient"

    suspend fun sendCredentialRequest(context: Context, url: String, title: String): Boolean {
        val payload = CredentialRequest(url = url, title = title).toJsonString()
        return sendMessageToAllNodes(context, SyncPaths.PATH_REQUEST_CREDENTIALS, payload)
    }

    suspend fun sendPong(context: Context, nodeId: String) {
        try {
            Wearable.getMessageClient(context.applicationContext)
                .sendMessage(nodeId, SyncPaths.PATH_PONG, "pong".toByteArray(StandardCharsets.UTF_8))
                .await()
        } catch (e: Exception) {
            Log.w(TAG, "Pong 送信失敗: ${e.message}")
        }
    }

    private suspend fun sendMessageToAllNodes(context: Context, path: String, payload: String): Boolean {
        return try {
            val appCtx = context.applicationContext
            val nodes = Wearable.getNodeClient(appCtx).connectedNodes.await()
            if (nodes.isEmpty()) {
                Log.w(TAG, "接続済みのスマホが見つかりません")
                return false
            }
            val bytes = payload.toByteArray(StandardCharsets.UTF_8)
            var sent = false
            for (node in nodes) {
                Wearable.getMessageClient(appCtx).sendMessage(node.id, path, bytes).await()
                sent = true
            }
            sent
        } catch (e: Exception) {
            Log.e(TAG, "メッセージ送信エラー ($path): ${e.message}")
            false
        }
    }
}
