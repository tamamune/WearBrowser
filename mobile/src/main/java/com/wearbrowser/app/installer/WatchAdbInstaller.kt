package com.wearbrowser.app.installer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.io.File
import java.io.FileOutputStream
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/**
 * スマホに同梱された Watch 用 APK を、ワイヤレスデバッグ (ADB over Wi-Fi) 経由で
 * Pixel Watch に直接インストール、または APK として書き出し・共有するインストーラ。
 */
object WatchAdbInstaller {
    private const val EMBEDDED_APK_ASSET = "wear-browser-watch.apk"
    private const val KEY_FILE_NAME = "adb_private_key.pkcs8"
    private const val CERT_FILE_NAME = "adb_public_cert.der"

    private class WearAdbConnectionManager(context: Context) : AbsAdbConnectionManager() {
        private val appContext = context.applicationContext
        private val keyPairCert by lazy { loadOrCreateKeyPairAndCert(appContext) }

        init {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { HiddenApiBypass.addHiddenApiExemptions("") }
            }
            api = Build.VERSION.SDK_INT
            setTimeout(30, TimeUnit.SECONDS)
            setThrowOnUnauthorised(true)
        }

        override fun getPrivateKey(): PrivateKey = keyPairCert.first

        override fun getCertificate(): Certificate = keyPairCert.second

        override fun getDeviceName(): String = "WearBrowserPhone"
    }

    @Volatile
    private var managerInstance: WearAdbConnectionManager? = null

    private fun getManager(context: Context): WearAdbConnectionManager {
        return managerInstance ?: synchronized(this) {
            managerInstance ?: WearAdbConnectionManager(context).also { managerInstance = it }
        }
    }

    /**
     * Pixel Watch の「ワイヤレスデバッグ」ペアリングを実行する。
     */
    suspend fun pair(
        context: Context,
        host: String,
        pairingPort: Int,
        pairingCode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedHost = host.trim()
        val trimmedCode = pairingCode.trim()
        if (trimmedHost.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Watch の IP アドレスを入力してください。"))
        }
        if (pairingPort !in 1..65535) {
            return@withContext Result.failure(IllegalArgumentException("ペアリングポートが不正です: $pairingPort"))
        }
        if (trimmedCode.length != 6 || trimmedCode.any { !it.isDigit() }) {
            return@withContext Result.failure(IllegalArgumentException("6桁の数字のペアリングコードを入力してください。"))
        }
        runCatching {
            val manager = getManager(context)
            val ok = manager.pair(trimmedHost, pairingPort, trimmedCode)
            if (!ok) {
                error("ペアリングに失敗しました。IP・ポート・6桁コードを確認してください。")
            }
            "ペアリングに成功しました ($trimmedHost:$pairingPort)"
        }.recoverCatching { e ->
            throw IllegalStateException("ペアリングエラー (${e.javaClass.simpleName}): ${e.message ?: "詳細なし"}", e)
        }
    }

    /**
     * 同梱された wear-browser-watch.apk を Pixel Watch へ直接インストールする。
     */
    suspend fun installEmbeddedWatchApk(
        context: Context,
        host: String,
        connectPort: Int,
        onLog: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedHost = host.trim()
        if (trimmedHost.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Watch の IP アドレスを入力してください。"))
        }
        if (connectPort !in 1..65535) {
            return@withContext Result.failure(IllegalArgumentException("接続ポートが不正です: $connectPort"))
        }

        suspend fun emitLog(msg: String) {
            withContext(Dispatchers.Main.immediate) { onLog(msg) }
        }

        val tempApk = File(context.cacheDir, EMBEDDED_APK_ASSET)
        runCatching {
            emitLog("同梱 APK を展開中...")
            context.assets.open(EMBEDDED_APK_ASSET).use { input ->
                FileOutputStream(tempApk).use { output ->
                    input.copyTo(output)
                }
            }
            val apkSize = tempApk.length()
            val totalMb = apkSize / (1024f * 1024f)
            emitLog("Watch ($trimmedHost:$connectPort) へ ADB 接続中...")

            val manager = getManager(context)
            runCatching { manager.disconnect() }
            val connected = manager.connect(trimmedHost, connectPort)
            if (!connected) {
                error("Watch への ADB 接続に失敗しました。IP・接続ポート・ペアリング状態を確認してください。")
            }

            // libadb-android の AdbStream.write は 1 回ごとに ACK 待ちになるため、
            // 接続の maxData に合わせたチャンクサイズで送信して往復回数を最小化する
            val maxData = runCatching { manager.adbConnection?.maxData }.getOrNull() ?: (64 * 1024)
            val bufferSize = maxData.coerceIn(16 * 1024, 1024 * 1024)
            emitLog(String.format("APK を転送中 (0%% / %.1f MB, chunk=%d KB)...", totalMb, bufferSize / 1024))

            val stream = manager.openStream("exec:cmd package install -r -S $apkSize")
            val resultText = try {
                coroutineScope {
                    // 転送途中で Watch 側がエラー応答を返してストリームを閉じるケースに備え、
                    // 書き込みと並行して出力を読み取る
                    val readJob = async(Dispatchers.IO) {
                        val responseBytes = StringBuilder()
                        val readBuf = ByteArray(4096)
                        stream.openInputStream().use { input ->
                            while (true) {
                                val read = input.read(readBuf)
                                if (read <= 0) break
                                responseBytes.append(String(readBuf, 0, read, StandardCharsets.UTF_8))
                            }
                        }
                        responseBytes.toString().trim()
                    }

                    val writeError = runCatching {
                        stream.openOutputStream().use { out ->
                            tempApk.inputStream().use { input ->
                                val buffer = ByteArray(bufferSize)
                                var sent = 0L
                                var lastReportedPercent = 0
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    out.write(buffer, 0, read)
                                    sent += read
                                    val percent = ((sent * 100L) / apkSize).toInt().coerceIn(0, 100)
                                    if (percent >= lastReportedPercent + 5 || percent == 100) {
                                        lastReportedPercent = percent
                                        val sentMb = sent / (1024f * 1024f)
                                        emitLog(String.format("APK を転送中 (%d%% / %.1f MB / %.1f MB)...", percent, sentMb, totalMb))
                                    }
                                }
                                out.flush()
                            }
                        }
                    }.exceptionOrNull()

                    if (writeError != null) {
                        val partialResponse = withTimeoutOrNull(5000) {
                            runCatching { readJob.await() }.getOrNull()
                        }.orEmpty()
                        val detail = if (partialResponse.isNotEmpty()) {
                            "Watch 応答: $partialResponse / 通信エラー (${writeError.javaClass.simpleName}): ${writeError.message}"
                        } else {
                            "APK 転送エラー (${writeError.javaClass.simpleName}): ${writeError.message}"
                        }
                        error(detail)
                    }

                    emitLog("Watch 側でインストール処理中...")
                    withTimeoutOrNull(120_000) {
                        readJob.await()
                    } ?: error("インストール応答がタイムアウトしました (120秒)")
                }
            } finally {
                runCatching { stream.close() }
            }

            emitLog("Watch 応答: $resultText")
            if (!resultText.contains("Success", ignoreCase = true)) {
                error("インストールに失敗しました: ${resultText.ifBlank { "(応答なし)" }}")
            }
            "Pixel Watch へのインストールが完了しました！"
        }.recoverCatching { e ->
            if (e is IllegalStateException && !e.message.isNullOrBlank()) {
                throw e
            }
            throw IllegalStateException("インストールエラー (${e.javaClass.simpleName}): ${e.message ?: "詳細なし"}", e)
        }.also {
            runCatching { tempApk.delete() }
        }
    }

    /**
     * 同梱 APK をスマホの「ダウンロード」フォルダに書き出す。
     */
    suspend fun exportWatchApkToDownloads(context: Context): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, "WearBrowser-watch.apk")
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                ?: error("ダウンロードフォルダへの保存先作成に失敗しました")

            resolver.openOutputStream(uri)?.use { out ->
                context.assets.open(EMBEDDED_APK_ASSET).use { input ->
                    input.copyTo(out)
                }
            } ?: error("APK の書き込みに失敗しました")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }
            uri
        }
    }

    /**
     * 他アプリ（Wear Installer 等）へ共有するための FileProvider URI を生成する。
     */
    suspend fun getShareableWatchApkUri(context: Context): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "shared_apks").apply { mkdirs() }
            val outFile = File(dir, "WearBrowser-watch.apk")
            context.assets.open(EMBEDDED_APK_ASSET).use { input ->
                FileOutputStream(outFile).use { out ->
                    input.copyTo(out)
                }
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        }
    }

    private fun loadOrCreateKeyPairAndCert(context: Context): Pair<PrivateKey, Certificate> {
        val keyFile = File(context.filesDir, KEY_FILE_NAME)
        val certFile = File(context.filesDir, CERT_FILE_NAME)

        if (keyFile.exists() && certFile.exists()) {
            val keyBytes = keyFile.readBytes()
            val privateKey = KeyFactory.getInstance("RSA")
                .generatePrivate(PKCS8EncodedKeySpec(keyBytes))
            val cert = certFile.inputStream().use {
                CertificateFactory.getInstance("X.509").generateCertificate(it)
            }
            return privateKey to cert
        }

        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048)
        val keyPair = kpg.generateKeyPair()

        val now = System.currentTimeMillis()
        val notBefore = Date(now - 24L * 60 * 60 * 1000)
        val notAfter = Date(now + 10L * 365 * 24 * 60 * 60 * 1000)
        val subject = X500Name("CN=WearBrowserPhone")
        val certBuilder = JcaX509v3CertificateBuilder(
            subject,
            BigInteger.valueOf(now),
            notBefore,
            notAfter,
            subject,
            keyPair.public
        )
        val signer = JcaContentSignerBuilder("SHA256withRSA").build(keyPair.private)
        val cert = JcaX509CertificateConverter().getCertificate(certBuilder.build(signer))

        keyFile.writeBytes(keyPair.private.encoded)
        certFile.writeBytes(cert.encoded)
        return keyPair.private to cert
    }
}
