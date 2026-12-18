package com.example.tingxie

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import org.json.JSONObject
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var webView: WebView
    private lateinit var assetLoader: WebViewAssetLoader
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: Triple<String, String, Pair<Float, String>>? = null
    private val createBackupRequest = 4101
    private val openBackupRequest = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = false
        webView.settings.allowContentAccess = false
        webView.addJavascriptInterface(AppBridge(), "AndroidBridge")
        webView.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) =
                assetLoader.shouldInterceptRequest(request.url)
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                request.url.host != "appassets.androidplatform.net"
        }
        setContentView(webView)
        webView.loadUrl("https://appassets.androidplatform.net/assets/index.html")
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (!ttsReady) {
            pendingSpeech?.let { notifySpeechDone(it.third.second) }
            pendingSpeech = null
            runOnUiThread { android.widget.Toast.makeText(this, "系统语音引擎初始化失败，请检查手机文字转语音设置", android.widget.Toast.LENGTH_LONG).show() }
            return
        }
        if (ttsReady) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { notifySpeechDone(utteranceId) }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { notifySpeechDone(utteranceId) }
                override fun onStop(utteranceId: String?, interrupted: Boolean) { notifySpeechDone(utteranceId) }
            })
            pendingSpeech?.let { speakNow(it.first, it.second, it.third.first, it.third.second); pendingSpeech = null }
        }
    }

    private fun notifySpeechDone(id: String?) {
        if (id == null || !::webView.isInitialized) return
        runOnUiThread { webView.evaluateJavascript("window.onNativeSpeechDone(${JSONObject.quote(id)})", null) }
    }

    private fun speakNow(text: String, lang: String, rate: Float, id: String) {
        val engine = tts ?: run { notifySpeechDone(id); return }
        val locale = if (lang == "en") Locale.US else Locale.SIMPLIFIED_CHINESE
        val result = engine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            notifySpeechDone(id); return
        }
        engine.setSpeechRate(rate.coerceIn(0.5f, 1.2f))
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    inner class AppBridge {
        @JavascriptInterface fun speak(text: String, lang: String, rate: Double, id: String) {
            runOnUiThread {
                if (!ttsReady) pendingSpeech = Triple(text, lang, Pair(rate.toFloat(), id))
                else speakNow(text, lang, rate.toFloat(), id)
            }
        }
        @JavascriptInterface fun stopSpeech() { runOnUiThread { tts?.stop(); pendingSpeech = null } }
        @JavascriptInterface fun setKeepScreenOn(enabled: Boolean) {
            runOnUiThread {
                if (enabled) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        @JavascriptInterface fun saveBackup(json: String) {
            runOnUiThread {
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"
                    putExtra(Intent.EXTRA_TITLE, "字词听写备份.json")
                }
                backupContent = json
                startActivityForResult(intent, createBackupRequest)
            }
        }
        @JavascriptInterface fun openBackup() {
            runOnUiThread {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivityForResult(intent, openBackupRequest)
            }
        }
    }

    private var backupContent: String? = null

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != Activity.RESULT_OK || data?.data == null) return
        val uri = data.data!!
        when (requestCode) {
            createBackupRequest -> {
                val content = backupContent ?: return
                contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(content) }
                backupContent = null
            }
            openBackupRequest -> {
                val content = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: return
                webView.evaluateJavascript("window.onNativeBackupLoaded(${JSONObject.quote(content)})", null)
            }
        }
    }

    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        tts?.stop(); tts?.shutdown(); tts = null
        super.onDestroy()
    }
}
