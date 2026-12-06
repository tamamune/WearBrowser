package com.wearbrowser.app.browser

import android.content.Context
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

/**
 * アプリプロセス内で単一の GeckoRuntime を保持するホルダー。
 * Wear OS (Pixel Watch) では標準 WebView が無効化されているため GeckoView を使用する。
 */
object GeckoRuntimeHolder {
    @Volatile
    private var runtime: GeckoRuntime? = null

    fun getOrCreate(context: Context): GeckoRuntime {
        return runtime ?: synchronized(this) {
            runtime ?: GeckoRuntime.create(
                context.applicationContext,
                GeckoRuntimeSettings.Builder()
                    .javaScriptEnabled(true)
                    .automaticFontSizeAdjustment(true)
                    .build()
            ).also { runtime = it }
        }
    }
}
