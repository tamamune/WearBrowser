package com.wearbrowser.app.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wearbrowser.app.data.MobileWearClient
import com.wearbrowser.app.installer.WatchAdbInstaller
import com.wearbrowser.app.ui.components.LiveStatusDot
import com.wearbrowser.app.ui.components.SectionHeader
import com.wearbrowser.app.ui.components.SurfaceCard
import com.wearbrowser.app.ui.theme.WearBrowserTheme
import kotlinx.coroutines.launch

/**
 * スマホから Pixel Watch へ直接 APK をインストール・共有するタブ。
 */
@Composable
fun InstallTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extended = WearBrowserTheme.extendedColors

    var hostIp by remember { mutableStateOf("192.168.1.") }
    var pairingPort by remember { mutableStateOf("") }
    var pairingCode by remember { mutableStateOf("") }
    var connectPort by remember { mutableStateOf("") }
    var statusLog by remember { mutableStateOf("準備完了") }
    var isBusy by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 事前準備カード
        item {
            SurfaceCard {
                SectionHeader(
                    icon = Icons.Default.Build,
                    title = "Pixel Watch 側の事前準備",
                    subtitle = "ワイヤレスデバッグを有効化してから進めてください"
                )
                val steps = listOf(
                    "Watch の「設定」→「システム」→「デバイス情報」→「ビルド番号」を7回タップして開発者向けオプションを有効化",
                    "Watch をスマホと同じ Wi-Fi ネットワークに接続",
                    "「開発者向けオプション」→「ADB デバッグ」と「ワイヤレス デバッグ」を ON",
                    "初回のみ「新しいデバイスをペア設定」に表示される IP・ポート・6桁コードを下記に入力"
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    steps.forEachIndexed { index, text ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.mutedForeground,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // ステップ1: ワイヤレスデバッグ ペアリング
        item {
            SurfaceCard {
                SectionHeader(
                    icon = Icons.Default.Link,
                    title = "ステップ 1: ペアリング（初回のみ）",
                    subtitle = "Watch のペア設定画面に表示された情報を入力"
                )
                OutlinedTextField(
                    value = hostIp,
                    onValueChange = { hostIp = it },
                    label = { Text("Watch の IP アドレス (例: 192.168.1.50)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pairingPort,
                        onValueChange = { pairingPort = it },
                        label = { Text("ペアリングポート") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = pairingCode,
                        onValueChange = { pairingCode = it },
                        label = { Text("6桁コード") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                FilledTonalButton(
                    enabled = !isBusy,
                    onClick = {
                        val pPort = pairingPort.trim().toIntOrNull()
                        if (pPort == null || pairingCode.isBlank()) {
                            statusLog = "ペアリングポートと6桁コードを入力してください"
                            return@FilledTonalButton
                        }
                        isBusy = true
                        statusLog = "ペアリング中..."
                        scope.launch {
                            val res = WatchAdbInstaller.pair(context, hostIp, pPort, pairingCode)
                            statusLog = res.getOrElse { it.message?.ifBlank { it.javaClass.simpleName } ?: "エラー" }
                            isBusy = false
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Watch とペアリング", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // ステップ2: Pixel Watch へ直接インストール
        item {
            SurfaceCard {
                SectionHeader(
                    icon = Icons.Default.InstallMobile,
                    title = "ステップ 2: 直接インストール",
                    subtitle = "接続ポートを入力して Watch 用 APK を転送"
                )
                OutlinedTextField(
                    value = connectPort,
                    onValueChange = { connectPort = it },
                    label = { Text("ワイヤレスデバッグの接続ポート (IPアドレスとポート欄の数値)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !isBusy,
                    onClick = {
                        val cPort = connectPort.trim().toIntOrNull()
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
                            statusLog = res.getOrElse { it.message?.ifBlank { it.javaClass.simpleName } ?: "エラー" }
                            isBusy = false
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBusy) "処理中..." else "Pixel Watch にインストール",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // コンソール風ステータスログボックス
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = extended.consoleBg,
                    border = BorderStroke(1.dp, extended.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiveStatusDot(
                            color = if (isBusy) extended.warning else extended.consoleText,
                            pulsing = isBusy
                        )
                        Icon(
                            imageVector = Icons.Default.Terminal,
                            contentDescription = null,
                            tint = extended.consoleText.copy(alpha = 0.8f),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = statusLog,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = extended.consoleText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // その他の方法・接続テスト
        item {
            SurfaceCard {
                SectionHeader(
                    icon = Icons.Default.Sync,
                    title = "その他の方法・接続テスト",
                    subtitle = "APK の手動取り出しやインストール後の疎通確認",
                    badgeColor = MaterialTheme.colorScheme.secondary
                )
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
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, extended.border),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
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
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, extended.border),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("APK共有")
                    }
                }
                FilledTonalButton(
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
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("インストール後の接続テスト (Ping)")
                }
            }
        }
    }
}
