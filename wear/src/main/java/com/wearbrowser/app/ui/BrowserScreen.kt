package com.wearbrowser.app.ui

import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.wearbrowser.app.browser.CredentialFiller
import com.wearbrowser.app.browser.GeckoRuntimeHolder
import com.wearbrowser.app.data.BookmarkRepository
import com.wearbrowser.app.data.WearSyncClient
import com.wearbrowser.app.service.WearEventBus
import com.wearbrowser.app.ui.theme.WearPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import java.util.concurrent.atomic.AtomicInteger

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
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var currentUrl by remember { mutableStateOf(initialUrl) }
    var currentTitle by remember { mutableStateOf("読み込み中...") }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var textZoom by remember { mutableIntStateOf(85) }
    var desktopMode by remember { mutableStateOf(false) }

    // 長時間放置後の自動復帰用状態
    var lastSessionState by remember { mutableStateOf<GeckoSession.SessionState?>(null) }
    var needsRecovery by remember { mutableStateOf(false) }
    var isResumed by remember { mutableStateOf(true) }
    var recoveryCount by remember { mutableIntStateOf(0) }
    var lastRecoveryTimeMs by remember { mutableStateOf(0L) }

    // ロータリースクロールのバッチ処理用
    val pendingScrollY = remember { AtomicInteger(0) }
    var scrollJob by remember { mutableStateOf<Job?>(null) }

    var geckoViewRef by remember { mutableStateOf<GeckoView?>(null) }
    val focusRequester = remember { FocusRequester() }

    val runtime = remember { GeckoRuntimeHolder.getOrCreate(context) }

    lateinit var session: GeckoSession

    fun recoverSession() {
        val now = System.currentTimeMillis()
        if (now - lastRecoveryTimeMs > 10_000L) {
            recoveryCount = 0
        }
        if (recoveryCount >= 3) {
            Toast.makeText(context, "再読み込みしてください", Toast.LENGTH_SHORT).show()
            return
        }
        recoveryCount++
        lastRecoveryTimeMs = now
        needsRecovery = false

        runCatching {
            val activeRuntime = GeckoRuntimeHolder.getOrCreate(context)
            if (!session.isOpen) {
                session.open(activeRuntime)
            }
            geckoViewRef?.let { view ->
                if (view.session !== session) {
                    view.setSession(session)
                }
            }
            session.setActive(true)
            session.setFocused(!showMenu)
            session.setPriorityHint(GeckoSession.PRIORITY_HIGH)
            val saved = lastSessionState
            if (saved != null) {
                session.restoreState(saved)
            } else {
                session.loadUri(currentUrl)
            }
        }
    }

    session = remember {
        GeckoSession(
            GeckoSessionSettings.Builder()
                .useTrackingProtection(true)
                .suspendMediaWhenInactive(true)
                .fullAccessibilityTree(false)
                .build()
        ).apply {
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

                override fun onKill(session: GeckoSession) {
                    needsRecovery = true
                    if (isResumed) {
                        recoverSession()
                    }
                }

                override fun onCrash(session: GeckoSession) {
                    needsRecovery = true
                    if (isResumed) {
                        recoverSession()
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

                override fun onSessionStateChange(
                    session: GeckoSession,
                    sessionState: GeckoSession.SessionState
                ) {
                    lastSessionState = sessionState
                }
            }
            open(runtime)
            setPriorityHint(GeckoSession.PRIORITY_HIGH)
            loadUri(initialUrl)
        }
    }

    // ライフサイクル連動（バックグラウンド放置中の省電力・再開時の自動復帰）
    DisposableEffect(lifecycleOwner, session) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    if (needsRecovery || !session.isOpen) {
                        recoverSession()
                    } else {
                        runCatching {
                            geckoViewRef?.let { view ->
                                if (view.session !== session) {
                                    view.setSession(session)
                                }
                            }
                            session.setActive(true)
                            session.setFocused(!showMenu)
                            session.setPriorityHint(GeckoSession.PRIORITY_HIGH)
                        }
                    }
                }

                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    isResumed = false
                    runCatching {
                        session.setFocused(false)
                        session.setActive(false)
                        session.setPriorityHint(GeckoSession.PRIORITY_DEFAULT)
                    }
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(session) {
        onDispose {
            scrollJob?.cancel()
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
            .background(WearPalette.Background)
            .onRotaryScrollEvent { event ->
                if (!showMenu) {
                    val dy = (event.verticalScrollPixels * 1.5f).toInt()
                    pendingScrollY.addAndGet(dy)
                    if (scrollJob?.isActive != true) {
                        scrollJob = scope.launch {
                            delay(48)
                            val delta = pendingScrollY.getAndSet(0)
                            if (delta != 0) {
                                runCatching {
                                    session.loadUri("javascript:window.scrollBy(0,$delta);void(0);")
                                }
                            }
                        }
                    }
                    true
                } else {
                    false
                }
            }
            .focusRequester(focusRequester)
            .focusable()
    ) {
        GeckoViewHost(
            session = session,
            onViewReady = { geckoViewRef = it }
        )

        // ページ読み込み中の控えめな上部ピルインジケーター
        AnimatedVisibility(
            visible = isLoading && !showMenu,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xD9141418))
                    .border(BorderStroke(1.dp, WearPalette.Border), RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    indicatorColor = WearPalette.PrimaryLight,
                    trackColor = WearPalette.Border
                )
            }
        }

        // 下部中央のグラス風フローティングメニューボタン
        if (!showMenu) {
            Button(
                onClick = { showMenu = true },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .size(40.dp)
                    .border(BorderStroke(1.dp, WearPalette.Border), CircleShape),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = Color(0xD9141418),
                    contentColor = WearPalette.PrimaryLight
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
        AnimatedVisibility(
            visible = showMenu,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val menuListState = rememberScalingLazyListState()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF0050508))
            ) {
                ScalingLazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = menuListState,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .padding(top = 12.dp, bottom = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(WearPalette.Surface)
                                .border(BorderStroke(1.dp, WearPalette.Border), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = currentTitle,
                                style = MaterialTheme.typography.caption1,
                                fontWeight = FontWeight.SemiBold,
                                color = WearPalette.OnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentUrl,
                                fontSize = 10.sp,
                                color = WearPalette.Muted,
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
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = WearPalette.SurfaceElevated,
                                    contentColor = WearPalette.OnSurface
                                ),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                            }
                            Button(
                                onClick = {
                                    if (!session.isOpen || needsRecovery) {
                                        recoveryCount = 0
                                        recoverSession()
                                    } else {
                                        session.reload()
                                    }
                                    showMenu = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = WearPalette.Primary,
                                    contentColor = Color.White
                                ),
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
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = WearPalette.SurfaceElevated,
                                    contentColor = WearPalette.OnSurface
                                ),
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
                            label = { Text("スマホでログイン入力", fontWeight = FontWeight.SemiBold) },
                            icon = { Icon(Icons.Default.Password, contentDescription = null) },
                            colors = ChipDefaults.primaryChipColors(
                                backgroundColor = WearPalette.Primary,
                                contentColor = Color.White
                            ),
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
                                        "スマホの「ログイン」タブから送信できます"
                                    } else {
                                        "スマホに接続できません"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                                showMenu = false
                            },
                            label = { Text("スマホで文字入力") },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Keyboard,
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
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.BookmarkAdd,
                                    contentDescription = null,
                                    tint = WearPalette.PrimaryLight
                                )
                            },
                            colors = ChipDefaults.chipColors(
                                backgroundColor = WearPalette.Surface,
                                contentColor = WearPalette.OnSurface
                            ),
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
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Bookmarks,
                                    contentDescription = null,
                                    tint = WearPalette.PrimaryLight
                                )
                            },
                            colors = ChipDefaults.chipColors(
                                backgroundColor = WearPalette.Surface,
                                contentColor = WearPalette.OnSurface
                            ),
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
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = WearPalette.SurfaceElevated,
                                    contentColor = WearPalette.OnSurface
                                ),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "縮小")
                            }
                            Text(
                                text = "${textZoom}%",
                                style = MaterialTheme.typography.caption1,
                                color = WearPalette.OnSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            Button(
                                onClick = {
                                    textZoom = (textZoom + 10).coerceAtMost(150)
                                    runCatching {
                                        session.loadUri("javascript:document.documentElement.style.zoom='${textZoom}%';void(0);")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = WearPalette.SurfaceElevated,
                                    contentColor = WearPalette.OnSurface
                                ),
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
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Computer,
                                    contentDescription = null,
                                    tint = WearPalette.Muted
                                )
                            },
                            colors = ChipDefaults.chipColors(
                                backgroundColor = WearPalette.Surface,
                                contentColor = WearPalette.OnSurface
                            ),
                            modifier = Modifier.fillMaxWidth(0.92f)
                        )
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showMenu = false },
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = WearPalette.SurfaceElevated,
                                    contentColor = WearPalette.OnSurface
                                ),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "閉じる")
                            }
                            Chip(
                                onClick = onExitApp,
                                label = { Text("終了", color = WearPalette.Destructive) },
                                colors = ChipDefaults.chipColors(
                                    backgroundColor = WearPalette.DestructiveSurface,
                                    contentColor = WearPalette.Destructive
                                )
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    LaunchedEffect(showMenu) {
        if (showMenu) {
            runCatching { session.setFocused(false) }
        } else {
            runCatching { session.setFocused(true) }
            focusRequester.requestFocus()
        }
    }
}

/**
 * GeckoView をホストする独立 Composable（不要な再コンポジションを抑制する）。
 */
@Composable
private fun GeckoViewHost(
    session: GeckoSession,
    onViewReady: (GeckoView) -> Unit
) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            GeckoView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                coverUntilFirstPaint(0xFF0A0A0D.toInt())
                setSession(session)
                onViewReady(this)
            }
        }
    )
}
