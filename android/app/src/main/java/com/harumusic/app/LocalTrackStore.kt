package com.harumusic.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import org.json.JSONArray
import java.io.ByteArrayOutputStream

data class UserPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<String>
)

class LocalTrackStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun loadTracks(): List<LocalTrack> = readSavedUris().mapNotNull(::loadTrack)

    suspend fun loadTracksInBatches(onBatch: suspend (List<LocalTrack>) -> Unit) {
        readSavedUris().chunked(12).forEach { batch ->
            onBatch(batch.mapNotNull(::loadTrack))
        }
    }

    private fun loadTrack(savedUri: String): LocalTrack? {
        val uri = Uri.parse(savedUri)
        val metaJson = preferences.getString("dl_meta_$savedUri", null)
        if (metaJson != null) {
            try {
                val obj = org.json.JSONObject(metaJson)
                val artB64 = obj.optString("artwork", "")
                val artBytes = if (artB64.isNotEmpty()) android.util.Base64.decode(artB64, android.util.Base64.DEFAULT) else null
                return LocalTrack(
                    id = savedUri,
                    uri = uri,
                    title = obj.optString("title", "Unknown"),
                    artist = obj.optString("artist", "Unknown Artist"),
                    album = obj.optString("album", "HaruMusic"),
                    mimeType = obj.optString("mimeType", "audio/mpeg"),
                    durationMs = obj.optLong("durationMs", 0L),
                    artwork = artBytes
                )
            } catch (_: Exception) { }
        }
        return try {
            readTrack(uri).also(::cacheLocalTrack)
        } catch (error: Exception) {
            Log.e(TAG, "Tidak dapat membaca audio lokal $savedUri", error)
            null
        }
    }

    fun addDownloadedTrack(track: LocalTrack) {
        val savedUris = readSavedUris().toMutableList()
        val uriString = track.uri.toString()
        if (uriString !in savedUris) {
            savedUris.add(uriString)
            saveUris(savedUris)
        }
        cacheLocalTrack(track)
    }

    private fun cacheLocalTrack(track: LocalTrack) {
        val obj = org.json.JSONObject().apply {
            put("mimeType", track.mimeType)
            put("title", track.title)
            put("artist", track.artist)
            put("album", track.album)
            put("durationMs", track.durationMs)
            val compressed = track.artwork
            if (compressed != null) {
                put("artwork", android.util.Base64.encodeToString(compressed, android.util.Base64.DEFAULT))
            }
        }
        preferences.edit().putString("dl_meta_${track.uri}", obj.toString()).apply()
    }

    fun addTrack(uri: Uri): LocalTrack {
        val savedUris = readSavedUris().toMutableList()
        val uriString = uri.toString()
        val track = readTrack(uri).also(::cacheLocalTrack)
        if (uriString !in savedUris) {
            savedUris.add(uriString)
            saveUris(savedUris)
        }
        return track
    }

    fun favoriteIds(): Set<String> =
        preferences.getStringSet(FAVORITES_KEY, emptySet()).orEmpty().toSet()

    fun toggleFavorite(trackId: String): Boolean {
        val favorites = favoriteIds().toMutableSet()
        val nowFavorite = if (favorites.add(trackId)) {
            true
        } else {
            favorites.remove(trackId)
            false
        }
        preferences.edit().putStringSet(FAVORITES_KEY, favorites).apply()
        return nowFavorite
    }

    fun removeTrack(trackId: String) {
        saveUris(readSavedUris().filterNot { it == trackId })
        val favorites = favoriteIds().toMutableSet().apply { remove(trackId) }
        preferences.edit().putStringSet(FAVORITES_KEY, favorites).apply()
    }

    private fun onlineTrackJson(track: OnlineTrack): String {
        val obj = org.json.JSONObject().apply {
            put("id", track.id)
            put("title", track.title)
            put("artist", track.artist)
            put("album", track.album)
            put("durationMs", track.durationMs)
            put("artworkUrl", track.artworkUrl ?: "")
            put("streamUrl", track.streamUrl)
        }
        return obj.toString()
    }

    fun loadSavedOnlineTracks(): List<OnlineTrack> {
        return preferences.all.entries.mapNotNull { (key, value) ->
            if (!key.startsWith("online_meta_") || value !is String) return@mapNotNull null
            try {
                val obj = org.json.JSONObject(value)
                OnlineTrack(
                    id = obj.getString("id"),
                    title = obj.optString("title", "Unknown"),
                    artist = obj.optString("artist", "YouTube Music"),
                    album = obj.optString("album", "Playlist"),
                    durationMs = obj.optLong("durationMs", 0L),
                    artworkUrl = obj.optString("artworkUrl").takeIf { it.isNotBlank() },
                    streamUrl = obj.getString("streamUrl")
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    fun loadPlaylists(): List<UserPlaylist> {
        val raw = preferences.getString("playlists_json", null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val name = obj.optString("name", "Playlist")
                val idsArr = obj.optJSONArray("trackIds") ?: org.json.JSONArray()
                val trackIds = (0 until idsArr.length()).mapNotNull { j -> idsArr.optString(j).takeIf { it.isNotBlank() } }
                UserPlaylist(id = id, name = name, trackIds = trackIds)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun playlistsJson(playlists: List<UserPlaylist>): String {
        val arr = org.json.JSONArray()
        playlists.forEach { pl ->
            val obj = org.json.JSONObject().apply {
                put("id", pl.id)
                put("name", pl.name)
                put("trackIds", org.json.JSONArray(pl.trackIds))
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun savePlaylists(playlists: List<UserPlaylist>) {
        check(preferences.edit().putString("playlists_json", playlistsJson(playlists)).commit()) {
            "Playlist tidak dapat disimpan."
        }
    }

    @Synchronized
    fun saveImportedPlaylist(name: String, tracks: List<OnlineTrack>): List<UserPlaylist> {
        require(tracks.isNotEmpty()) { "Tidak ada lagu yang bisa diimpor." }
        val unique = tracks.distinctBy { it.id }
        val updated = loadPlaylists() + UserPlaylist(
            java.util.UUID.randomUUID().toString(), name.trim().ifBlank { "Playlist Impor" },
            unique.map { "online_${it.id}" }
        )
        val editor = preferences.edit().putString("playlists_json", playlistsJson(updated))
        unique.forEach { editor.putString("online_meta_online_${it.id}", onlineTrackJson(it)) }
        check(editor.commit()) { "Playlist impor tidak dapat disimpan." }
        return updated
    }

    @Synchronized
    fun createPlaylist(name: String): List<UserPlaylist> {
        val clean = name.trim()
        if (clean.isEmpty()) return loadPlaylists()
        val current = loadPlaylists().toMutableList()
        current.add(UserPlaylist(id = "pl_${System.currentTimeMillis()}", name = clean, trackIds = emptyList()))
        savePlaylists(current)
        return current
    }

    @Synchronized
    fun deletePlaylist(playlistId: String): List<UserPlaylist> {
        val updated = loadPlaylists().filterNot { it.id == playlistId }
        savePlaylists(updated)
        return updated
    }

    @Synchronized
    fun renamePlaylist(playlistId: String, newName: String): List<UserPlaylist> {
        val clean = newName.trim()
        if (clean.isEmpty()) return loadPlaylists()
        val updated = loadPlaylists().map { pl ->
            if (pl.id == playlistId) pl.copy(name = clean) else pl
        }
        savePlaylists(updated)
        return updated
    }

    @Synchronized
    fun addTrackToPlaylist(playlistId: String, trackId: String): List<UserPlaylist> {
        val updated = loadPlaylists().map { pl ->
            if (pl.id == playlistId && trackId !in pl.trackIds) {
                pl.copy(trackIds = pl.trackIds + trackId)
            } else pl
        }
        savePlaylists(updated)
        return updated
    }

    @Synchronized
    fun removeTrackFromPlaylist(playlistId: String, trackId: String): List<UserPlaylist> {
        val updated = loadPlaylists().map { pl ->
            if (pl.id == playlistId) pl.copy(trackIds = pl.trackIds.filterNot { it == trackId }) else pl
        }
        savePlaylists(updated)
        return updated
    }

    private fun readTrack(uri: Uri): LocalTrack {
        val fallbackName = readDisplayName(uri)
        var title = fallbackName.substringBeforeLast('.', fallbackName)
        var artist = "Audio lokal"
        var album = "Koleksi perangkat"
        var duration = 0L
        var artwork: ByteArray? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf(String::isNotBlank) ?: title
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf(String::isNotBlank) ?: artist
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf(String::isNotBlank) ?: album
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: duration
            artwork = compressArtwork(retriever.embeddedPicture)
        } catch (error: Exception) {
            Log.w(TAG, "Metadata tidak tersedia untuk $uri; memakai nama file.", error)
        } finally {
            retriever.release()
        }

        return LocalTrack(
            id = uri.toString(),
            uri = uri,
            title = title,
            artist = artist,
            album = album,
            mimeType = appContext.contentResolver.getType(uri) ?: "audio/*",
            durationMs = duration,
            artwork = artwork
        )
    }

    private fun readDisplayName(uri: Uri): String {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (column >= 0) cursor.getString(column)?.let { return it }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank) ?: "Audio tanpa nama"
    }

    private fun readSavedUris(): List<String> {
        val encoded = preferences.getString(TRACKS_KEY, "[]") ?: "[]"
        return try {
            val array = JSONArray(encoded)
            List(array.length()) { index -> array.getString(index) }
        } catch (error: Exception) {
            Log.e(TAG, "Daftar koleksi lokal tidak valid.", error)
            emptyList()
        }
    }

    private fun saveUris(uris: List<String>) {
        val array = JSONArray()
        uris.forEach { array.put(it) }
        preferences.edit().putString(TRACKS_KEY, array.toString()).apply()
    }

    private fun compressArtwork(rawArtwork: ByteArray?): ByteArray? {
        if (rawArtwork == null) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawArtwork, 0, rawArtwork.size, bounds)
        var sampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_ARTWORK_EDGE) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeByteArray(rawArtwork, 0, rawArtwork.size, options) ?: return null
        return ByteArrayOutputStream().use { output ->
            try {
                bitmap.compress(Bitmap.CompressFormat.JPEG, ARTWORK_QUALITY, output)
            } finally {
                bitmap.recycle()
            }
            output.toByteArray()
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "harumusic-library"
        const val TRACKS_KEY = "local-track-uris"
        const val FAVORITES_KEY = "favorite-track-ids"
        const val TAG = "HaruMusicLibrary"
        const val MAX_ARTWORK_EDGE = 640
        const val ARTWORK_QUALITY = 84
    }
}
