package com.mycinema.app

import android.content.pm.ActivityInfo
import android.app.AlertDialog
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.GestureDetector
import android.view.MotionEvent
import android.widget.ProgressBar
import androidx.media3.exoplayer.DefaultRenderersFactory
import android.os.Handler
import android.os.Looper
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.media3.ui.AspectRatioFrameLayout
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.media3.ui.TrackSelectionDialogBuilder

// ডিটেইলস পেজের প্লেয়ারের জায়গাতেই বসে থাকা native প্লেয়ার
class NativePlayer(private val act: MainActivity, private val web: WebView) {
    private val player = ExoPlayer.Builder(act, DefaultRenderersFactory(act)
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON))
        .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(act,
            DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true))))
        .setSeekBackIncrementMs(10000).setSeekForwardIncrementMs(10000).build()
    private val view = PlayerView(act)
    private val box = FrameLayout(act)
    private var url = ""
    var full = false
        private set

    private val cyan = 0xFF06B6CF.toInt()
    private fun dp(v: Int) = (v * act.resources.displayMetrics.density).toInt()

    // আইকনগুলো নিজে আঁকা, তাই আলাদা resource ফাইল লাগে না (24x24 গ্রিড)
    private inner class Icon(var kind: String, val run: () -> Unit) : View(act) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        init { setOnClickListener { run(); wake() }; if (act.isTv()) isFocusable = true }
        override fun onFocusChanged(gain: Boolean, direction: Int, previous: android.graphics.Rect?) {
            super.onFocusChanged(gain, direction, previous)
            invalidate()
        }
        fun set(k: String) { if (k != kind) { kind = k; invalidate() } }
        override fun onDraw(c: Canvas) {
            val tv = act.isTv()
            // TV-তে বাছাই করা বাটনের পেছনে নীল গোল বৃত্ত
            if (tv && isFocused) {
                val r = minOf(width, height, dp(if (kind.startsWith("big")) 64 else 44)) / 2f
                p.style = Paint.Style.FILL; p.color = cyan
                c.drawCircle(width / 2f, height / 2f, r, p)
            }
            val u = minOf(width, height, dp(if (kind.startsWith("big")) 64 else 40)) / if (kind.startsWith("big")) 24f else 36f
            c.translate(width / 2f - 12 * u, height / 2f - 12 * u)
            c.scale(u, u)
            if (kind.startsWith("big") && tv) c.scale(.5f, .5f, 12f, 12f)
            else if (kind.startsWith("big")) {
                p.style = Paint.Style.FILL; p.color = 0x5506B6CF; c.drawCircle(12f, 12f, 12f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = .7f; p.color = cyan; c.drawCircle(12f, 12f, 11.6f, p)
                c.scale(.5f, .5f, 12f, 12f)
            }
            p.color = Color.WHITE; p.strokeWidth = 2f; p.style = Paint.Style.STROKE
            fun line(vararg v: Float) {
                val path = Path(); path.moveTo(v[0], v[1])
                for (i in 2 until v.size step 2) path.lineTo(v[i], v[i + 1])
                c.drawPath(path, p)
            }
            fun tri() {
                p.style = Paint.Style.FILL
                c.drawPath(Path().apply { moveTo(7f, 4f); lineTo(20f, 12f); lineTo(7f, 20f); close() }, p)
            }
            when (kind.removePrefix("big")) {
                "play" -> tri()
                "pause" -> { p.style = Paint.Style.FILL; c.drawRect(6f, 4f, 10f, 20f, p); c.drawRect(14f, 4f, 18f, 20f, p) }
                "back10", "fwd10" -> {
                    c.save()
                    if (kind == "fwd10") c.scale(-1f, 1f, 12f, 12f)
                    c.drawArc(3f, 4f, 21f, 22f, -90f, 290f, false, p)
                    line(14f, 1f, 11f, 4f, 14f, 7f)
                    c.restore()
                    p.style = Paint.Style.FILL; p.textSize = 8f; p.textAlign = Paint.Align.CENTER
                    c.drawText("10", 12f, 16f, p)
                }
                "vol", "mute" -> {
                    line(3f, 9f, 7f, 9f, 12f, 5f, 12f, 19f, 7f, 15f, 3f, 15f, 3f, 9f)
                    if (kind == "mute") { line(15f, 9f, 21f, 15f); line(21f, 9f, 15f, 15f) }
                    else c.drawArc(8f, 6f, 20f, 18f, -50f, 100f, false, p)
                }
                "r0" -> { c.drawRect(2f, 4f, 22f, 20f, p); p.style = Paint.Style.FILL; c.drawRect(5f, 8f, 19f, 16f, p) }
                "r1" -> { line(6f, 1f, 6f, 18f, 23f, 18f); line(1f, 6f, 18f, 6f, 18f, 23f) }
                "r2" -> { c.drawRect(2f, 4f, 22f, 20f, p); line(6f, 12f, 18f, 12f); line(9f, 9f, 6f, 12f, 9f, 15f); line(15f, 9f, 18f, 12f, 15f, 15f) }
                "r3" -> { line(4f, 4f, 20f, 20f); line(20f, 4f, 4f, 20f); for (n in 0..3) { line(4f, 9f, 4f, 4f, 9f, 4f); c.rotate(90f, 12f, 12f) } }
                "r4", "r5" -> { c.drawRect(1f, 5f, 23f, 19f, p); p.style = Paint.Style.FILL; p.textSize = 8f; p.textAlign = Paint.Align.CENTER
                    c.drawText(if (kind == "r4") "16:9" else "4:3", 12f, 15f, p) }
                "cc" -> { c.drawRect(2f, 5f, 22f, 19f, p); p.style = Paint.Style.FILL; p.textSize = 8f; p.textAlign = Paint.Align.CENTER; c.drawText("CC", 12f, 15f, p) }
                "gear" -> { c.drawCircle(12f, 12f, 3f, p); c.drawCircle(12f, 12f, 7f, p)
                    for (i in 0..7) { line(12f, 2f, 12f, 5f); c.rotate(45f, 12f, 12f) } }
                "full", "exit" -> for (i in 0..3) {
                    if (kind == "full") line(3f, 9f, 3f, 3f, 9f, 3f) else line(9f, 3f, 9f, 9f, 3f, 9f)
                    c.rotate(90f, 12f, 12f)
                }
                "lock", "open" -> { c.drawRect(5f, 11f, 19f, 21f, p); c.drawArc(8f, 3f, 16f, 13f, 180f, if (kind == "lock") 180f else 140f, false, p); if (kind == "lock") line(8f, 8f, 8f, 11f); line(16f, 8f, 16f, 11f) }
                "close" -> line(15f, 4f, 7f, 12f, 15f, 20f)
            }
        }
    }

    private fun pill(run: () -> Unit) = TextView(act).apply {
        setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER
        setPadding(dp(12), dp(9), dp(12), dp(9))
        background = GradientDrawable().apply { setColor(0x99111318.toInt()); cornerRadius = dp(10).toFloat() }
        setOnClickListener { run(); wake() }
    }
    private fun time() = TextView(act).apply { setTextColor(Color.WHITE); textSize = 13f }
    private fun row() = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun fmt(ms: Long): String {
        val t = maxOf(ms, 0) / 1000
        val s = "%02d:%02d".format(t / 60 % 60, t % 60)
        return if (t >= 3600) "${t / 3600}:$s" else s
    }

    private fun tracks(title: String, type: Int) =
        TrackSelectionDialogBuilder(act, title, player, type)
            .setShowDisableOption(type == C.TRACK_TYPE_TEXT).build().show()
    private fun toggle() { if (player.isPlaying) player.pause() else { if (player.playbackState == 4) player.seekTo(0); player.play() } }
    private fun servers() = web.evaluateJavascript("[...dServers.children].filter(b=>!b.disabled).map(b=>b.textContent).join('|')") { r ->
        val list = r.trim('"').split("|").toTypedArray()
        AlertDialog.Builder(act).setTitle("Server").setItems(list) { _, i ->
            server = list[i]
            web.evaluateJavascript("[...dServers.children].filter(b=>!b.disabled)[$i].click()", null)
        }.show()
    }
    private fun speed() {
        val v = floatArrayOf(.5f, 1f, 1.25f, 1.5f, 2f)
        AlertDialog.Builder(act).setTitle("Speed")
            .setItems(v.map { "${it}x" }.toTypedArray()) { _, i -> player.setPlaybackSpeed(v[i]) }.show()
    }

    private var server = "Server"
    private val loading = ProgressBar(act).apply { indeterminateTintList = android.content.res.ColorStateList.valueOf(cyan) }
    private val fast = pill {}.apply {
        text = android.text.SpannableString("2.0x  ▶▶").apply {
            setSpan(android.text.style.ForegroundColorSpan(0xFFFF9B73.toInt()), 6, 8, 0)
        }
        textSize = 15f
        setPadding(dp(18), dp(10), dp(18), dp(10))
        background = GradientDrawable().apply { setColor(0xDD3A3A3C.toInt()); cornerRadius = dp(30).toFloat() }
        visibility = View.GONE
    }
    private var oldSpeed = 1f
    private var holding = false

    // এক ট্যাপ: কন্ট্রোল, ডাবল ট্যাপ: ১০ সেকেন্ড, চেপে ধরলে: 2x
    private fun gestures(tap: View) {
        val g = GestureDetector(act, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean { swipe = -1f; return true }
            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                if (!full || locked || holding || e1 == null || tap.height == 0) return false
                if (Math.abs(distanceY) < Math.abs(distanceX)) return false
                slide(e1.x > tap.width / 2, distanceY / (tap.height * .8f))
                return true
            }
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (ui.visibility == View.VISIBLE || (locked && lock.visibility == View.VISIBLE)) {
                    ui.visibility = View.GONE; lock.visibility = View.GONE
                } else wake()
                return true
            }
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (!locked) { if (e.x < tap.width / 2) player.seekBack() else player.seekForward() }
                return true
            }
            override fun onLongPress(e: MotionEvent) {
                if (locked || !player.isPlaying) return
                holding = true
                oldSpeed = player.playbackParameters.speed
                player.setPlaybackSpeed(2f)
                fast.visibility = View.VISIBLE
            }
        })
        tap.setOnTouchListener { _, e ->
            g.onTouchEvent(e)
            if (holding && (e.action == MotionEvent.ACTION_UP || e.action == MotionEvent.ACTION_CANCEL)) {
                holding = false
                player.setPlaybackSpeed(oldSpeed)
                fast.visibility = View.GONE
            }
            true
        }
    }
    private var locked = false
    private val ui = FrameLayout(act)
    private val back = Icon("close") { setFull(false) }
    private val name = time().apply { maxLines = 2 }
    private val quality = pill { tracks("Quality", C.TRACK_TYPE_VIDEO) }
    private val audio = pill { tracks("Audio", C.TRACK_TYPE_AUDIO) }
    private val more = pill { servers() }
    private val subs = pill { tracks("Subtitle", C.TRACK_TYPE_TEXT) }
    private val big = Icon("bigplay") { toggle() }
    private val small = Icon("play") { toggle() }
    private val vol = Icon("vol") { player.volume = if (player.volume > 0f) 0f else 1f }
    private var ratio = 0
    private val fit: Icon = Icon("r0") {
        applyRatio((ratio + 1) % 6)
        Toast.makeText(act, arrayOf("Fit Screen", "Crop", "Full Width", "Stretch", "16:9", "4:3")[ratio], Toast.LENGTH_SHORT).show()
    }
    private fun applyRatio(n: Int) {
        ratio = n
        fit.set("r$n")
        view.resizeMode = when (n) {
            0 -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            2 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
            else -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        }
        var w = -1
        var h = -1
        if (n >= 4 && box.width > 0 && box.height > 0) {
            val r = if (n == 4) 16f / 9f else 4f / 3f
            if (box.width.toFloat() / box.height > r) { h = box.height; w = (h * r).toInt() }
            else { w = box.width; h = (w / r).toInt() }
        }
        view.layoutParams = FrameLayout.LayoutParams(w, h, Gravity.CENTER)
    }

    // সাউন্ড আর ব্রাইটনেসের স্লাইডার
    private inner class Level : View(act) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        var value = 0f
        var icon = ""
        override fun onDraw(c: Canvas) {
            val w = width.toFloat()
            val top = dp(28).toFloat()
            val bottom = height - dp(28).toFloat()
            p.color = 0xAA000000.toInt(); c.drawRoundRect(0f, 0f, w, height.toFloat(), w / 2, w / 2, p)
            p.color = 0x55FFFFFF; c.drawRoundRect(w * .42f, top, w * .58f, bottom, w, w, p)
            p.color = cyan; c.drawRoundRect(w * .42f, bottom - (bottom - top) * value, w * .58f, bottom, w, w, p)
            p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.textSize = dp(12).toFloat()
            c.drawText("${(value * 100).toInt()}", w / 2, dp(19).toFloat(), p)
            c.drawText(icon, w / 2, height - dp(9).toFloat(), p)
        }
    }
    private val level = Level().apply { visibility = View.GONE }
    private val hideLevel = Runnable { level.visibility = View.GONE }
    private val sound = act.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
    private var swipe = -1f

    // ডান পাশে সোয়াইপ: সাউন্ড (স্লাইডার বামে), বাম পাশে: ব্রাইটনেস (স্লাইডার ডানে)
    private fun slide(right: Boolean, delta: Float) {
        val stream = android.media.AudioManager.STREAM_MUSIC
        val max = sound.getStreamMaxVolume(stream)
        if (swipe < 0f) {
            val now = act.window.attributes.screenBrightness
            swipe = if (right) sound.getStreamVolume(stream).toFloat() / max else if (now < 0f) .5f else now
        }
        swipe = (swipe + delta).coerceIn(0f, 1f)
        if (right) {
            player.volume = 1f
            sound.setStreamVolume(stream, Math.round(swipe * max), 0)
        } else {
            act.window.attributes = act.window.attributes.apply { screenBrightness = maxOf(swipe, .01f) }
        }
        level.value = swipe
        level.icon = if (right) "🔊" else "☀"
        level.layoutParams = FrameLayout.LayoutParams(dp(44), dp(190),
            Gravity.CENTER_VERTICAL or (if (right) Gravity.START else Gravity.END)).apply { setMargins(dp(40), 0, dp(40), 0) }
        level.visibility = View.VISIBLE
        level.invalidate()
        handler.removeCallbacks(hideLevel)
        handler.postDelayed(hideLevel, 900)
    }

    private val fs = Icon("full") { setFull(!full) }
    private val lock: Icon = Icon("open") { locked = !locked; layoutUi() }
    private val now = time()
    private var remain = false
    private val total = time().apply {
        setPadding(dp(6), dp(8), dp(4), dp(8))
        setOnClickListener { remain = !remain; wake() }
    }
    private val seek = SeekBar(act)
    private var dragging = false
    private val handler = Handler(Looper.getMainLooper())
    private val idle = Runnable { if (player.isPlaying && !dragging) { ui.visibility = View.GONE; lock.visibility = View.GONE } }

    private fun wake() {
        ui.visibility = if (locked) View.GONE else View.VISIBLE
        lock.visibility = if (full) View.VISIBLE else View.GONE
        handler.removeCallbacks(idle)
        handler.postDelayed(idle, 3500)
    }

    private fun layoutUi() {
        val f = if (full) View.VISIBLE else View.GONE
        back.visibility = f; name.visibility = f; subs.visibility = f; fit.visibility = f
        more.text = if (full) "☰ $server" else "⋮ More"
        fs.set(if (full) "exit" else "full")
        lock.set(if (locked) "lock" else "open")
        ui.setPadding(dp(if (full) 36 else 8), dp(if (full) 14 else 8), dp(if (full) 36 else 8), dp(6))
        wake()
    }

    private var ticks = 0

    // অবস্থান আর বর্তমান দৃশ্যের ছবি পেজে পাঠানো
    private fun saveProgress() {
        val src = url
        val pos = player.currentPosition
        val dur = player.duration
        if (dur <= 0 || box.visibility != View.VISIBLE) return
        fun send(img: String) = web.evaluateJavascript(
            "saveCW(${org.json.JSONObject.quote(src)},$pos,$dur,'$img')", null)
        val surface = view.videoSurfaceView as? android.view.SurfaceView
        if (surface == null || !surface.holder.surface.isValid) { send(""); return }
        val shot = android.graphics.Bitmap.createBitmap(320, 180, android.graphics.Bitmap.Config.ARGB_8888)
        android.view.PixelCopy.request(surface, shot, { result ->
            var img = ""
            if (result == android.view.PixelCopy.SUCCESS) {
                val out = java.io.ByteArrayOutputStream()
                shot.compress(android.graphics.Bitmap.CompressFormat.JPEG, 60, out)
                img = "data:image/jpeg;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
            }
            send(img)
        }, handler)
    }

    private val tick = object : Runnable {
        override fun run() {
            if (++ticks % 10 == 0 && player.isPlaying) saveProgress()
            val wait = player.playbackState == 2
            loading.visibility = if (wait) View.VISIBLE else View.GONE
            big.visibility = if (wait) View.INVISIBLE else View.VISIBLE
            val h = player.videoSize.height
            quality.text = if (h > 0) "⚙ Auto (${h}p)" else "⚙ Auto"
            val lang = player.currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
                ?.getTrackFormat(0)?.language
            audio.text = "🎧 " + (lang?.let { java.util.Locale(it).getDisplayLanguage(java.util.Locale.ENGLISH) } ?: "Audio")
            subs.text = "CC Subtitle"
            big.set(if (player.isPlaying) "bigpause" else "bigplay")
            small.set(if (player.isPlaying) "pause" else "play")
            vol.set(if (player.volume > 0f) "vol" else "mute")
            val d = maxOf(player.duration, 0)
            total.text = if (remain) "-" + fmt(d - player.currentPosition) else fmt(d)
            if (!dragging) {
                now.text = fmt(player.currentPosition)
                seek.progress = if (d > 0) (player.currentPosition * 1000 / d).toInt() else 0
            }
            handler.postDelayed(this, 500)
        }
    }

    init {
        view.player = player
        view.useController = false
        val top = row()
        top.addView(back, dp(40), dp(40))
        top.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
        for (v in listOf(quality, audio, more, subs))
            top.addView(v, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
        val mid = row().apply { gravity = Gravity.CENTER }
        if (!act.isTv()) mid.addView(Icon("back10") { player.seekBack() }, dp(56), dp(56))
        mid.addView(big, LinearLayout.LayoutParams(dp(68), dp(68)).apply { setMargins(dp(48), 0, dp(48), 0) })
        if (!act.isTv()) mid.addView(Icon("fwd10") { player.seekForward() }, dp(56), dp(56))
        seek.max = 1000
        seek.keyProgressIncrement = 5
        seek.progressTintList = android.content.res.ColorStateList.valueOf(cyan)
        seek.thumbTintList = seek.progressTintList
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, v: Int, user: Boolean) {
                if (user) {
                    val at = maxOf(player.duration, 0) * v / 1000
                    now.text = fmt(at)
                    // রিমোটে টানলে সাথে সাথে ওই জায়গায় যাবে
                    if (!dragging && player.duration > 0) { player.seekTo(at); wake() }
                }
            }
            override fun onStartTrackingTouch(s: SeekBar) { dragging = true }
            override fun onStopTrackingTouch(s: SeekBar) {
                dragging = false
                player.seekTo(maxOf(player.duration, 0) * s.progress / 1000)
                wake()
            }
        })
        val line = row()
        line.addView(now)
        line.addView(seek, LinearLayout.LayoutParams(0, -2, 1f))
        line.addView(total)
        val bar = row()
        bar.addView(small, dp(44), dp(40))
        bar.addView(vol, dp(44), dp(40))
        bar.addView(View(act), LinearLayout.LayoutParams(0, 1, 1f))
        for (v in listOf(fit, Icon("cc") { tracks("Subtitle", C.TRACK_TYPE_TEXT) }, Icon("gear") { speed() }, fs))
            bar.addView(v, dp(48), dp(40))
        val bottom = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        bottom.addView(line)
        bottom.addView(bar)
        ui.setBackgroundColor(0x55000000)
        ui.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        ui.addView(mid, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        ui.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        val tap = View(act)
        gestures(tap)
        box.setBackgroundColor(Color.BLACK)
        box.addView(view)
        box.addView(tap)
        box.addView(ui)
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(act, "ভিডিও চালু হলো না: ${error.errorCodeName}", Toast.LENGTH_LONG).show()
            }
        })
        box.addView(loading, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER))
        box.addView(level, FrameLayout.LayoutParams(dp(44), dp(190), Gravity.CENTER))
        box.addView(fast, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        box.addView(lock, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.START or Gravity.CENTER_VERTICAL).apply { leftMargin = dp(30) })
        layoutUi()
        handler.post(tick)
    }

    @JavascriptInterface
    fun show(src: String, sub: String, x: Float, y: Float, w: Float, h: Float) = act.runOnUiThread {
        val root = web.parent as ViewGroup
        if (box.parent == null) root.addView(box)
        box.visibility = View.VISIBLE
        view.keepScreenOn = true
        if (!full) {
            val d = act.resources.displayMetrics.density
            val p = FrameLayout.LayoutParams((w * d).toInt(), (h * d).toInt())
            p.leftMargin = (x * d).toInt()
            p.topMargin = (y * d).toInt()
            val old = box.layoutParams as FrameLayout.LayoutParams
            if (old.width != p.width || old.height != p.height || old.topMargin != p.topMargin
                || old.leftMargin != p.leftMargin) box.layoutParams = p
        }
        if (src != url) {
            url = src
            web.evaluateJavascript("cur.title") { name.text = it.trim('"') }
            val item = MediaItem.Builder().setUri(src)
            if (sub.isNotEmpty()) item.setSubtitleConfigurations(listOf(
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub))
                    .setMimeType(if (sub.contains(".srt")) MimeTypes.APPLICATION_SUBRIP else MimeTypes.TEXT_VTT)
                    .build()))
            player.setMediaItem(item.build())
            // আগে যেখানে থেমেছিলেন সেখান থেকে শুরু
            web.evaluateJavascript("cwPos()") { r ->
                val p = r.toDoubleOrNull()?.toLong() ?: 0L
                if (p > 0 && src == url) player.seekTo(p)
            }
            player.prepare()
            player.play()
        }
    }

    @JavascriptInterface
    fun hide() = act.runOnUiThread {
        if (!full && box.visibility == View.VISIBLE) {
            saveProgress()
            player.pause()
            box.visibility = View.GONE
        }
    }

    fun pause() { saveProgress(); player.pause() }

    @JavascriptInterface
    fun full() = act.runOnUiThread { setFull(true); player.play(); wake() }

    // সব বাটন রিমোটে বাছাই করার যোগ্য, বাছাই হলে সাদা বর্ডার
    private fun focusable(v: View) {
        if (v is ViewGroup) for (i in 0 until v.childCount) focusable(v.getChildAt(i))
        if (v is SeekBar || v.hasOnClickListeners()) {
            v.isFocusable = true
            v.setOnFocusChangeListener { x, on ->
                x.foreground = if (!on || x is Icon) null else {
                    val ring = GradientDrawable().apply {
                        setColor(0x4406B6CF); setStroke(dp(3), cyan)
                        if (x is Icon) shape = GradientDrawable.OVAL else cornerRadius = dp(22).toFloat()
                    }
                    if (x !is Icon) ring else {
                        val dx = maxOf(x.width - x.height, 0) / 2
                        val dy = maxOf(x.height - x.width, 0) / 2
                        android.graphics.drawable.InsetDrawable(ring, dx, dy, dx, dy)
                    }
                }
                if (on) wake()
            }
        }
    }

    fun key(e: android.view.KeyEvent): Boolean {
        // প্যানেল খোলা থাকলে প্রথম Back শুধু প্যানেল লুকাবে
        if (e.keyCode == android.view.KeyEvent.KEYCODE_BACK) {
            if (ui.visibility != View.VISIBLE) return false
            if (e.action == android.view.KeyEvent.ACTION_UP) {
                handler.removeCallbacks(idle)
                ui.visibility = View.GONE
                lock.visibility = View.GONE
            }
            return true
        }
        val media = e.keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        if (!media && ui.visibility == View.VISIBLE) {
            val arrow = e.keyCode in android.view.KeyEvent.KEYCODE_DPAD_UP..android.view.KeyEvent.KEYCODE_DPAD_CENTER
            if (!arrow && e.keyCode != android.view.KeyEvent.KEYCODE_ENTER) return false
            wake()
            val picked = ui.findFocus()
            if (picked != null) {
                val ok = e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER || e.keyCode == android.view.KeyEvent.KEYCODE_ENTER
                if (ok && e.action == android.view.KeyEvent.ACTION_DOWN && e.repeatCount == 0)
                    picked.animate().scaleX(1.1f).scaleY(1.1f).setDuration(110)
                        .withEndAction { picked.animate().scaleX(1f).scaleY(1f).setDuration(110).start() }.start()
                return false
            }
            big.requestFocus()
            return true
        }
        val down = e.action == android.view.KeyEvent.ACTION_DOWN
        when (e.keyCode) {
            android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER,
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> if (down && e.repeatCount == 0) toggle()
            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (down) { player.seekBack(); Toast.makeText(act, "⏪ 10s", Toast.LENGTH_SHORT).show() }
                return true
            }
            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (down) { player.seekForward(); Toast.makeText(act, "10s ⏩", Toast.LENGTH_SHORT).show() }
                return true
            }
            android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_DPAD_DOWN -> if (down) { wake(); big.requestFocus() }
            else -> return false
        }
        if (down) wake()
        return true
    }

    fun setFull(on: Boolean) {
        if (act.isTv()) {
            box.descendantFocusability = if (on) ViewGroup.FOCUS_AFTER_DESCENDANTS else ViewGroup.FOCUS_BLOCK_DESCENDANTS
            if (on) { focusable(ui); handler.postDelayed({ wake(); big.requestFocus() }, 300) }
            else web.requestFocus()
        }
        if (on == full) return
        full = on
        locked = false
        applyRatio(0)
        level.visibility = View.GONE
        if (!on) act.window.attributes = act.window.attributes.apply { screenBrightness = -1f }
        layoutUi()
        (box.parent as ViewGroup).removeView(box)
        if (on) (act.window.decorView as ViewGroup).addView(box, FrameLayout.LayoutParams(-1, -1))
        else (web.parent as ViewGroup).addView(box, FrameLayout.LayoutParams(-1, 0))
        act.requestedOrientation = if (on) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        act.fullScreen(on)
        // ফুলস্ক্রিন থেকে ফেরার পর পাশে/ওপরে ফাঁকা জায়গা যেন না থাকে
        if (!on) for (ms in longArrayOf(300, 1000)) handler.postDelayed({ (web.parent as View).requestApplyInsets() }, ms)
    }
}
