package com.mycinema.app

import android.app.Activity
import android.os.Bundle
import android.webkit.WebView
import android.widget.FrameLayout

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val webView = WebView(this)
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
