package com.wearbrowser.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wearbrowser.app.data.MobileBookmarkRepository
import com.wearbrowser.app.data.MobileWearClient
import com.wearbrowser.app.ui.components.MonogramBadge
import com.wearbrowser.app.ui.components.SectionHeader
import com.wearbrowser.app.ui.components.StatusPill
import com.wearbrowser.app.ui.components.SurfaceCard
import com.wearbrowser.app.ui.components.extractDisplayHost
import com.wearbrowser.app.ui.theme.WearBrowserTheme
import com.wearbrowser.shared.UrlUtils
import kotlinx.coroutines.launch

/**
 * ブックマーク管理・Watch 同期・クイック URL 送信タブ。
 */
@Composable
fun BookmarksTab(
    connectedWatchName: String?,
    onRefreshConnection: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bookmarks by MobileBookmarkRepository.bookmarks.collectAsState()
    val extended = WearBrowserTheme.extendedColors

    var quickUrl by remember { mutableStateOf("") }
    var newTitle by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val json = MobileBookmarkRepository.exportBookmarksJson(context)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("ファイルを開けませんでした")
        }.onSuccess {
            Toast.makeText(context, "ブックマークを JSON で保存しました", Toast.LENGTH_SHORT).show()
        }.onFailure { e ->
            Toast.makeText(context, "保存失敗: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                } ?: error("ファイルを読み込めませんでした")
                MobileBookmarkRepository.importBookmarksFromJson(context, text).getOrThrow()
            }.onSuccess { count ->
                Toast.makeText(context, "${count}件のブックマークを復元して同期しました", Toast.LENGTH_SHORT).show()
            }.onFailure { e ->
                Toast.makeText(context, "復元失敗: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val isConnected = connectedWatchName != null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Watch 接続ステータスカード（21st.dev Status Card インスパイア）
        item {
            SurfaceCard(
                containerColor = if (isConnected) extended.successContainer else extended.warningContainer,
                borderColor = if (isConnected) extended.successBorder else extended.warningBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Watch,
                            contentDescription = null,
                            tint = if (isConnected) extended.success else extended.warning
                        )
                        Column {
                            Text(
                                text = if (isConnected) {
                                    "接続中: $connectedWatchName"
                                } else {
                                    "Watch 未接続"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isConnected) {
                                    "リアルタイム同期が有効です"
                                } else {
                                    "Bluetooth / Wear OS アプリを確認してください"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.mutedForeground
                            )
                        }
                    }

                    StatusPill(
                        text = if (isConnected) "Online" else "Offline",
                        dotColor = if (isConnected) extended.success else extended.warning,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = if (isConnected) extended.success else extended.warning,
                        borderColor = if (isConnected) extended.successBorder else extended.warningBorder,
                        pulsing = isConnected
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRefreshConnection,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, extended.border),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("接続確認")
                    }
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                MobileBookmarkRepository.syncWithWatch(context)
                                Toast.makeText(context, "ブックマークを同期しました", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("今すぐ同期")
                    }
                }
            }
        }

        // Watch で今すぐ開くカード
        item {
            SurfaceCard {
                SectionHeader(
                    icon = Icons.Default.OpenInBrowser,
                    title = "Watch で今すぐ開く",
                    subtitle = "URL や検索キーワードを直接 Pixel Watch へ送信"
                )
                OutlinedTextField(
                    value = quickUrl,
                    onValueChange = { quickUrl = it },
                    label = { Text("URL または検索キーワード") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (quickUrl.isNotEmpty()) {
                            IconButton(onClick = { quickUrl = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "クリア")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (quickUrl.isNotBlank()) {
                            val normalized = UrlUtils.normalizeInputToUrl(quickUrl)
                            scope.launch {
                                val ok = MobileWearClient.sendOpenUrl(context, normalized)
                                Toast.makeText(
                                    context,
                                    if (ok) "Watch に送信しました" else "Watch に送信できませんでした",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Watch で開く", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // ブックマークを追加カード
        item {
            SurfaceCard {
                SectionHeader(
                    icon = Icons.Default.BookmarkAdd,
                    title = "ブックマークを追加",
                    subtitle = "追加したサイトは自動で Watch へ同期されます",
                    badgeColor = MaterialTheme.colorScheme.secondary
                )
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("タイトル（例: Gmail）") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newUrl,
                    onValueChange = { newUrl = it },
                    label = { Text("URL（例: https://mail.google.com）") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
                    onClick = {
                        if (newUrl.isNotBlank()) {
                            val normalized = UrlUtils.normalizeInputToUrl(newUrl)
                            scope.launch {
                                MobileBookmarkRepository.addOrUpdateBookmark(
                                    context,
                                    newTitle.ifBlank { normalized },
                                    normalized
                                )
                                newTitle = ""
                                newUrl = ""
                                Toast.makeText(context, "追加して同期しました", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ブックマーク追加", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 同期済みブックマーク一覧ヘッダー
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmarks,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "同期済みブックマーク",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = extended.mutedSurface,
                    border = BorderStroke(1.dp, extended.border)
                ) {
                    Text(
                        text = "${bookmarks.size} 件",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.mutedForeground,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // JSON 保存・復元ボタン行
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { createDocumentLauncher.launch("wearbrowser-bookmarks.json") },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, extended.border),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("JSON 保存")
                }
                OutlinedButton(
                    onClick = { openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, extended.border),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("JSON 復元")
                }
            }
        }

        if (bookmarks.isEmpty()) {
            item {
                SurfaceCard(containerColor = extended.mutedSurface) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "ブックマークはまだありません",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "上のフォームからよく使うサイトを追加してください",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.mutedForeground
                        )
                    }
                }
            }
        } else {
            items(bookmarks, key = { it.id }) { item ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MonogramBadge(label = item.title.ifBlank { extractDisplayHost(item.url) })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = extractDisplayHost(item.url),
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.mutedForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = {
                            scope.launch {
                                MobileWearClient.sendOpenUrl(context, item.url)
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Default.OpenInBrowser,
                                contentDescription = "Watch で開く",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = {
                            scope.launch {
                                MobileBookmarkRepository.removeBookmark(context, item.id)
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "削除",
                                tint = extended.mutedForeground
                            )
                        }
                    }
                }
            }
        }
    }
}
