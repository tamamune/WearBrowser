package com.wearbrowser.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.wearbrowser.app.data.BookmarkRepository
import com.wearbrowser.app.service.WearEventBus
import com.wearbrowser.app.ui.BookmarkListScreen
import com.wearbrowser.app.ui.BrowserScreen
import com.wearbrowser.app.ui.theme.WearBrowserTheme
import kotlinx.coroutines.launch

/**
 * Pixel Watch 用ブラウザのメインアクティビティ。
 */
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_URL = "extra_open_url"
    }

    private var pendingUrlState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BookmarkRepository.init(this)
        lifecycleScope.launch {
            BookmarkRepository.syncFromDataLayer(this@MainActivity)
        }
        handleIntent(intent)

        setContent {
            WearBrowserTheme {
                var activeUrl by rememberSaveable { mutableStateOf<String?>(pendingUrlState.value) }

                LaunchedEffect(pendingUrlState.value) {
                    val incoming = pendingUrlState.value
                    if (!incoming.isNullOrBlank()) {
                        activeUrl = incoming
                    }
                }

                LaunchedEffect(Unit) {
                    WearEventBus.openUrlEvents.collect { url ->
                        activeUrl = url
                    }
                }

                val current = activeUrl
                if (current == null) {
                    BookmarkListScreen(
                        onOpenUrl = { url -> activeUrl = url }
                    )
                } else {
                    BrowserScreen(
                        initialUrl = current,
                        onOpenBookmarks = { activeUrl = null },
                        onExitApp = { finish() }
                    )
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
        val url = intent?.getStringExtra(EXTRA_OPEN_URL)
        if (!url.isNullOrBlank()) {
            pendingUrlState.value = url
        }
    }
}
