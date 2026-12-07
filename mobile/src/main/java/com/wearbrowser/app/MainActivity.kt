package com.wearbrowser.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Password
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.wearbrowser.app.data.CredentialVault
import com.wearbrowser.app.data.MobileBookmarkRepository
import com.wearbrowser.app.data.MobileWearClient
import com.wearbrowser.app.service.MobileEventBus
import com.wearbrowser.app.ui.BookmarksTab
import com.wearbrowser.app.ui.CredentialsTab
import com.wearbrowser.app.ui.InstallTab
import com.wearbrowser.app.ui.components.FloatingNavItem
import com.wearbrowser.app.ui.components.FloatingPillNavBar
import com.wearbrowser.app.ui.components.StatusPill
import com.wearbrowser.app.ui.theme.WearBrowserTheme
import com.wearbrowser.shared.UrlUtils
import kotlinx.coroutines.launch

/**
 * スマホ側コンパニオンアプリのメインアクティビティ。
 */
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val TAB_BOOKMARKS = 0
        const val TAB_CREDENTIALS = 1
        const val TAB_INSTALL = 2
    }

    private var selectedTabState = mutableIntStateOf(TAB_BOOKMARKS)

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 許可結果は任意 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        MobileBookmarkRepository.init(this)
        CredentialVault.init(this)
        requestNotificationPermissionIfNeeded()
        handleIntent(intent)

        lifecycleScope.launch {
            MobileBookmarkRepository.syncWithWatch(this@MainActivity)
        }

        setContent {
            WearBrowserTheme {
                val scope = rememberCoroutineScope()
                var currentTab by selectedTabState
                var connectedWatchName by remember { mutableStateOf<String?>(null) }

                val navItems = remember {
                    listOf(
                        FloatingNavItem("ブックマーク", Icons.Default.Bookmarks),
                        FloatingNavItem("ログイン", Icons.Default.Password),
                        FloatingNavItem("Watch導入", Icons.Default.InstallMobile)
                    )
                }

                fun refreshWatchConnection() {
                    scope.launch {
                        val nodes = MobileWearClient.getConnectedNodes(this@MainActivity)
                        connectedWatchName = nodes.firstOrNull()?.displayName
                    }
                }

                LaunchedEffect(Unit) {
                    refreshWatchConnection()
                    MobileEventBus.pongEvents.collect {
                        Toast.makeText(
                            this@MainActivity,
                            "Pixel Watch との双方向通信を確認しました！",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    topBar = {
                        WearBrowserTopBar(connectedWatchName = connectedWatchName)
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding())
                    ) {
                        Crossfade(
                            targetState = currentTab,
                            label = "tab_crossfade"
                        ) { tab ->
                            when (tab) {
                                TAB_BOOKMARKS -> BookmarksTab(
                                    connectedWatchName = connectedWatchName,
                                    onRefreshConnection = { refreshWatchConnection() }
                                )
                                TAB_CREDENTIALS -> CredentialsTab()
                                TAB_INSTALL -> InstallTab()
                            }
                        }

                        FloatingPillNavBar(
                            items = navItems,
                            selectedIndex = currentTab,
                            onSelect = { currentTab = it },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val tab = intent.getIntExtra(EXTRA_OPEN_TAB, -1)
        if (tab in TAB_BOOKMARKS..TAB_INSTALL) {
            selectedTabState.intValue = tab
        }
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                val url = UrlUtils.normalizeInputToUrl(sharedText)
                lifecycleScope.launch {
                    val ok = MobileWearClient.sendOpenUrl(this@MainActivity, url)
                    Toast.makeText(
                        this@MainActivity,
                        if (ok) "共有 URL を Watch で開きました" else "Watch に送信できませんでした",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

/**
 * ブランドアイコンと Watch 接続ステータスバッジを備えたトップヘッダー。
 */
@Composable
private fun WearBrowserTopBar(connectedWatchName: String?) {
    val extended = WearBrowserTheme.extendedColors
    val isConnected = connectedWatchName != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "WearBrowser",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            StatusPill(
                text = if (isConnected) "Connected" else "Offline",
                dotColor = if (isConnected) extended.success else extended.warning,
                containerColor = if (isConnected) extended.successContainer else extended.warningContainer,
                contentColor = if (isConnected) extended.success else extended.warning,
                borderColor = if (isConnected) extended.successBorder else extended.warningBorder,
                pulsing = isConnected
            )
        }
        HorizontalDivider(color = extended.border, thickness = 1.dp)
    }
}
