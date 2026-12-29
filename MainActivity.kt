package com.mycinema.app

import android.app.Activity
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout

class MainActivity : Activity() {
    private lateinit var web: WebView

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val webView = WebView(this)
        web = webView
        webView.webChromeClient = WebChromeClient()
        webView.settings.domStorageEnabled = true
        webView.settings.javaScriptEnabled = true
        webView.loadUrl("file:///android_asset/my-cinema-home.html")

        // স্ট্যাটাস বারের নিচে যেন লেখা ঢাকা না পড়ে
        val root = FrameLayout(this)
        root.fitsSystemWindows = true
        root.setBackgroundColor(0xFF1F2228.toInt())
        root.addView(webView)
        setContentView(root)
    }
}
