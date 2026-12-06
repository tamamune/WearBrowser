package com.wearbrowser.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Password
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.wearbrowser.app.data.CredentialVault
import com.wearbrowser.app.data.MobileBookmarkRepository
import com.wearbrowser.app.data.MobileWearClient
import com.wearbrowser.app.service.MobileEventBus
import com.wearbrowser.app.ui.BookmarksTab
import com.wearbrowser.app.ui.CredentialsTab
import com.wearbrowser.app.ui.InstallTab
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

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MobileBookmarkRepository.init(this)
        CredentialVault.init(this)
        requestNotificationPermissionIfNeeded()
        handleIntent(intent)

        lifecycleScope.launch {
            MobileBookmarkRepository.syncWithWatch(this@MainActivity)
        }

        setContent {
            MaterialTheme {
                val scope = rememberCoroutineScope()
                var currentTab by selectedTabState
                var connectedWatchName by remember { mutableStateOf<String?>(null) }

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
                    topBar = {
                        TopAppBar(title = { Text("WearBrowser") })
                    },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = currentTab == TAB_BOOKMARKS,
                                onClick = { currentTab = TAB_BOOKMARKS },
                                icon = { Icon(Icons.Default.Bookmarks, contentDescription = null) },
                                label = { Text("ブックマーク") }
                            )
                            NavigationBarItem(
                                selected = currentTab == TAB_CREDENTIALS,
                                onClick = { currentTab = TAB_CREDENTIALS },
                                icon = { Icon(Icons.Default.Password, contentDescription = null) },
                                label = { Text("ログイン入力") }
                            )
                            NavigationBarItem(
                                selected = currentTab == TAB_INSTALL,
                                onClick = { currentTab = TAB_INSTALL },
                                icon = { Icon(Icons.Default.InstallMobile, contentDescription = null) },
                                label = { Text("Watch導入") }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (currentTab) {
                            TAB_BOOKMARKS -> BookmarksTab(
                                connectedWatchName = connectedWatchName,
                                onRefreshConnection = { refreshWatchConnection() }
                            )
                            TAB_CREDENTIALS -> CredentialsTab()
                            TAB_INSTALL -> InstallTab()
                        }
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
