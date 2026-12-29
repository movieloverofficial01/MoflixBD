package com.mycinema.app

import android.app.Activity
import android.os.Bundle
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.content.pm.ActivityInfo
import androidx.media3.common.C
import androidx.media3.ui.TrackSelectionDialogBuilder
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

// ভিডিওর ভেতরের একাধিক অডিও ট্র্যাক বদলাতে পারে (⚙ → Audio)
class PlayerActivity : Activity() {
    private lateinit var player: ExoPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        val view = PlayerView(this)
        view.player = player
        view.keepScreenOn = true
        view.setShowSubtitleButton(true)
        val audio = Button(this)
        audio.text = "🎧 Audio"
        audio.setOnClickListener {
            TrackSelectionDialogBuilder(this, "Audio", player, C.TRACK_TYPE_AUDIO).build().show()
        }
        val box = FrameLayout(this)
        box.addView(view)
        box.addView(audio, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { setMargins(0, 24, 48, 0) })
        // কন্ট্রোল লুকালে Audio বাটনও লুকাবে
        view.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { audio.visibility = it })
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        setContentView(box)
        player.setMediaItem(MediaItem.fromUri(intent.getStringExtra("url")!!))
        player.seekTo(intent.getLongExtra("pos", 0))
        player.prepare()
        player.play()
    }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }

    override fun onStop() {
        super.onStop()
        player.pause()
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}
