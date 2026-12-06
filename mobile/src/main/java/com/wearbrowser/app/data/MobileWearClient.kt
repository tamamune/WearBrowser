package com.wearbrowser.app.data

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import com.wearbrowser.shared.CredentialPayload
import com.wearbrowser.shared.SyncPaths
import com.wearbrowser.shared.TextInputPayload
import kotlinx.coroutines.tasks.await
import java.nio.charset.StandardCharsets

/**
 * スマホから Pixel Watch へメッセージを送信するクライアント。
 */
object MobileWearClient {
    private const val TAG = "MobileWearClient"

    suspend fun getConnectedNodes(context: Context): List<Node> {
        return try {
            Wearable.getNodeClient(context.applicationContext).connectedNodes.await()
        } catch (e: Exception) {
            Log.w(TAG, "接続ノード取得エラー: ${e.message}")
            emptyList()
        }
    }

    suspend fun sendOpenUrl(context: Context, url: String): Boolean =
        sendToAllNodes(context, SyncPaths.PATH_OPEN_URL, url)

    suspend fun sendCredentials(
        context: Context,
        username: String,
        password: String,
        autoSubmit: Boolean
    ): Boolean {
        val payload = CredentialPayload(username, password, autoSubmit).toJsonString()
        return sendToAllNodes(context, SyncPaths.PATH_FILL_CREDENTIALS, payload)
    }

    suspend fun sendText(context: Context, text: String): Boolean {
        val payload = TextInputPayload(text).toJsonString()
        return sendToAllNodes(context, SyncPaths.PATH_SEND_TEXT, payload)
    }

    suspend fun sendPing(context: Context): Boolean =
        sendToAllNodes(context, SyncPaths.PATH_PING, "ping")

    private suspend fun sendToAllNodes(context: Context, path: String, payload: String): Boolean {
        return try {
            val appCtx = context.applicationContext
            val nodes = Wearable.getNodeClient(appCtx).connectedNodes.await()
            if (nodes.isEmpty()) return false
            val bytes = payload.toByteArray(StandardCharsets.UTF_8)
            var sent = false
            for (node in nodes) {
                Wearable.getMessageClient(appCtx).sendMessage(node.id, path, bytes).await()
                sent = true
            }
            sent
        } catch (e: Exception) {
            Log.e(TAG, "Watch への送信エラー ($path): ${e.message}")
            false
        }
    }
}
