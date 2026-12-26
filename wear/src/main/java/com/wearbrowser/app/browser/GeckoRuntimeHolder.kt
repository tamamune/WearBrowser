package com.wearbrowser.app.browser

import android.content.Context
import org.mozilla.geckoview.ContentBlocking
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
                    // 省メモリ・軽量化設定（Wear OS 向け）
                    .consoleOutput(false)
                    .debugLogging(false)
                    .remoteDebuggingEnabled(false)
                    .extensionsProcessEnabled(false)
                    .extensionsWebAPIEnabled(false)
                    .webManifest(false)
                    .loginAutofillEnabled(false)
                    .translationsOfferPopup(false)
                    .glMsaaLevel(0)
                    .useMaxScreenDepth(false)
                    .contentBlocking(
                        ContentBlocking.Settings.Builder()
                            .antiTracking(ContentBlocking.AntiTracking.DEFAULT)
                            .safeBrowsing(ContentBlocking.SafeBrowsing.NONE)
                            .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.DEFAULT)
                            .build()
                    )
                    .build()
            ).also { created ->
                created.delegate = GeckoRuntime.Delegate {
                    synchronized(this) {
                        runtime = null
                    }
                }
                runtime = created
            }
        }
    }
}
