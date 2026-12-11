package com.harumusic.app

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.harumusic.app.player.MusicPlaybackService
import com.harumusic.app.ui.HaruMusicApp
import com.harumusic.app.ui.HaruMusicTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val tracks = mutableStateListOf<LocalTrack>()
    private val savedOnlineTracks = mutableStateListOf<OnlineTrack>()
    private val onlineTracks = mutableStateListOf<OnlineTrack>()
    private val downloadingTrackIds = mutableStateListOf<String>()
    private val playlists = mutableStateListOf<UserPlaylist>()
    private var isSearchingOnline by mutableStateOf(false)
    private var favoriteIds by mutableStateOf<Set<String>>(emptySet())
    private var controller by mutableStateOf<MediaController?>(null)
    private var playbackRevision by mutableIntStateOf(0)
    private var playbackError by mutableStateOf<String?>(null)
    private var isLibraryLoading by mutableStateOf(true)

    private lateinit var trackStore: LocalTrackStore
    private lateinit var audioPicker: ActivityResultLauncher<Array<String>>
    private lateinit var notificationPermissionRequest: ActivityResultLauncher<String>
    private var controllerFuture: ListenableFuture<MediaController>? = null

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            playbackRevision += 1
        }

        override fun onPlayerError(error: PlaybackException) {
            playbackError = "Audio tidak dapat diputar: ${error.message ?: error.errorCodeName}"
            playbackRevision += 1
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 8, 8)
        window.navigationBarColor = android.graphics.Color.rgb(8, 8, 8)

        trackStore = LocalTrackStore(this)
        audioPicker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (!uris.isNullOrEmpty()) importTracks(uris)
        }
        notificationPermissionRequest =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                trackStore.loadTracksInBatches { batch ->
                    withContext(Dispatchers.Main) {
                        tracks.addAll(batch.filter { item -> tracks.none { it.id == item.id } })
                        if (tracks.isNotEmpty()) isLibraryLoading = false
                    }
                }
            }
            isLibraryLoading = false
            val (favorites, storedPlaylists, savedOnline) = withContext(Dispatchers.IO) {
                Triple(trackStore.favoriteIds(), trackStore.loadPlaylists(), trackStore.loadSavedOnlineTracks())
            }
            favoriteIds = favorites
            playlists.clear()
            playlists.addAll(storedPlaylists)
            val existingOnlineIds = savedOnlineTracks.map { it.id }.toSet()
            savedOnlineTracks.addAll(savedOnline.filter { it.id !in existingOnlineIds })
            isLibraryLoading = false
        }

        loadTrendingOnline()

        setContent {
            HaruMusicTheme {
                HaruMusicApp(
                    tracks = tracks,
                    onlineTracks = onlineTracks,
                    savedOnlineTracks = savedOnlineTracks,
                    downloadingTrackIds = downloadingTrackIds,
                    playlists = playlists,
                    isSearchingOnline = isSearchingOnline,
                    favoriteIds = favoriteIds,
                    controller = controller,
                    playbackRevision = playbackRevision,
                    playbackError = playbackError,
                    isLibraryLoading = isLibraryLoading,
                    onImport = { audioPicker.launch(arrayOf("audio/*")) },
                    onPlay = ::playTrack,
                    onSearchOnline = ::searchOnline,
                    onPlayOnline = ::playOnlineTrack,
                    onDownloadOnline = ::downloadOnlineTrack,
                    onTogglePlayback = ::togglePlayback,
                    onNext = ::playNext,
                    onPrevious = ::playPrevious,
                    onSeek = ::seekTo,
                    onToggleFavorite = ::toggleFavorite,
                    onToggleShuffle = ::toggleShuffle,
                    onCycleRepeat = ::cycleRepeat,
                    onRemoveTrack = ::removeTrack,
                    onCreatePlaylist = { name ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            val updated = trackStore.createPlaylist(name)
                            withContext(Dispatchers.Main) {
                                playlists.clear()
                                playlists.addAll(updated)
                            }
                        }
                    },
                    onDeletePlaylist = { id ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            val updated = trackStore.deletePlaylist(id)
                            withContext(Dispatchers.Main) {
                                playlists.clear()
                                playlists.addAll(updated)
                            }
                        }
                    },
                    onRenamePlaylist = { id, newName ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            val updated = trackStore.renamePlaylist(id, newName)
                            withContext(Dispatchers.Main) {
                                playlists.clear()
                                playlists.addAll(updated)
                            }
                        }
                    },
                    onImportPlaylist = { url ->
                        lifecycleScope.launch {
                            isSearchingOnline = true
                            try {
                                val (name, imported) = OnlineMusicService.importPlaylist(url)
                                val updated = withContext(Dispatchers.IO) {
                                    trackStore.saveImportedPlaylist(name, imported)
                                }
                                val importedIds = imported.map { it.id }.toSet()
                                savedOnlineTracks.removeAll { it.id in importedIds }
                                savedOnlineTracks.addAll(imported.distinctBy { it.id })
                                playlists.clear()
                                playlists.addAll(updated)
                                playbackError = null
                            } catch (e: Exception) {
                                playbackError = "Gagal impor playlist: ${e.message}"
                            } finally {
                                isSearchingOnline = false
                            }
                        }
                    },
                    onDownloadPlaylist = { playlist ->
                        lifecycleScope.launch {
                            val onlineMap = (onlineTracks + savedOnlineTracks).associateBy { "online_${it.id}" }
                            val toDownload = playlist.trackIds.mapNotNull { onlineMap[it] }
                            if (toDownload.isEmpty()) {
                                android.widget.Toast.makeText(this@MainActivity, "Semua lagu di playlist ini sudah tersimpan offline.", android.widget.Toast.LENGTH_SHORT).show()
                                return@launch
                            }
                            android.widget.Toast.makeText(this@MainActivity, "Mendownload ${toDownload.size} lagu...", android.widget.Toast.LENGTH_SHORT).show()
                            var count = 0
                            toDownload.forEach { t ->
                                try {
                                    val downloaded = OnlineMusicService.downloadTrack(this@MainActivity, t)
                                    withContext(Dispatchers.IO) {
                                        trackStore.addDownloadedTrack(downloaded)
                                        trackStore.removeTrackFromPlaylist(playlist.id, "online_${t.id}")
                                        trackStore.addTrackToPlaylist(playlist.id, downloaded.uri.toString())
                                    }
                                    count++
                                } catch (_: Exception) { }
                            }
                            val refreshedTracks = withContext(Dispatchers.IO) { trackStore.loadTracks() }
                            val refreshedPlaylists = withContext(Dispatchers.IO) { trackStore.loadPlaylists() }
                            tracks.clear()
                            tracks.addAll(refreshedTracks)
                            playlists.clear()
                            playlists.addAll(refreshedPlaylists)
                            android.widget.Toast.makeText(this@MainActivity, "Berhasil download $count lagu ke Koleksi & Playlist!", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    onUpdateApp = {
                        lifecycleScope.launch {
                            try {
                                val pkgInfo = packageManager.getPackageInfo(packageName, 0)
                                val currentCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode else pkgInfo.versionCode.toLong()
                                val serverVer = OnlineMusicService.checkServerVersion()
                                if (serverVer != null && serverVer.first <= currentCode) {
                                    android.widget.Toast.makeText(this@MainActivity, "Aplikasi sudah versi terbaru (v${pkgInfo.versionName})", android.widget.Toast.LENGTH_SHORT).show()
                                    return@launch
                                }
                                android.widget.Toast.makeText(this@MainActivity, "Mengunduh pembaruan...", android.widget.Toast.LENGTH_SHORT).show()
                                val apkFile = OnlineMusicService.downloadUpdateApk(this@MainActivity)
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    this@MainActivity,
                                    "${packageName}.fileprovider",
                                    apkFile
                                )
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "application/vnd.android.package-archive")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                startActivity(intent)
                            } catch (e: Exception) {
                                playbackError = "Gagal update aplikasi: ${e.message}"
                            }
                        }
                    },
                    onAddToPlaylist = { playlistId, trackId ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            val updated = trackStore.addTrackToPlaylist(playlistId, trackId)
                            withContext(Dispatchers.Main) {
                                playlists.clear()
                                playlists.addAll(updated)
                            }
                        }
                    },
                    onRemoveFromPlaylist = { playlistId, trackId ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            val updated = trackStore.removeTrackFromPlaylist(playlistId, trackId)
                            withContext(Dispatchers.Main) {
                                playlists.clear()
                                playlists.addAll(updated)
                            }
                        }
                    },
                    onDismissError = { playbackError = null }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, MusicPlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                controller = future.get().also { it.addListener(playerListener) }
                playbackError = null
            } catch (error: Exception) {
                playbackError = "Pemutar tidak dapat dimulai: ${error.cause?.message ?: error.message}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        controller?.removeListener(playerListener)
        controller = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onStop()
    }

    private fun importTracks(uris: List<Uri>) {
        lifecycleScope.launch {
            val importErrors = mutableListOf<String>()
            withContext(Dispatchers.IO) {
                uris.forEach { uri ->
                    try {
                        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        trackStore.addTrack(uri)
                    } catch (error: Exception) {
                        importErrors += error.message ?: "File tidak dapat diakses."
                    }
                }
                val refreshedTracks = trackStore.loadTracks()
                val refreshedFavorites = trackStore.favoriteIds()
                withContext(Dispatchers.Main) {
                    tracks.clear()
                    tracks.addAll(refreshedTracks)
                    favoriteIds = refreshedFavorites
                    playbackError = when {
                        importErrors.isNotEmpty() -> "Sebagian file tidak dapat ditambahkan: ${importErrors.first()}"
                        else -> null
                    }
                }
            }
        }
    }

    private fun playTrack(track: LocalTrack, queue: List<LocalTrack>) {
        val activeController = controller
        if (activeController == null) {
            playbackError = "Pemutar masih tersambung. Coba lagi sebentar."
            return
        }
        val playableQueue = queue.ifEmpty { listOf(track) }
        val selectedIndex = playableQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val mediaItems = playableQueue.map { item ->
            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(item.title)
                .setArtist(item.artist)
                .setAlbumTitle(item.album)
            item.artworkUrl?.let { metadataBuilder.setArtworkUri(Uri.parse(it)) }
            item.artwork?.let {
                metadataBuilder.setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }
            MediaItem.Builder()
                .setMediaId(item.id)
                .setUri(item.uri)
                .setMediaMetadata(metadataBuilder.build())
                .build()
        }
        activeController.setMediaItems(mediaItems, selectedIndex, 0L)
        activeController.prepare()
        activeController.play()
        playbackError = null
    }

    private fun togglePlayback() {
        val activeController = controller ?: run {
            playbackError = "Pemutar masih tersambung. Coba lagi sebentar."
            return
        }
        if (activeController.isPlaying) {
            activeController.pause()
        } else if (activeController.mediaItemCount == 0) {
            tracks.firstOrNull()?.let { playTrack(it, tracks) }
        } else {
            if (activeController.playbackState == Player.STATE_IDLE) activeController.prepare()
            activeController.play()
        }
    }

    private fun playNext() {
        controller?.seekToNextMediaItem()
    }

    private fun playPrevious() {
        controller?.let { activeController ->
            if (activeController.currentPosition > 3_000L) activeController.seekTo(0L)
            else activeController.seekToPreviousMediaItem()
        }
    }

    private fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    private fun toggleFavorite(track: LocalTrack) {
        favoriteIds = if (trackStore.toggleFavorite(track.id)) {
            favoriteIds + track.id
        } else {
            favoriteIds - track.id
        }
    }

    private fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    private fun cycleRepeat() {
        controller?.let { activeController ->
            activeController.repeatMode = when (activeController.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    private fun removeTrack(track: LocalTrack) {
        if (controller?.currentMediaItem?.mediaId == track.id) {
            controller?.stop()
            controller?.clearMediaItems()
        }
        lifecycleScope.launch(Dispatchers.IO) {
            trackStore.removeTrack(track.id)
            val refreshedTracks = trackStore.loadTracks()
            val refreshedFavorites = trackStore.favoriteIds()
            withContext(Dispatchers.Main) {
                tracks.clear()
                tracks.addAll(refreshedTracks)
                favoriteIds = refreshedFavorites
            }
        }
    }

    private fun loadTrendingOnline() {
        lifecycleScope.launch {
            isSearchingOnline = true
            try {
                val results = OnlineMusicService.getTrendingTracks()
                onlineTracks.clear()
                onlineTracks.addAll(results)
            } catch (_: Exception) {
                // Ignore initial trending error silently so offline mode still works smoothly
            } finally {
                isSearchingOnline = false
            }
        }
    }

    private fun searchOnline(query: String) {
        if (query.isBlank()) {
            loadTrendingOnline()
            return
        }
        lifecycleScope.launch {
            isSearchingOnline = true
            playbackError = null
            try {
                val results = OnlineMusicService.searchTracks(query)
                onlineTracks.clear()
                onlineTracks.addAll(results)
            } catch (error: Exception) {
                playbackError = "Gagal mencari lagu online: ${error.message ?: "Periksa koneksi internet"}"
            } finally {
                isSearchingOnline = false
            }
        }
    }

    private fun playOnlineTrack(track: OnlineTrack) {
        val target = track.toLocalTrack()
        playTrack(target, listOf(target))
        lifecycleScope.launch {
            val related = OnlineMusicService.fetchAutoplayTracks(track)
            if (related.isNotEmpty()) {
                val existingIds = onlineTracks.map { it.id }.toSet()
                val newOnes = related.filter { it.id !in existingIds && it.id != track.id }
                onlineTracks.addAll(newOnes)
                val activeController = controller ?: return@launch
                val items = related.map { rel ->
                    val local = rel.toLocalTrack()
                    MediaItem.Builder()
                        .setMediaId(local.id)
                        .setUri(local.uri)
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(local.title)
                                .setArtist(local.artist)
                                .setAlbumTitle(local.album)
                                .build()
                        )
                        .build()
                }
                activeController.addMediaItems(items)
            }
        }
    }

    private fun downloadOnlineTrack(track: OnlineTrack) {
        if (downloadingTrackIds.contains(track.id)) return
        downloadingTrackIds.add(track.id)
        lifecycleScope.launch {
            try {
                val downloaded = OnlineMusicService.downloadTrack(this@MainActivity, track)
                withContext(Dispatchers.IO) {
                    trackStore.addDownloadedTrack(downloaded)
                }
                val refreshedTracks = withContext(Dispatchers.IO) { trackStore.loadTracks() }
                tracks.clear()
                tracks.addAll(refreshedTracks)
                playbackError = null
            } catch (error: Exception) {
                playbackError = "Gagal mendownload lagu: ${error.message ?: "Periksa koneksi internet"}"
            } finally {
                downloadingTrackIds.remove(track.id)
            }
        }
    }
}
