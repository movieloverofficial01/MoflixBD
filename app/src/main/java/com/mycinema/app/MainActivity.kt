package com.mycinema.app

import android.app.Activity
import android.app.DownloadManager
import android.net.Uri
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebViewClient
import android.widget.Toast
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
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (!url.startsWith("dl:")) return false
                try {
                    val file = Uri.parse(Uri.decode(url.removePrefix("dl:")))
                    val job = DownloadManager.Request(file)
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalPublicDir(
                            Environment.DIRECTORY_DOWNLOADS, file.lastPathSegment ?: "movie.mp4")
                    (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(job)
                    Toast.makeText(this@MainActivity, "ডাউনলোড শুরু হয়েছে", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "ডাউনলোড করা গেল না", Toast.LENGTH_SHORT).show()
                }
                return true
            }
        }
        // ফুলস্ক্রিন ভিডিও
        webView.webChromeClient = object : WebChromeClient() {
            private var full: View? = null
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                full = view
                view.setBackgroundColor(0xFF000000.toInt())
                (window.decorView as ViewGroup).addView(view)
            }
            override fun onHideCustomView() {
                full?.let { (window.decorView as ViewGroup).removeView(it) }
                full = null
            }
        }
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
