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
    private var artworkJob: Job? = null
    private var updatingMetadata = false
    private val artworkCache = android.util.LruCache<String, ByteArray>(16)
    private val fallbackArtwork by lazy {
        val bitmap = android.graphics.BitmapFactory.decodeResource(resources, com.harumusic.app.R.drawable.harumusic_logo)
        val thumbnail = android.graphics.Bitmap.createScaledBitmap(bitmap, 192, 192, true)
        java.io.ByteArrayOutputStream().use {
            thumbnail.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            it.toByteArray()
        }
    }

    private fun updateMetadata(transform: (androidx.media3.common.MediaMetadata) -> androidx.media3.common.MediaMetadata) {
        val current = player.currentMediaItem ?: return
        val metadata = transform(current.mediaMetadata)
        if (metadata == current.mediaMetadata) return
        updatingMetadata = true
        try {
            player.replaceMediaItem(player.currentMediaItemIndex, current.buildUpon().setMediaMetadata(metadata).build())
        } finally {
            updatingMetadata = false
        }
    }

    private fun loadArtwork(item: MediaItem) {
        artworkJob?.cancel()
        val metadata = item.mediaMetadata
        val url = metadata.artworkUri?.toString()
        if (metadata.artworkData != null && url == null) return
        artworkJob = scope.launch {
            // Let the transition finish before replacing metadata on the active item.
            yield()
            val cached = url?.let(artworkCache::get)
            updateMetadata {
                it.buildUpon().setArtworkData(cached ?: it.artworkData ?: fallbackArtwork,
                    androidx.media3.common.MediaMetadata.PICTURE_TYPE_FRONT_COVER).build()
            }
            if (url == null || cached != null) return@launch
            for (attempt in 0..1) {
                val cover = withContext(Dispatchers.IO) { fetchSessionArtwork(url) }
                if (cover != null) {
                    artworkCache.put(url, cover)
                    updateMetadata {
                        it.buildUpon().setArtworkData(cover,
                            androidx.media3.common.MediaMetadata.PICTURE_TYPE_FRONT_COVER).build()
                    }
                    break
                }
                if (attempt == 0) delay(1_500)
            }
        }
    }

    private fun fetchSessionArtwork(url: String): ByteArray? = runCatching {
        val uri = java.net.URL(url)
        if (uri.protocol !in listOf("https", "http")) return null
        val connection = (uri.openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 5_000
        }
        try {
            if (connection.responseCode !in 200..299) return null
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (output.size() + count > 2 * 1024 * 1024) return null
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 384) sample *= 2
            val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
            try {
                java.io.ByteArrayOutputStream().use {
                    if (bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it)) it.toByteArray() else null
                }
            } finally {
                bitmap.recycle()
            }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
            if (updatingMetadata) return
            artworkJob?.cancel()
            retries = 0
            retryJob?.cancel()
            lyricsJob?.cancel()
            lyricsMediaId = item?.mediaId
            if (item == null) return
            loadArtwork(item)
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
                        val line = lines.getOrNull(active)?.text?.takeIf { it.isNotBlank() }
                        updateMetadata { metadata ->
                            metadata.buildUpon()
                                .setSubtitle(line ?: original.subtitle)
                                .setDisplayTitle(original.title)
                                .setArtist(line ?: original.artist)
                                .build()
                        }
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
