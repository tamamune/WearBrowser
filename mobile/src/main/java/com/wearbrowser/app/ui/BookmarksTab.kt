package com.wearbrowser.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wearbrowser.app.data.MobileBookmarkRepository
import com.wearbrowser.app.data.MobileWearClient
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

    var quickUrl by remember { mutableStateOf("") }
    var newTitle by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (connectedWatchName != null) {
                            "接続中の Watch: $connectedWatchName"
                        } else {
                            "Watch 未接続（Bluetooth / Wear OS アプリを確認）"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRefreshConnection) {
                            Text("接続確認")
                        }
                        OutlinedButton(onClick = {
                            scope.launch {
                                MobileBookmarkRepository.syncWithWatch(context)
                                Toast.makeText(context, "ブックマークを同期しました", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Default.Sync, contentDescription = null)
                            Spacer(modifier = Modifier.padding(2.dp))
                            Text("今すぐ同期")
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Watch で今すぐ開く", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = quickUrl,
                        onValueChange = { quickUrl = it },
                        label = { Text("URL または検索キーワード") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val normalized = UrlUtils.normalizeInputToUrl(quickUrl)
                            scope.launch {
                                val ok = MobileWearClient.sendOpenUrl(context, normalized)
                                Toast.makeText(
                                    context,
                                    if (ok) "Watch に送信しました" else "Watch に送信できませんでした",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text("Watch で開く")
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ブックマークを追加（自動同期）", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("タイトル（例: Gmail）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        label = { Text("URL（例: https://mail.google.com）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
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
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text("ブックマーク追加")
                    }
                }
            }
        }

        item {
            Text("同期済みブックマーク (${bookmarks.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(bookmarks, key = { it.id }) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.url, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            MobileWearClient.sendOpenUrl(context, item.url)
                        }
                    }) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = "Watch で開く")
                    }
                    IconButton(onClick = {
                        scope.launch {
                            MobileBookmarkRepository.removeBookmark(context, item.id)
                        }
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "削除")
                    }
                }
            }
        }
    }
}
