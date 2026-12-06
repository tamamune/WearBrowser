package com.wearbrowser.app.ui

import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.wearbrowser.app.browser.CredentialFiller
import com.wearbrowser.app.browser.GeckoRuntimeHolder
import com.wearbrowser.app.data.BookmarkRepository
import com.wearbrowser.app.data.WearSyncClient
import com.wearbrowser.app.service.WearEventBus
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView

/**
 * Pixel Watch 向け全画面 GeckoView ブラウザ画面。
 * Wear OS では標準 WebView が無効化されているため GeckoView を使用する。
 */
@Composable
fun BrowserScreen(
    initialUrl: String,
    onOpenBookmarks: () -> Unit,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentUrl by remember { mutableStateOf(initialUrl) }
    var currentTitle by remember { mutableStateOf("読み込み中...") }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var textZoom by remember { mutableIntStateOf(85) }
    var desktopMode by remember { mutableStateOf(false) }

    var geckoViewRef by remember { mutableStateOf<GeckoView?>(null) }
    val focusRequester = remember { FocusRequester() }

    val runtime = remember { GeckoRuntimeHolder.getOrCreate(context) }

    val session = remember {
        GeckoSession().apply {
            navigationDelegate = object : GeckoSession.NavigationDelegate {
                override fun onLocationChange(
                    session: GeckoSession,
                    url: String?,
                    perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                    hasUserGesture: Boolean
                ) {
                    if (!url.isNullOrBlank() && !url.startsWith("javascript:")) {
                        currentUrl = url
                    }
                }

                override fun onCanGoBack(session: GeckoSession, canGoBackVal: Boolean) {
                    canGoBack = canGoBackVal
                }

                override fun onCanGoForward(session: GeckoSession, canGoForwardVal: Boolean) {
                    canGoForward = canGoForwardVal
                }
            }
            contentDelegate = object : GeckoSession.ContentDelegate {
                override fun onTitleChange(session: GeckoSession, title: String?) {
                    if (!title.isNullOrBlank()) {
                        currentTitle = title
                    }
                }
            }
            progressDelegate = object : GeckoSession.ProgressDelegate {
                override fun onPageStart(session: GeckoSession, url: String) {
                    if (!url.startsWith("javascript:")) {
                        isLoading = true
                        currentUrl = url
                    }
                }

                override fun onPageStop(session: GeckoSession, success: Boolean) {
                    isLoading = false
                    if (textZoom != 100) {
                        session.loadUri("javascript:document.documentElement.style.zoom='${textZoom}%';void(0);")
                    }
                }
            }
            open(runtime)
            loadUri(initialUrl)
        }
    }

    DisposableEffect(session) {
        onDispose {
            runCatching {
                geckoViewRef?.releaseSession()
                session.close()
            }
        }
    }

    LaunchedEffect(initialUrl) {
        if (initialUrl != currentUrl) {
            currentUrl = initialUrl
            runCatching { session.loadUri(initialUrl) }
        }
    }

    // スマホからのイベント購読
    LaunchedEffect(Unit) {
        launch {
            WearEventBus.openUrlEvents.collect { url ->
                currentUrl = url
                runCatching { session.loadUri(url) }
                showMenu = false
            }
        }
        launch {
            WearEventBus.fillCredentialEvents.collect { payload ->
                val js = CredentialFiller.buildFillCredentialsJs(
                    username = payload.username,
                    password = payload.password,
                    autoSubmit = payload.autoSubmit
                )
                runCatching {
                    session.loadUri(CredentialFiller.toJavascriptUri(js))
                }
                Toast.makeText(context, "ログイン情報を入力しました", Toast.LENGTH_SHORT).show()
                showMenu = false
            }
        }
        launch {
            WearEventBus.sendTextEvents.collect { payload ->
                val js = CredentialFiller.buildSendTextJs(payload.text)
                runCatching {
                    session.loadUri(CredentialFiller.toJavascriptUri(js))
                }
                Toast.makeText(context, "文字を入力しました", Toast.LENGTH_SHORT).show()
                showMenu = false
            }
        }
    }

    BackHandler(enabled = showMenu || canGoBack) {
        if (showMenu) {
            showMenu = false
        } else if (canGoBack) {
            session.goBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onRotaryScrollEvent { event ->
                if (!showMenu) {
                    val dy = (event.verticalScrollPixels * 1.5f).toInt()
                    runCatching {
                        session.loadUri("javascript:window.scrollBy(0,$dy);void(0);")
                    }
                    true
                } else {
                    false
                }
            }
            .focusRequester(focusRequester)
            .focusable()
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                GeckoView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setSession(session)
                    geckoViewRef = this
                }
            }
        )

        // 下部中央のフローティングメニューボタン
        if (!showMenu) {
            Button(
                onClick = { showMenu = true },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .size(40.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = Color(0xCC1F2937),
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "メニュー",
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // オーバーレイ操作パネル
        if (showMenu) {
            val menuListState = rememberScalingLazyListState()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xEB000000))
            ) {
                ScalingLazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = menuListState,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = currentTitle,
                                style = MaterialTheme.typography.caption1,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentUrl,
                                fontSize = 10.sp,
                                color = Color.LightGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // ナビゲーション行（戻る・更新・進む）
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    session.goBack()
                                    showMenu = false
                                },
                                enabled = canGoBack,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                            }
                            Button(
                                onClick = {
                                    session.reload()
                                    showMenu = false
                                },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "更新")
                            }
                            Button(
                                onClick = {
                                    session.goForward()
                                    showMenu = false
                                },
                                enabled = canGoForward,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "進む")
                            }
                        }
                    }

                    item {
                        Chip(
                            onClick = {
                                scope.launch {
                                    val ok = WearSyncClient.sendCredentialRequest(
                                        context,
                                        currentUrl,
                                        currentTitle
                                    )
                                    val msg = if (ok) {
                                        "スマホにログイン入力をリクエストしました"
                                    } else {
                                        "スマホに接続できません"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                                showMenu = false
                            },
                            label = { Text("スマホでログイン入力") },
                            icon = { Icon(Icons.Default.Password, contentDescription = null) },
                            colors = ChipDefaults.primaryChipColors(),
                            modifier = Modifier.fillMaxWidth(0.92f)
                        )
                    }

                    item {
                        Chip(
                            onClick = {
                                scope.launch {
                                    val ok = WearSyncClient.sendCredentialRequest(
                                        context,
                                        currentUrl,
                                        "文字入力: $currentTitle"
                                    )
                                    val msg = if (ok) {
                                        "スマホの「ログイン・文字入力」から送信できます"
                                    } else {
                                        "スマホに接続できません"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                                showMenu = false
                            },
                            label = { Text("スマホで文字入力") },
                            icon = { Icon(Icons.Default.Keyboard, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(0.92f)
                        )
                    }

                    item {
                        Chip(
                            onClick = {
                                scope.launch {
                                    BookmarkRepository.addOrUpdateBookmark(
                                        context,
                                        currentTitle,
                                        currentUrl
                                    )
                                    Toast.makeText(context, "ブックマークに追加しました", Toast.LENGTH_SHORT).show()
                                }
                                showMenu = false
                            },
                            label = { Text("ブックマークに追加") },
                            icon = { Icon(Icons.Default.BookmarkAdd, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(0.92f)
                        )
                    }

                    item {
                        Chip(
                            onClick = {
                                showMenu = false
                                onOpenBookmarks()
                            },
                            label = { Text("ブックマーク一覧") },
                            icon = { Icon(Icons.Default.Bookmarks, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(0.92f)
                        )
                    }

                    // ズーム調整
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    textZoom = (textZoom - 10).coerceAtLeast(50)
                                    runCatching {
                                        session.loadUri("javascript:document.documentElement.style.zoom='${textZoom}%';void(0);")
                                    }
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "縮小")
                            }
                            Text("${textZoom}%", style = MaterialTheme.typography.caption1)
                            Button(
                                onClick = {
                                    textZoom = (textZoom + 10).coerceAtMost(150)
                                    runCatching {
                                        session.loadUri("javascript:document.documentElement.style.zoom='${textZoom}%';void(0);")
                                    }
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "拡大")
                            }
                        }
                    }

                    item {
                        Chip(
                            onClick = {
                                desktopMode = !desktopMode
                                session.settings.userAgentMode = if (desktopMode) {
                                    GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                                } else {
                                    GeckoSessionSettings.USER_AGENT_MODE_MOBILE
                                }
                                session.reload()
                                showMenu = false
                            },
                            label = { Text(if (desktopMode) "モバイル表示に切替" else "PC版表示に切替") },
                            icon = { Icon(Icons.Default.Computer, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(0.92f)
                        )
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showMenu = false },
                                colors = ButtonDefaults.secondaryButtonColors(),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "閉じる")
                            }
                            Chip(
                                onClick = onExitApp,
                                label = { Text("終了") },
                                colors = ChipDefaults.secondaryChipColors()
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    LaunchedEffect(showMenu) {
        if (!showMenu) {
            focusRequester.requestFocus()
        }
    }
}
