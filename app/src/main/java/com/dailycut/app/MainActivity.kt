package com.dailycut.app

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    private val alertReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            notifyWebViewOfAlerts()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
        }

        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                notifyWebViewOfAlerts()
            }
        }

        webView.addJavascriptInterface(DailyCutBridge(), "DailyCutNative")
        webView.loadUrl("file:///android_asset/index.html")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript(
                    "(function(){ return window.handleAndroidBack ? window.handleAndroidBack() : false; })()"
                ) { result ->
                    if (result != "true") {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(AlertListenerService.ACTION_NEW_ALERT)
        ContextCompat.registerReceiver(
            this,
            alertReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        notifyWebViewOfAlerts()
    }

    override fun onPause() {
        super.onPause()
        try {
            unregisterReceiver(alertReceiver)
        } catch (_: Exception) {
        }
    }

    private fun notifyWebViewOfAlerts() {
        runOnUiThread {
            webView.evaluateJavascript(
                "window.onNativeAlertArrived && window.onNativeAlertArrived();",
                null
            )
        }
    }

    private fun isNotificationAccessEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?: return false
        return enabled.contains(packageName)
    }

    inner class DailyCutBridge {

        @JavascriptInterface
        fun isNativeApp(): Boolean = true

        @JavascriptInterface
        fun hasNotificationPermission(): Boolean = isNotificationAccessEnabled()

        @JavascriptInterface
        fun openNotificationSettings() {
            runOnUiThread {
                try {
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            }
        }

        @JavascriptInterface
        fun openBatterySettings() {
            runOnUiThread {
                try {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                } catch (_: Exception) {
                }
            }
        }

        @JavascriptInterface
        fun consumePendingAlerts(): String {
            return AlertStorage.consumePendingAlerts(this@MainActivity)
        }

        @JavascriptInterface
        fun getRawAlertsLog(): String {
            return AlertStorage.getRawAlertsLog(this@MainActivity)
        }

        @JavascriptInterface
        fun clearRawAlertsLog() {
            AlertStorage.clearRawAlertsLog(this@MainActivity)
        }

        @JavascriptInterface
        fun getCaptureSettings(): String {
            return AlertStorage.getCaptureSettingsJson(this@MainActivity)
        }

        @JavascriptInterface
        fun saveCaptureSettings(jsonStr: String) {
            AlertStorage.saveCaptureSettings(this@MainActivity, jsonStr)
        }

        @JavascriptInterface
        fun setStatusBarTheme(isDark: Boolean) {
            runOnUiThread {
                window.statusBarColor = if (isDark) Color.parseColor("#000000") else Color.parseColor("#F1F5F9")
                window.navigationBarColor = if (isDark) Color.parseColor("#09090B") else Color.parseColor("#FFFFFF")
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }

        @JavascriptInterface
        fun shareCsv(filename: String, csvContent: String) {
            runOnUiThread {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, filename)
                    putExtra(Intent.EXTRA_TEXT, csvContent)
                }
                startActivity(Intent.createChooser(sendIntent, "Export $filename"))
            }
        }
    }
}
