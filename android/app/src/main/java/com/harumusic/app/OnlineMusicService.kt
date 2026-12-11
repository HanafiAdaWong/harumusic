package com.harumusic.app

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class OnlineTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val streamUrl: String
) {
    fun toLocalTrack(): LocalTrack = LocalTrack(
        id = "online_$id",
        uri = Uri.parse(streamUrl),
        title = title,
        artist = artist,
        album = album,
        mimeType = "audio/mpeg",
        durationMs = durationMs,
        artwork = null,
        artworkUrl = artworkUrl
    )
}

object OnlineMusicService {
    private const val BASE_URL = "http://217.217.46.181:3000/api"

    suspend fun getTrendingTracks(limit: Int = 25): List<OnlineTrack> = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/trending"
        fetchTracks(url)
    }

    suspend fun searchTracks(query: String, limit: Int = 25): List<OnlineTrack> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val url = "$BASE_URL/search?q=$encoded"
        fetchTracks(url)
    }

    suspend fun fetchAutoplayTracks(track: OnlineTrack): List<OnlineTrack> = withContext(Dispatchers.IO) {
        val id = URLEncoder.encode(track.id, "UTF-8")
        val title = URLEncoder.encode(track.title, "UTF-8")
        val artist = URLEncoder.encode(track.artist, "UTF-8")
        val url = "$BASE_URL/autoplay?id=$id&title=$title&artist=$artist"
        runCatching { fetchTracks(url) }.getOrDefault(emptyList())
    }

    private fun fetchTracks(urlString: String): List<OnlineTrack> {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 30_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${conn.responseCode}")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val data = json.optJSONArray("data") ?: return emptyList()
            val results = mutableListOf<OnlineTrack>()
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                val title = item.optString("title", "Unknown Title")
                val artist = item.optString("artist", "YouTube Music").ifBlank { "YouTube Music" }
                val genre = item.optString("album", "YouTube").ifBlank { "YouTube" }
                val durationMs = item.optLong("durationMs", 0L)
                val artworkUrl = item.optString("artworkUrl").takeIf { it.isNotBlank() }
                val streamUrl = "$BASE_URL/stream/$id"
                results.add(
                    OnlineTrack(
                        id = id,
                        title = title,
                        artist = artist,
                        album = genre,
                        durationMs = durationMs,
                        artworkUrl = artworkUrl,
                        streamUrl = streamUrl
                    )
                )
            }
            results
        } finally {
            conn.disconnect()
        }
    }

    suspend fun importPlaylist(playlistUrl: String): Pair<String, List<OnlineTrack>> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(playlistUrl.trim(), "UTF-8")
        val url = "$BASE_URL/import-playlist?url=$encoded"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 120_000
            readTimeout = 120_000
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Gagal impor playlist: HTTP ${conn.responseCode}")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val name = json.optString("name", "Playlist Impor")
            val data = json.optJSONArray("data") ?: return@withContext name to emptyList()
            val results = mutableListOf<OnlineTrack>()
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                val title = item.optString("title", "Unknown Title")
                val artist = item.optString("artist", "YouTube Music").ifBlank { "YouTube Music" }
                val genre = item.optString("album", name).ifBlank { name }
                val durationMs = item.optLong("durationMs", 0L)
                val artworkUrl = item.optString("artworkUrl").takeIf { it.isNotBlank() }
                results.add(
                    OnlineTrack(
                        id = id,
                        title = title,
                        artist = artist,
                        album = genre,
                        durationMs = durationMs,
                        artworkUrl = artworkUrl,
                        streamUrl = "$BASE_URL/stream/$id"
                    )
                )
            }
            name to results
        } finally {
            conn.disconnect()
        }
    }

    suspend fun checkServerVersion(): Pair<Long, String>? = withContext(Dispatchers.IO) {
        val conn = (URL("$BASE_URL/version").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
        }
        try {
            if (conn.responseCode !in 200..299) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val code = json.optLong("versionCode", 1L)
            val name = json.optString("versionName", "0.1.0")
            code to name
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadUpdateApk(context: Context): File = withContext(Dispatchers.IO) {
        val outFile = File(context.filesDir, "HaruMusic-update.apk")
        val rootUrl = BASE_URL.removeSuffix("/api")
        val conn = (URL("$rootUrl/download").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 30_000
            readTimeout = 60_000
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Gagal mengunduh update: HTTP ${conn.responseCode}")
            }
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            outFile
        } finally {
            conn.disconnect()
        }
    }

    suspend fun fetchLyrics(title: String, artist: String, durationMs: Long): SongLyrics? = withContext(Dispatchers.IO) {
        val t = URLEncoder.encode(title, "UTF-8")
        val a = URLEncoder.encode(artist, "UTF-8")
        val url = "$BASE_URL/lyrics?title=$t&artist=$a&duration=${durationMs / 1000.0}"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
        }
        try {
            if (conn.responseCode !in 200..299) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val plain = json.optString("lyrics").takeUnless { it.isBlank() || it == "null" }
            val lines = parseLyrics(json.optString("syncedLyrics"))
            if (plain == null && lines.isEmpty()) null else SongLyrics(plain, lines)
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadTrack(context: Context, track: OnlineTrack): LocalTrack = withContext(Dispatchers.IO) {
        val downloadsDir = File(context.filesDir, "downloads").apply { mkdirs() }
        val safeId = track.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val outFile = File(downloadsDir, "$safeId.mp3")

        val conn = (URL(track.streamUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Download gagal: HTTP ${conn.responseCode}")
            }
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
        } finally {
            conn.disconnect()
        }

        val artworkBytes = track.artworkUrl?.let { artUrl ->
            runCatching {
                val artConn = (URL(artUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                }
                try {
                    if (artConn.responseCode in 200..299) {
                        artConn.inputStream.use { it.readBytes() }
                    } else null
                } finally {
                    artConn.disconnect()
                }
            }.getOrNull()
        }

        LocalTrack(
            id = "dl_${track.id}",
            uri = Uri.fromFile(outFile),
            title = track.title,
            artist = track.artist,
            album = track.album,
            mimeType = "audio/mpeg",
            durationMs = track.durationMs,
            artwork = artworkBytes
        )
    }
}
