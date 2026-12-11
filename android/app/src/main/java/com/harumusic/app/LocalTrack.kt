package com.harumusic.app

import android.net.Uri

data class LocalTrack(
    val id: String,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val mimeType: String,
    val durationMs: Long,
    val artwork: ByteArray?,
    val artworkUrl: String? = null
)
