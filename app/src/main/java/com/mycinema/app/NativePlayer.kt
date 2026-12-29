package com.mycinema.app

import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.Button
import android.widget.FrameLayout
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.ui.TrackSelectionDialogBuilder

// ডিটেইলস পেজের প্লেয়ারের জায়গাতেই বসে থাকা native প্লেয়ার
class NativePlayer(private val act: MainActivity, private val web: WebView) {
    private val player = ExoPlayer.Builder(act)
        .setSeekBackIncrementMs(10000).setSeekForwardIncrementMs(10000).build()
    private val view = PlayerView(act)
    private val box = FrameLayout(act)
    private var url = ""
    var full = false
        private set

    init {
        view.player = player
        view.setShowSubtitleButton(true)
        view.setShowNextButton(false)
        view.setShowPreviousButton(false)
        view.setFullscreenButtonClickListener { setFull(it) }
        val audio = Button(act)
        audio.text = "🎧 Audio"
        audio.setOnClickListener {
            TrackSelectionDialogBuilder(act, "Audio", player, C.TRACK_TYPE_AUDIO).build().show()
        }
        view.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { audio.visibility = it })
        box.setBackgroundColor(0xFF000000.toInt())
        box.addView(view)
        box.addView(audio, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))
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
            val item = MediaItem.Builder().setUri(src)
            if (sub.isNotEmpty()) item.setSubtitleConfigurations(listOf(
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub))
                    .setMimeType(if (sub.contains(".srt")) MimeTypes.APPLICATION_SUBRIP else MimeTypes.TEXT_VTT)
                    .build()))
            player.setMediaItem(item.build())
            player.prepare()
            player.play()
        }
    }

    @JavascriptInterface
    fun hide() = act.runOnUiThread {
        if (!full && box.visibility == View.VISIBLE) {
            player.pause()
            box.visibility = View.GONE
        }
    }

    fun pause() = player.pause()

    fun setFull(on: Boolean) {
        if (on == full) return
        full = on
        (box.parent as ViewGroup).removeView(box)
        if (on) (act.window.decorView as ViewGroup).addView(box, FrameLayout.LayoutParams(-1, -1))
        else (web.parent as ViewGroup).addView(box, FrameLayout.LayoutParams(-1, 0))
        act.requestedOrientation = if (on) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        act.fullScreen(on)
    }
}
