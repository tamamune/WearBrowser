package com.wearbrowser.app.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.wearbrowser.app.data.MobileWearClient
import com.wearbrowser.app.installer.WatchAdbInstaller
import kotlinx.coroutines.launch

/**
 * スマホから Pixel Watch へ直接 APK をインストール・共有するタブ。
 */
@Composable
fun InstallTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hostIp by remember { mutableStateOf("192.168.1.") }
    var pairingPort by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var connectPort by remember { mutableStateOf("") }
    var statusLog by remember { mutableStateOf("準備完了") }
    var isBusy by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Pixel Watch 側の事前準備", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "1. Watch の「設定」→「システム」→「デバイス情報」→「ビルド番号」を7回タップして開発者向けオプションを有効化\n" +
                            "2. Watch をスマホと同じ Wi-Fi に接続\n" +
                            "3. 「開発者向けオプション」→「ADB デバッグ」と「ワイヤレス デバッグ」を ON\n" +
                            "4. 初回のみ「新しいデバイスをペア設定」に表示される IP・ポート・6桁コードを下記に入力",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ステップ1: ワイヤレスデバッグ ペアリング（初回のみ）", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = hostIp,
                        onValueChange = { hostIp = it },
                        label = { Text("Watch の IP アドレス (例: 192.168.1.50)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pairingPort,
                            onValueChange = { pairingPort = it },
                            label = { Text("ペアリングポート") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = pairingCode,
                            onValueChange = { pairingCode = it },
                            label = { Text("6桁コード") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = {
                            val pPort = pairingPort.toIntOrNull()
                            if (pPort == null || pairingCode.isBlank()) {
                                statusLog = "ペアリングポートと6桁コードを入力してください"
                                return@OutlinedButton
                            }
                            isBusy = true
                            statusLog = "ペアリング中..."
                            scope.launch {
                                val res = WatchAdbInstaller.pair(context, hostIp, pPort, pairingCode)
                                statusLog = res.getOrElse { it.message ?: "エラー" }
                                isBusy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Watch とペアリング")
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ステップ2: Pixel Watch へ直接インストール", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = connectPort,
                        onValueChange = { connectPort = it },
                        label = { Text("ワイヤレスデバッグの接続ポート (IPアドレスとポート欄の数値)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = !isBusy,
                        onClick = {
                            val cPort = connectPort.toIntOrNull()
                            if (cPort == null) {
                                statusLog = "接続ポートを入力してください"
                                return@Button
                            }
                            isBusy = true
                            statusLog = "インストール開始..."
                            scope.launch {
                                val res = WatchAdbInstaller.installEmbeddedWatchApk(
                                    context = context,
                                    host = hostIp,
                                    connectPort = cPort,
                                    onLog = { msg -> statusLog = msg }
                                )
                                statusLog = res.getOrElse { it.message ?: "エラー" }
                                isBusy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.InstallMobile, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text("Pixel Watch にインストール")
                    }
                    Text("状態: $statusLog", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("その他の方法・接続テスト", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val res = WatchAdbInstaller.exportWatchApkToDownloads(context)
                                    val msg = if (res.isSuccess) {
                                        "ダウンロードフォルダに WearBrowser-watch.apk を保存しました"
                                    } else {
                                        "保存失敗: ${res.exceptionOrNull()?.message}"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(modifier = Modifier.padding(2.dp))
                            Text("APK保存")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val res = WatchAdbInstaller.getShareableWatchApkUri(context)
                                    res.onSuccess { uri ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/vnd.android.package-archive"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Watch 用 APK を共有"))
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(modifier = Modifier.padding(2.dp))
                            Text("APK共有")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val ok = MobileWearClient.sendPing(context)
                                Toast.makeText(
                                    context,
                                    if (ok) "Watch へ Ping を送信しました" else "Watch が見つかりません",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text("インストール後の接続テスト (Ping)")
                    }
                }
            }
        }
    }
}
