package com.wearbrowser.app.ui

import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.input.RemoteInputIntentHelper
import com.wearbrowser.app.data.BookmarkRepository
import com.wearbrowser.app.ui.theme.WearPalette
import com.wearbrowser.shared.UrlUtils
import kotlinx.coroutines.launch
import java.net.URI

/**
 * スマホと同期されたブックマーク一覧および URL / 検索入力画面。
 */
@Composable
fun BookmarkListScreen(
    onOpenUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bookmarks by BookmarkRepository.bookmarks.collectAsState()
    val listState = rememberScalingLazyListState()

    val remoteInputLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data: Intent? = result.data
        val results: Bundle? = RemoteInput.getResultsFromIntent(data)
        val query = results?.getCharSequence("url_or_query")?.toString()
        if (!query.isNullOrBlank()) {
            onOpenUrl(UrlUtils.normalizeInputToUrl(query))
        }
    }

    Scaffold(
        timeText = { TimeText() },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WearPalette.Background)
        ) {
            ScalingLazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 18.dp, bottom = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(WearPalette.Primary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = WearPalette.PrimaryLight,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = "WearBrowser",
                            style = MaterialTheme.typography.title3,
                            fontWeight = FontWeight.Bold,
                            color = WearPalette.OnSurface
                        )
                    }
                }

                item {
                    Chip(
                        onClick = {
                            val remoteInput = RemoteInput.Builder("url_or_query")
                                .setLabel("URL または検索語")
                                .build()
                            val intent = RemoteInputIntentHelper.createActionRemoteInputIntent()
                            RemoteInputIntentHelper.putRemoteInputsExtra(intent, listOf(remoteInput))
                            remoteInputLauncher.launch(intent)
                        },
                        label = { Text("URL / 検索入力", fontWeight = FontWeight.SemiBold) },
                        icon = { Icon(Icons.Default.Search, contentDescription = null) },
                        colors = ChipDefaults.primaryChipColors(
                            backgroundColor = WearPalette.Primary,
                            contentColor = WearPalette.OnSurface
                        ),
                        modifier = Modifier.fillMaxWidth(0.92f)
                    )
                }

                item {
                    Chip(
                        onClick = {
                            scope.launch { BookmarkRepository.syncFromDataLayer(context) }
                        },
                        label = { Text("スマホと同期") },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                tint = WearPalette.Accent
                            )
                        },
                        colors = ChipDefaults.chipColors(
                            backgroundColor = WearPalette.Surface,
                            contentColor = WearPalette.OnSurface
                        ),
                        modifier = Modifier.fillMaxWidth(0.92f)
                    )
                }

                if (bookmarks.isEmpty()) {
                    item {
                        Text(
                            text = "スマホからブックマークを追加できます",
                            style = MaterialTheme.typography.caption2,
                            color = WearPalette.Muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                } else {
                    items(bookmarks, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(0.94f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Chip(
                                onClick = { onOpenUrl(item.url) },
                                label = {
                                    Text(
                                        text = item.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                secondaryLabel = {
                                    Text(
                                        text = extractWearDisplayHost(item.url),
                                        color = WearPalette.Muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Default.Bookmark,
                                        contentDescription = null,
                                        tint = WearPalette.PrimaryLight
                                    )
                                },
                                colors = ChipDefaults.chipColors(
                                    backgroundColor = WearPalette.Surface,
                                    contentColor = WearPalette.OnSurface
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    scope.launch { BookmarkRepository.removeBookmark(context, item.id) }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = WearPalette.SurfaceElevated,
                                    contentColor = WearPalette.Muted
                                ),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "削除",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

private fun extractWearDisplayHost(url: String): String {
    return runCatching {
        val uri = URI(url)
        uri.host?.removePrefix("www.")?.takeIf { it.isNotBlank() } ?: url
    }.getOrDefault(url)
}
