package com.mycinema.app

import android.app.Activity
import android.os.Bundle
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
        setContentView(view)
        player.setMediaItem(MediaItem.fromUri(intent.getStringExtra("url")!!))
        player.seekTo(intent.getLongExtra("pos", 0))
        player.prepare()
        player.play()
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
