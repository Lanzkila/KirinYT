package com.kirinyt.app.services

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.kirinyt.app.util.VideoPlayerUtil

class KirinPlayerService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var player: androidx.media3.exoplayer.ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()

        val player = VideoPlayerUtil.buildPlayer(this).apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
        }
        this.player = player
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        super.onDestroy()
    }
}