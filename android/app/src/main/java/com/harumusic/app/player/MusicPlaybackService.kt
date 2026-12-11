package com.harumusic.app.player

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.harumusic.app.OnlineMusicService
import com.harumusic.app.activeAt
import kotlinx.coroutines.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class MusicPlaybackService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaSession

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lyricsJob: Job? = null
    private var retryJob: Job? = null
    private var retries = 0

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED && lyricsJob?.isActive == true && item?.mediaId == lyricsMediaId) return
            retries = 0
            retryJob?.cancel()
            lyricsJob?.cancel()
            lyricsMediaId = item?.mediaId
            if (item == null) return
            val original = item.mediaMetadata
            val title = original.title?.toString() ?: return
            val artist = original.artist?.toString().orEmpty()
            lyricsJob = scope.launch {
                val lines = OnlineMusicService.fetchLyrics(title, artist, player.duration)?.lines.orEmpty()
                if (lines.isEmpty()) return@launch
                var previous = -2
                while (isActive && player.currentMediaItem?.mediaId == item.mediaId) {
                    val active = lines.activeAt(player.currentPosition)
                    if (active != previous) {
                        val current = player.currentMediaItem ?: break
                        val line = lines.getOrNull(active)?.text?.takeIf { it.isNotBlank() }
                        val metadata = original.buildUpon()
                            .setSubtitle(line ?: original.subtitle)
                            .setDisplayTitle(original.title)
                            .setArtist(line ?: original.artist)
                            .build()
                        player.replaceMediaItem(player.currentMediaItemIndex, current.buildUpon().setMediaMetadata(metadata).build())
                        previous = active
                    }
                    delay(if (player.isPlaying) 250 else 750)
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode !in setOf(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) || retries >= 3 || !player.playWhenReady) return
            val itemId = player.currentMediaItem?.mediaId ?: return
            retries++
            retryJob?.cancel()
            retryJob = scope.launch {
                delay(1_000L * retries)
                if (player.currentMediaItem?.mediaId == itemId && player.playWhenReady &&
                    player.playbackState == Player.STATE_IDLE && player.playerError === error) {
                    player.prepare()
                }
            }
        }
    }
    private var lyricsMediaId: String? = null

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_NETWORK)
        }
        player.addListener(listener)
        val openApp = android.app.PendingIntent.getActivity(this, 0,
            android.content.Intent(this, com.harumusic.app.MainActivity::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        mediaSession = MediaSession.Builder(this, player).setSessionActivity(openApp).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = mediaSession

    override fun onDestroy() {
        scope.cancel()
        player.removeListener(listener)
        mediaSession.release()
        player.release()
        super.onDestroy()
    }
}
