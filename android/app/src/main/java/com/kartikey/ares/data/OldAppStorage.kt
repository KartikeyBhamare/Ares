package com.kartikey.ares.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * Reads the history the old Ares app (a web page shown in a WebView) left on this phone.
 *
 * This only finds anything when the new app was installed as an update over the old one,
 * signed with the same key, so the old app's WebView storage is still in place.
 */
object OldAppStorage {

    /** The old app's saved log as raw JSON, or null when there is none. Must run on the main thread. */
    suspend fun read(context: Context): String? {
        // No WebView data folder means the old app never ran here; skip starting a WebView.
        if (!File(context.applicationInfo.dataDir, "app_webview").exists()) return null
        return withTimeoutOrNull(15_000) { readWithWebView(context.applicationContext) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun readWithWebView(context: Context): String? = suspendCancellableCoroutine { cont ->
        val web = WebView(context)
        val finished = AtomicBoolean(false)
        fun finish(value: String?) {
            if (!finished.compareAndSet(false, true)) return
            Handler(Looper.getMainLooper()).post { web.destroy() }
            if (cont.isActive) cont.resume(value)
        }
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                view.evaluateJavascript("localStorage.getItem('${LegacyHistory.STORAGE_KEY}')") { result ->
                    finish(decodeJsResult(result))
                }
            }
        }
        cont.invokeOnCancellation { finish(null) }
        // Same address the old app used, so the page sees the same localStorage.
        web.loadUrl("file:///android_asset/index.html")
    }

    /** evaluateJavascript hands back a JSON literal: `null` or a quoted string. */
    internal fun decodeJsResult(result: String?): String? {
        if (result == null || result == "null") return null
        return runCatching { JSONArray("[$result]").optString(0, "") }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}
