package com.mycinema.app

import android.app.Activity
import android.app.DownloadManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.os.Build
import android.view.WindowManager
import android.webkit.WebViewClient
import android.widget.Toast
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout

class MainActivity : Activity() {
    private lateinit var web: WebView
    private var over: WebView? = null
    private lateinit var chrome: WebChromeClient

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    private fun immersive(on: Boolean) {
        if (Build.VERSION.SDK_INT >= 28) {
            val a = window.attributes
            a.layoutInDisplayCutoutMode = if (on) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
            window.attributes = a
        }
        window.decorView.systemUiVisibility = if (on) (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION) else View.SYSTEM_UI_FLAG_VISIBLE
        // ফুলস্ক্রিন থেকে ফিরলে পাশে/ওপরে রয়ে যাওয়া ফাঁকা জায়গা সরানো
        if (!on) for (ms in longArrayOf(100, 500, 1200)) web.postDelayed({
            val root = web.parent as View
            root.setPadding(0, 0, 0, 0)
            root.requestApplyInsets()
        }, ms)
    }

    private var isFull = false
    private var inline: NativePlayer? = null

    fun fullScreen(on: Boolean) {
        isFull = on
        immersive(on)
    }

    override fun onStop() {
        super.onStop()
        inline?.pause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && isFull) immersive(true)
    }

    // স্ক্রিন ঘোরার পর পাশে/ওপরের ফাঁকা জায়গা নতুন করে হিসাব করা
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!isFull) web.post {
            val root = web.parent as View
            root.setPadding(0, 0, 0, 0)
            root.requestApplyInsets()
        }
    }

    fun isTv() = (getSystemService(UI_MODE_SERVICE) as android.app.UiModeManager)
        .currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION

    // ফুলস্ক্রিন প্লেয়ারে রিমোটের বাটন
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val n = inline
        if (n != null && n.full && isTv() && n.key(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onBackPressed() {
        val o = over
        val n = inline
        if (n != null && n.full) {
            n.setFull(false)
        } else if (o != null) {
            (o.parent as ViewGroup).removeView(o)
            o.destroy()
            over = null
        } else if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val webView = WebView(this)
        web = webView
        webView.webViewClient = object : WebViewClient() {
            // অ্যাপের পেজ https ঠিকানা থেকে দেখানো হয়, যাতে embed প্লেয়ার চলে
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                if (request.url.host != "appassets.androidplatform.net") return null
                if (request.url.path != "/my-cinema-home.html") return null
                return WebResourceResponse("text/html", "UTF-8", assets.open("my-cinema-home.html"))
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (url.startsWith("audio:")) {
                    val parts = url.split(":", limit = 3)
                    startActivity(Intent(this@MainActivity, PlayerActivity::class.java)
                        .putExtra("pos", parts[1].toLong())
                        .putExtra("url", Uri.decode(parts[2])))
                    return true
                }
                if (url.startsWith("embed:")) {
                    openEmbed(Uri.decode(url.removePrefix("embed:")))
                    return true
                }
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
        chrome = object : WebChromeClient() {
            private var full: View? = null
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                full = view
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                view.setBackgroundColor(0xFF000000.toInt())
                (window.decorView as ViewGroup).addView(view)
                isFull = true
                immersive(true)
            }
            override fun onHideCustomView() {
                full?.let { (window.decorView as ViewGroup).removeView(it) }
                full = null
                isFull = false
                immersive(false)
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        webView.webChromeClient = chrome
        webView.settings.userAgentString = webView.settings.userAgentString.replace("; wv", "")
        webView.settings.domStorageEnabled = true
        if (isTv()) {
            webView.settings.userAgentString += " MCTV"
            requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            webView.requestFocus()
        }
        webView.settings.javaScriptEnabled = true
        val native = NativePlayer(this, webView)
        inline = native
        webView.addJavascriptInterface(native, "Native")
        webView.loadUrl("https://appassets.androidplatform.net/my-cinema-home.html")

        // স্ট্যাটাস বারের নিচে যেন লেখা ঢাকা না পড়ে
        val root = FrameLayout(this)
        root.fitsSystemWindows = true
        root.setBackgroundColor(0xFF1F2228.toInt())
        root.addView(webView)
        setContentView(root)

        if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 5)
        Notifier.start(this)
        openFromNotification(intent)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        openFromNotification(intent)
    }

    // নোটিফিকেশনে চাপলে সেই মুভির ডিটেইলস পেজ খোলে (ডাটা আসা পর্যন্ত অপেক্ষা করে)
    private fun openFromNotification(i: android.content.Intent) {
        val title = i.getStringExtra("movie") ?: return
        i.removeExtra("movie")
        val js = "(function(){try{var m=[].concat(data.movies||[],data.series||[]).find(function(x){return x.title===" +
            org.json.JSONObject.quote(title) + "});if(m){openDetails(m);return true}}catch(e){}return false})()"
        var tries = 0
        fun attempt() {
            web.evaluateJavascript(js) { if (it != "true" && ++tries < 40) web.postDelayed({ attempt() }, 500) }
        }
        web.postDelayed({ attempt() }, 500)
    }

    // embed প্লেয়ার iframe-এ না চললে আলাদা ফুল পেজে খোলে
    private fun openEmbed(url: String) {
        val o = WebView(this)
        o.settings.javaScriptEnabled = true
        o.settings.domStorageEnabled = true
        o.settings.userAgentString = web.settings.userAgentString
        o.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                request.url.scheme != "https" && request.url.scheme != "http"
        }
        o.webChromeClient = chrome
        o.setBackgroundColor(0xFF000000.toInt())
        (web.parent as ViewGroup).addView(o)
        o.loadUrl(url, mapOf("Referer" to "https://appassets.androidplatform.net/"))
        over = o
    }
}
