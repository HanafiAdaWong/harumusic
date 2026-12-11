package com.harumusic.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.harumusic.app.SongLyrics
import com.harumusic.app.activeAt
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.blur
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.harumusic.app.LocalTrack
import com.harumusic.app.OnlineTrack
import com.harumusic.app.UserPlaylist
import com.harumusic.app.R
import kotlinx.coroutines.delay

private val LocalOnRequestAddToPlaylist = androidx.compose.runtime.compositionLocalOf<(LocalTrack) -> Unit> { {} }

private enum class AppTab(val label: String) {
    Home("Home"),
    Search("Cari"),
    Library("Koleksi"),
    Favorites("Favorit"),
    Playlists("Playlist")
}

@Composable
fun HaruMusicApp(
    tracks: List<LocalTrack>,
    onlineTracks: List<OnlineTrack>,
    savedOnlineTracks: List<OnlineTrack>,
    downloadingTrackIds: List<String>,
    playlists: List<UserPlaylist>,
    isSearchingOnline: Boolean,
    favoriteIds: Set<String>,
    controller: MediaController?,
    playbackRevision: Int,
    playbackError: String?,
    isLibraryLoading: Boolean,
    onImport: () -> Unit,
    onPlay: (LocalTrack, List<LocalTrack>) -> Unit,
    onSearchOnline: (String) -> Unit,
    onPlayOnline: (OnlineTrack) -> Unit,
    onDownloadOnline: (OnlineTrack) -> Unit,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: (LocalTrack) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onRemoveTrack: (LocalTrack) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onImportPlaylist: (String) -> Unit,
    onDownloadPlaylist: (UserPlaylist) -> Unit,
    onUpdateApp: () -> Unit,
    onAddToPlaylist: (String, String) -> Unit,
    onRemoveFromPlaylist: (String, String) -> Unit,
    onDismissError: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Home) }
    var showFullPlayer by rememberSaveable { mutableStateOf(false) }
    var pendingPlaylistTrack by remember { mutableStateOf<LocalTrack?>(null) }
    val context = LocalContext.current
    val knownOnlineTracks = (savedOnlineTracks + onlineTracks).associateBy { "online_${it.id}" }
    val currentTrack = remember(controller, playbackRevision, tracks, knownOnlineTracks) {
        val mediaId = controller?.currentMediaItem?.mediaId
        tracks.firstOrNull { it.id == mediaId }
            ?: knownOnlineTracks[mediaId]?.toLocalTrack()
    }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalOnRequestAddToPlaylist provides { track -> pendingPlaylistTrack = track }
    ) {
        if (pendingPlaylistTrack != null) {
            val targetTrack = pendingPlaylistTrack!!
            AlertDialog(
                onDismissRequest = { pendingPlaylistTrack = null },
                title = { Text("Tambahkan ke Playlist") },
                text = {
                    if (playlists.isEmpty()) {
                        Text("Belum ada playlist. Buat playlist dulu di tab Playlist.")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            playlists.forEach { pl ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF222226)),
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        onAddToPlaylist(pl.id, targetTrack.id)
                                        pendingPlaylistTrack = null
                                        Toast.makeText(context, "Ditambahkan ke ${pl.name}", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = Color(0xFF1DB954))
                                        Spacer(Modifier.width(10.dp))
                                        Text(pl.name, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { pendingPlaylistTrack = null }) {
                        Text("Tutup")
                    }
                }
            )
        }
    Scaffold(
        containerColor = Color(0xFF080808),
        bottomBar = {
            if (!showFullPlayer) {
                Column {
                    if (currentTrack != null) {
                        val miniArtworkUrl = remember(currentTrack.id, knownOnlineTracks) {
                            knownOnlineTracks[currentTrack.id]?.artworkUrl
                        }
                        MiniPlayer(
                            track = currentTrack,
                            artworkUrl = miniArtworkUrl,
                            isPlaying = controller?.isPlaying == true,
                            onClick = { showFullPlayer = true },
                            onTogglePlayback = onTogglePlayback
                        )
                    }
                    NavigationBar(containerColor = Color(0xFF111111)) {
                        AppTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                AppTab.Home -> Icons.Rounded.Home
                                AppTab.Search -> Icons.Rounded.Search
                                AppTab.Library -> Icons.Rounded.LibraryMusic
                                AppTab.Favorites -> Icons.Rounded.FavoriteBorder
                                AppTab.Playlists -> Icons.Rounded.QueueMusic
                            }
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab; showFullPlayer = false },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        }
    ) { contentPadding ->
        if (showFullPlayer && currentTrack != null) {
            val currentArtworkUrl = remember(currentTrack.id, knownOnlineTracks) {
                knownOnlineTracks[currentTrack.id]?.artworkUrl
            }
            FullPlayerScreen(
                modifier = Modifier.padding(contentPadding),
                track = currentTrack,
                artworkUrl = currentArtworkUrl,
                isPlaying = controller?.isPlaying == true,
                isFavorite = currentTrack.id in favoriteIds,
                shuffleEnabled = controller?.shuffleModeEnabled == true,
                repeatMode = controller?.repeatMode ?: Player.REPEAT_MODE_OFF,
                controller = controller,
                playbackRevision = playbackRevision,
                onBack = { showFullPlayer = false },
                onTogglePlayback = onTogglePlayback,
                onNext = onNext,
                onPrevious = onPrevious,
                onSeek = onSeek,
                onToggleFavorite = { onToggleFavorite(currentTrack) },
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat
            )
        } else {
            val contentModifier = Modifier.padding(contentPadding)
            when (selectedTab) {
                AppTab.Home -> HomeScreen(
                    modifier = contentModifier,
                    tracks = tracks,
                    favoriteIds = favoriteIds,
                    isLibraryLoading = isLibraryLoading,
                    onImport = onImport,
                    onPlay = onPlay,
                    onToggleFavorite = onToggleFavorite,
                    onUpdateApp = onUpdateApp
                )
                AppTab.Search -> SearchScreen(
                    modifier = contentModifier,
                    onlineTracks = onlineTracks,
                    downloadingTrackIds = downloadingTrackIds,
                    isSearchingOnline = isSearchingOnline,
                    onSearchOnline = onSearchOnline,
                    onPlayOnline = onPlayOnline,
                    onDownloadOnline = onDownloadOnline
                )
                AppTab.Library -> LibraryScreen(
                    modifier = contentModifier,
                    tracks = tracks,
                    favoriteIds = favoriteIds,
                    isLibraryLoading = isLibraryLoading,
                    onImport = onImport,
                    onPlay = onPlay,
                    onToggleFavorite = onToggleFavorite,
                    onRemoveTrack = onRemoveTrack
                )
                AppTab.Favorites -> FavoritesScreen(
                    modifier = contentModifier,
                    tracks = tracks.filter { it.id in favoriteIds },
                    favoriteIds = favoriteIds,
                    onPlay = onPlay,
                    onToggleFavorite = onToggleFavorite,
                    onUpdateApp = onUpdateApp
                )
                AppTab.Playlists -> PlaylistsScreen(
                    modifier = contentModifier,
                    playlists = playlists,
                    tracks = tracks + knownOnlineTracks.values.map { it.toLocalTrack() },
                    favoriteIds = favoriteIds,
                    onPlay = onPlay,
                    onToggleFavorite = onToggleFavorite,
                    onCreatePlaylist = onCreatePlaylist,
                    onDeletePlaylist = onDeletePlaylist,
                    onRenamePlaylist = onRenamePlaylist,
                    onImportPlaylist = onImportPlaylist,
                    onDownloadPlaylist = onDownloadPlaylist,
                    onRemoveFromPlaylist = onRemoveFromPlaylist
                )
            }
        }
        if (playbackError != null) {
            Surface(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable(onClick = onDismissError),
                color = Color(0xFF3B1A28),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(playbackError, modifier = Modifier.weight(1f), color = Color(0xFFFFC4D5), fontSize = 12.sp)
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup pesan", tint = Color(0xFFFFC4D5))
                }
            }
        }
    }
    }
}

@Composable
private fun HomeScreen(
    modifier: Modifier,
    tracks: List<LocalTrack>,
    favoriteIds: Set<String>,
    isLibraryLoading: Boolean,
    onImport: () -> Unit,
    onPlay: (LocalTrack, List<LocalTrack>) -> Unit,
    onToggleFavorite: (LocalTrack) -> Unit,
    onUpdateApp: () -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.harumusic_logo),
                    contentDescription = "Logo HaruMusic",
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(11.dp))
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("HaruMusic", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Musikmu adalah duniamu.", color = Color(0xFFA0A0A0), fontSize = 12.sp)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Nikmati musikmu sepuasnya.", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onUpdateApp) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Update Aplikasi")
                }
                Text("Putar koleksi audio dari perangkat ini.", color = Color(0xFFA0A0A0), fontSize = 14.sp)
            }
        }
        if (isLibraryLoading) {
            item { EmptyCard("Memuat koleksi musik…") }
        } else if (tracks.isEmpty()) {
            item {
                EmptyLibraryCard(onImport = onImport)
            }
        } else {
            item {
                Text("Musik di perangkat", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            }
            items(tracks, key = { it.id }) { track ->
                TrackRow(
                    track = track,
                    isFavorite = track.id in favoriteIds,
                    onPlay = { onPlay(track, tracks) },
                    onToggleFavorite = { onToggleFavorite(track) }
                )
            }
        }
    }
}

@Composable
private fun SearchScreen(
    modifier: Modifier,
    onlineTracks: List<OnlineTrack>,
    downloadingTrackIds: List<String>,
    isSearchingOnline: Boolean,
    onSearchOnline: (String) -> Unit,
    onPlayOnline: (OnlineTrack) -> Unit,
    onDownloadOnline: (OnlineTrack) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text("Musik Online", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Cari, dengarkan langsung, atau download lagu ke perangkat.",
            color = Color(0xFFA0A0A0),
            fontSize = 13.sp
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Cari lagu atau artis...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) }
            )
            Button(
                onClick = { onSearchOnline(query) },
                enabled = !isSearchingOnline
            ) {
                Text("Cari")
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (query.isBlank()) "Sedang Populer" else "Hasil Pencarian",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        when {
            isSearchingOnline -> {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            onlineTracks.isEmpty() -> {
                EmptyCard("Tidak ada lagu ditemukan. Coba kata kunci lain atau periksa koneksi internet.")
            }
            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(onlineTracks, key = { it.id }) { track ->
                        val isDownloading = track.id in downloadingTrackIds
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF151515)),
                            modifier = Modifier.fillMaxWidth().clickable { onPlayOnline(track) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NetworkArtwork(
                                    url = track.artworkUrl,
                                    modifier = Modifier.size(48.dp),
                                    corner = 8.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${track.artist} • ${track.album}",
                                        color = Color(0xFFA0A0A0),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isDownloading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    IconButton(onClick = { onDownloadOnline(track) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = "Download",
                                            tint = Color(0xFF1DB954)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openMusicSearch(context: Context, baseUrl: String, query: String) {
    val encodedQuery = Uri.encode(query.trim())
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(baseUrl + encodedQuery))
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Tidak ada aplikasi atau browser untuk membuka hasil pencarian.", Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun LibraryScreen(
    modifier: Modifier,
    tracks: List<LocalTrack>,
    favoriteIds: Set<String>,
    isLibraryLoading: Boolean,
    onImport: () -> Unit,
    onPlay: (LocalTrack, List<LocalTrack>) -> Unit,
    onToggleFavorite: (LocalTrack) -> Unit,
    onRemoveTrack: (LocalTrack) -> Unit
) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Koleksi", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("${tracks.size} lagu lokal", color = Color(0xFFA0A0A0), fontSize = 13.sp)
            }
            Button(onClick = onImport) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(5.dp))
                Text("Tambah")
            }
        }
        Spacer(Modifier.height(14.dp))
        when {
            isLibraryLoading -> EmptyCard("Memuat koleksi musik…")
            tracks.isEmpty() -> EmptyLibraryCard(onImport = onImport)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(tracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isFavorite = track.id in favoriteIds,
                        onPlay = { onPlay(track, tracks) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onRemove = { onRemoveTrack(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoritesScreen(
    modifier: Modifier,
    tracks: List<LocalTrack>,
    favoriteIds: Set<String>,
    onPlay: (LocalTrack, List<LocalTrack>) -> Unit,
    onToggleFavorite: (LocalTrack) -> Unit,
    onUpdateApp: () -> Unit
) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text("Favorit", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        if (tracks.isEmpty()) {
            EmptyCard("Lagu yang kamu sukai akan muncul di sini.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(tracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isFavorite = track.id in favoriteIds,
                        onPlay = { onPlay(track, tracks) },
                        onToggleFavorite = { onToggleFavorite(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistsScreen(
    modifier: Modifier,
    playlists: List<UserPlaylist>,
    tracks: List<LocalTrack>,
    favoriteIds: Set<String>,
    onPlay: (LocalTrack, List<LocalTrack>) -> Unit,
    onToggleFavorite: (LocalTrack) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onImportPlaylist: (String) -> Unit,
    onDownloadPlaylist: (UserPlaylist) -> Unit,
    onRemoveFromPlaylist: (String, String) -> Unit
) {
    var selectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var renamingPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importUrl by remember { mutableStateOf("") }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Buat Playlist Baru") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    singleLine = true,
                    placeholder = { Text("Nama playlist...") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPlaylistName.isNotBlank()) {
                        onCreatePlaylist(newPlaylistName)
                        newPlaylistName = ""
                        showCreateDialog = false
                    }
                }) {
                    Text("Buat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (renamingPlaylist != null) {
        AlertDialog(
            onDismissRequest = { renamingPlaylist = null },
            title = { Text("Ganti Nama Playlist") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    placeholder = { Text("Nama baru...") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (renameText.isNotBlank()) {
                        onRenamePlaylist(renamingPlaylist!!.id, renameText)
                        renamingPlaylist = null
                    }
                }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingPlaylist = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Impor Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tempel link playlist Spotify atau YouTube:", fontSize = 13.sp, color = Color(0xFFA0A0A0))
                    OutlinedTextField(
                        value = importUrl,
                        onValueChange = { importUrl = it },
                        singleLine = true,
                        placeholder = { Text("https://open.spotify.com/playlist/...") }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (importUrl.isNotBlank()) {
                        onImportPlaylist(importUrl)
                        importUrl = ""
                        showImportDialog = false
                    }
                }) {
                    Text("Impor")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    val selectedPlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        if (selectedPlaylist != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selectedPlaylistId = null }) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Kembali")
                }
                Text(selectedPlaylist.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { onDownloadPlaylist(selectedPlaylist) }) {
                    Icon(Icons.Rounded.Download, contentDescription = "Download Semua", tint = Color(0xFF1DB954))
                }
                IconButton(onClick = {
                    onDeletePlaylist(selectedPlaylist.id)
                    selectedPlaylistId = null
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Hapus Playlist", tint = Color(0xFFA0A0A0))
                }
            }
            Spacer(Modifier.height(10.dp))
            val playlistTracks = selectedPlaylist.trackIds.mapNotNull { id -> tracks.firstOrNull { it.id == id } }
            if (playlistTracks.isEmpty()) {
                EmptyCard("Playlist ini masih kosong. Tekan ikon + pada lagu untuk menambahkannya.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(playlistTracks, key = { it.id }) { track ->
                        TrackRow(
                            track = track,
                            isFavorite = track.id in favoriteIds,
                            onPlay = { onPlay(track, playlistTracks) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onRemove = { onRemoveFromPlaylist(selectedPlaylist.id, track.id) }
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Playlist", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { showImportDialog = true }) {
                    Text("Impor")
                }
                Button(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Buat")
                }
            }
            Spacer(Modifier.height(14.dp))
            if (playlists.isEmpty()) {
                EmptyCard("Belum ada playlist. Tekan tombol + Buat atau Impor dari Spotify/YouTube.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(playlists, key = { it.id }) { pl ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF171717)),
                            modifier = Modifier.fillMaxWidth().clickable { selectedPlaylistId = pl.id }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = Color(0xFF1DB954), modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${pl.trackIds.size} lagu", color = Color(0xFFA0A0A0), fontSize = 12.sp)
                                }
                                IconButton(onClick = {
                                    renameText = pl.name
                                    renamingPlaylist = pl
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Ganti nama", tint = Color(0xFFA0A0A0))
                                }
                                IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = Color(0xFFA0A0A0))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val artworkCache = android.util.LruCache<String, ImageBitmap>(40)

@Composable
private fun rememberOnlineArtwork(url: String?): ImageBitmap? {
    var bitmap by remember(url) { mutableStateOf(url?.let { artworkCache.get(it) }) }
    LaunchedEffect(url) {
        if (url != null && bitmap == null) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8_000
                        readTimeout = 8_000
                    }
                    try {
                        if (conn.responseCode in 200..299) {
                            conn.inputStream.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                        } else null
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
            }
            if (loaded != null) {
                artworkCache.put(url, loaded)
                bitmap = loaded
            }
        }
    }
    return bitmap
}

@Composable
private fun NetworkArtwork(
    url: String?,
    modifier: Modifier = Modifier,
    corner: Dp = 12.dp
) {
    val bitmap = rememberOnlineArtwork(url)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(corner))
            .background(Color(0xFF222226)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color(0xFF1DB954),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun FullPlayerScreen(
    modifier: Modifier,
    track: LocalTrack,
    artworkUrl: String?,
    isPlaying: Boolean,
    isFavorite: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    controller: MediaController?,
    playbackRevision: Int,
    onBack: () -> Unit,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var position by remember(controller, track.id) { mutableLongStateOf(controller?.currentPosition?.coerceAtLeast(0L) ?: 0L) }
    var duration by remember(controller, track.id) { mutableLongStateOf(track.durationMs) }
    LaunchedEffect(controller, playbackRevision, track.id) {
        while (true) {
            controller?.let { player ->
                position = player.currentPosition.coerceAtLeast(0L)
                duration = player.duration.takeIf { it > 0L } ?: track.durationMs
            }
            delay(100)
        }
    }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volumeFraction by remember {
        mutableStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }

    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var lyrics by remember(track.id) { mutableStateOf<SongLyrics?>(null) }
    var isLoadingLyrics by remember(track.id) { mutableStateOf(false) }

    LaunchedEffect(showLyrics, track.id) {
        if (showLyrics && lyrics == null) {
            isLoadingLyrics = true
            try {
                lyrics = com.harumusic.app.OnlineMusicService.fetchLyrics(track.title, track.artist, duration)
            } finally {
                isLoadingLyrics = false
            }
        }
    }
    BackHandler(onBack = onBack)
    val onlineBackground = rememberOnlineArtwork(artworkUrl)
    val cover = remember(track.artwork, onlineBackground) {
        onlineBackground ?: track.artwork?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    val shape = RoundedCornerShape(40.dp)

    val artwork: @Composable (Modifier) -> Unit = { artworkModifier ->
        when {
            showLyrics -> androidx.compose.runtime.key(track.id) {
                LyricsBox(isLoadingLyrics, lyrics, position, onSeek, artworkModifier.aspectRatio(1f))
            }
            artworkUrl != null -> NetworkArtwork(artworkUrl, artworkModifier, 19.dp)
            else -> AlbumArtwork(track, artworkModifier.aspectRatio(1f), 19.dp)
        }
    }
    val controls: @Composable () -> Unit = {
        PlayerControlsContent(
            track = track,
            position = position,
            duration = duration,
            isPlaying = isPlaying,
            isFavorite = isFavorite,
            shuffleEnabled = shuffleEnabled,
            repeatMode = repeatMode,
            showLyrics = showLyrics,
            volumeFraction = volumeFraction,
            onBack = onBack,
            onToggleLyrics = { showLyrics = !showLyrics },
            onSeek = onSeek,
            onToggleFavorite = onToggleFavorite,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onPrevious = onPrevious,
            onTogglePlayback = onTogglePlayback,
            onNext = onNext,
            onVolumeChange = { fraction ->
                volumeFraction = fraction
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (fraction * maxVolume).toInt(), 0)
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF37313D), Color(0xFF101420), Color(0xFF382522)))),
        contentAlignment = Alignment.Center
    ) {
        cover?.let {
            val softCover = remember(it) {
                android.graphics.Bitmap.createScaledBitmap(it.asAndroidBitmap(), 12, 12, true).asImageBitmap()
            }
            Image(softCover, null, Modifier.matchParentSize().blur(56.dp), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.49f)))
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            border = BorderStroke(1.dp, Color(0xFF454047)),
            shape = shape,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp).widthIn(max = if (isLandscape) 760.dp else 376.dp)
                .fillMaxWidth().shadow(22.dp, shape)
        ) {
            val panel = Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFF26252B), Color(0xFF211B20))))
            if (isLandscape) {
                Row(
                    modifier = panel.fillMaxHeight().padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        artwork(Modifier.fillMaxHeight())
                    }
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) { controls() }
                }
            } else {
                Column(
                    modifier = panel.verticalScroll(rememberScrollState()).padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    artwork(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    controls()
                }
            }
        }
    }
}

@Composable
private fun LyricsBox(
    isLoading: Boolean,
    lyrics: SongLyrics?,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF141416))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator()
        } else if (lyrics != null && lyrics.lines.any { it.text.isNotBlank() }) {
            val listState = rememberLazyListState()
            val activeIndex = lyrics.lines.activeAt(positionMs)
            LaunchedEffect(activeIndex) {
                listState.animateScrollToItem((activeIndex - 1).coerceAtLeast(0))
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(lyrics.lines.size) { index ->
                    val line = lyrics.lines[index]
                    if (line.text.isNotBlank()) {
                        val active = index == activeIndex
                        Text(
                            text = line.text,
                            modifier = Modifier.fillMaxWidth().clickable { onSeek(line.timeMs) }
                                .padding(vertical = 8.dp),
                            color = if (active) Color.White else Color(0xFF9A969E),
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 19.sp,
                            lineHeight = 25.sp
                        )
                    } else {
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Text(
                    text = lyrics?.plain ?: "Lirik tidak tersedia.",
                    color = Color(0xFFE5E5EA),
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )
            }
        }
    }
}

@Composable
private fun PlayerControlsContent(
    track: LocalTrack,
    position: Long,
    duration: Long,
    isPlaying: Boolean,
    isFavorite: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    showLyrics: Boolean,
    volumeFraction: Float,
    onBack: () -> Unit,
    onToggleLyrics: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val addToPlaylist = LocalOnRequestAddToPlaylist.current
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(track.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = Color(0xFFAEAEB2), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Rounded.MoreHoriz, "Opsi pemutar", tint = Color(0xFFAEAEB2))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text(if (showLyrics) "Tampilkan sampul" else "Tampilkan lirik") }, onClick = { menuOpen = false; onToggleLyrics() })
                DropdownMenuItem(text = { Text("Tambahkan ke playlist") }, onClick = { menuOpen = false; addToPlaylist(track) })
                DropdownMenuItem(text = { Text(if (shuffleEnabled) "Matikan putar acak" else "Aktifkan putar acak") }, onClick = { menuOpen = false; onToggleShuffle() })
                val repeatLabel = when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> "satu lagu"
                    Player.REPEAT_MODE_ALL -> "semua lagu"
                    else -> "mati"
                }
                DropdownMenuItem(text = { Text("Ulangi: $repeatLabel") }, onClick = { onCycleRepeat() })
                DropdownMenuItem(text = { Text("Tutup pemutar") }, onClick = { menuOpen = false; onBack() })
            }
        }
    }
    PlayerSlider(
        value = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
        onValueChange = { fraction -> onSeek((fraction * duration).toLong()) },
        modifier = Modifier.fillMaxWidth(),
        enabled = duration > 0L,
        label = "Posisi lagu"
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatDuration(position), color = Color(0xFF8E8E93), fontSize = 11.sp)
        Text("-${formatDuration((duration - position).coerceAtLeast(0L))}", color = Color(0xFF8E8E93), fontSize = 11.sp)
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onToggleFavorite) {
            Icon(
                if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = "Favorit",
                tint = if (isFavorite) Color(0xFFFFD60A) else Color(0xFFAEAEB2)
            )
        }
        IconButton(onClick = onPrevious) {
            Icon(Icons.Rounded.FastRewind, contentDescription = "Sebelumnya", tint = Color.White, modifier = Modifier.size(34.dp))
        }
        IconButton(onClick = onTogglePlayback, modifier = Modifier.size(64.dp)) {
            Icon(
                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Jeda" else "Putar",
                tint = Color.White,
                modifier = Modifier.size(46.dp)
            )
        }
        IconButton(onClick = onNext) {
            Icon(Icons.Rounded.FastForward, contentDescription = "Berikutnya", tint = Color.White, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.size(48.dp))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.VolumeDown, contentDescription = null, tint = Color(0xFF8E8E93), modifier = Modifier.size(18.dp))
        PlayerSlider(volumeFraction, onVolumeChange, Modifier.weight(1f), label = "Volume")
        Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = Color(0xFF8E8E93), modifier = Modifier.size(18.dp))
    }
    Spacer(Modifier.height(10.dp))
    Surface(
        onClick = {
            try {
                val action = if (android.os.Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS
                context.startActivity(Intent(action))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "Pengaturan audio tidak tersedia", Toast.LENGTH_SHORT).show()
            }
        },
        color = Color(0xFF393539),
        border = BorderStroke(1.dp, Color(0xFF4B454B)),
        shape = RoundedCornerShape(50),
        modifier = Modifier.padding(bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Image(painterResource(R.drawable.harumusic_logo), contentDescription = null, modifier = Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)))
            Text("Haru", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier,
    label: String,
    enabled: Boolean = true
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.semantics { contentDescription = label },
        enabled = enabled,
        thumb = { Spacer(Modifier.size(0.dp)) },
        track = { state ->
            Box(Modifier.fillMaxWidth().height(5.dp).background(Color(0xFF565157), CircleShape)) {
                if (state.value > 0f) {
                    Box(Modifier.fillMaxWidth(state.value).fillMaxHeight().background(Color(0xFFF5F3F5), CircleShape))
                }
            }
        }
    )
}

@Composable
private fun MiniPlayer(
    track: LocalTrack,
    artworkUrl: String?,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onTogglePlayback: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF142338))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (artworkUrl != null) {
            NetworkArtwork(url = artworkUrl, modifier = Modifier.size(42.dp), corner = 8.dp)
        } else {
            AlbumArtwork(track, Modifier.size(42.dp), corner = 8.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color(0xFFA0A0A0), fontSize = 10.sp)
        }
        IconButton(onClick = onTogglePlayback) {
            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (isPlaying) "Jeda" else "Putar")
        }
    }
}

@Composable
private fun TrackRow(
    track: LocalTrack,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRemove: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onPlay)
            .padding(vertical = 5.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArtwork(track, Modifier.size(48.dp), corner = 10.dp)
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(
                "${track.artist} · ${track.album}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = Color(0xFFA0A0A0),
                fontSize = 11.sp
            )
        }
        val onRequestAddToPlaylist = LocalOnRequestAddToPlaylist.current
        IconButton(onClick = { onRequestAddToPlaylist(track) }) {
            Icon(
                Icons.Rounded.PlaylistAdd,
                contentDescription = "Tambahkan ke playlist",
                tint = Color(0xFFA0A0A0),
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) "Hapus dari favorit" else "Tambahkan ke favorit",
                tint = if (isFavorite) MaterialTheme.colorScheme.primary else Color(0xFFA0A0A0),
                modifier = Modifier.size(19.dp)
            )
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.Close, contentDescription = "Hapus lagu", tint = Color(0xFFA0A0A0))
            }
        }
    }
}

@Composable
private fun AlbumArtwork(track: LocalTrack?, modifier: Modifier, corner: androidx.compose.ui.unit.Dp) {
    val artworkBitmap = remember(track?.id, track?.artwork?.contentHashCode()) {
        track?.artwork?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF164477), Color(0xFF2585E8), Color(0xFF102E52))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (artworkBitmap != null) {
            Image(
                bitmap = artworkBitmap,
                contentDescription = "Sampul ${track?.title ?: "lagu"}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(42.dp))
        }
    }
}

@Composable
private fun EmptyLibraryCard(onImport: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171717))) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            Text("Koleksimu masih kosong", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Pilih file audio dari perangkat untuk mulai mendengarkan. File tetap tersimpan di perangkat.",
                color = Color(0xFFA0A0A0),
                fontSize = 13.sp
            )
            Button(onClick = onImport) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Pilih musik")
            }
        }
    }
}

@Composable
private fun EmptyCard(message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171717))) {
        Text(message, modifier = Modifier.padding(18.dp), color = Color(0xFFA0A0A0), fontSize = 13.sp)
    }
}

private fun formatDuration(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0L) / 1_000L
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}
