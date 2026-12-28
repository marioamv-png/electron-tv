package com.mariomunoz.electrontv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mariomunoz.electrontv.ElectronTvViewModel
import com.mariomunoz.electrontv.data.Mp3tagKotlinEngine
import com.mariomunoz.electrontv.data.TvAlbum
import com.mariomunoz.electrontv.data.formatMs

@Composable
fun AlbumsTvScreen(vm: ElectronTvViewModel, palette: TvThemePalette) {
    val albums by vm.albums.collectAsState()
    val currentTrack by vm.audio.currentTrack.collectAsState()
    val isPlaying by vm.audio.isPlaying.collectAsState()
    var selectedAlbum by remember { mutableStateOf<TvAlbum?>(null) }

    val detail = selectedAlbum
    if (detail != null) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TvActionButton("Volver", palette, Icons.Filled.ArrowBack) { selectedAlbum = null }
                TvAlbumArt(detail.albumArtUri, palette, 96.dp, 14.dp)
                Column(Modifier.weight(1f)) {
                    Text(detail.name, color = palette.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "${detail.artist}${if (detail.year > 0) " · ${detail.year}" else ""} · ${detail.tracks.size} canciones · ${formatMs(detail.totalDurationMs)}",
                        color = palette.textSecondary,
                        fontSize = 15.sp
                    )
                }
                TvActionButton("Reproducir", palette, Icons.Filled.PlayArrow, primary = true) {
                    vm.playTracks(detail.tracks, 0, openNowPlaying = true)
                }
                TvActionButton("Aleatorio", palette, Icons.Filled.Shuffle) {
                    vm.playTracks(detail.tracks.shuffled(), 0, openNowPlaying = true)
                }
            }
            Spacer(Modifier.height(18.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                itemsIndexed(detail.tracks, key = { _, t -> t.id }) { idx, tr ->
                    TvTrackRow(
                        track = tr,
                        index = idx,
                        isCurrent = tr.id == currentTrack?.id,
                        isPlaying = isPlaying,
                        palette = palette,
                        onClick = { vm.playTracks(detail.tracks, idx, openNowPlaying = true) },
                        onLoveClick = { vm.toggleLove(tr) }
                    )
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Álbumes (${albums.size})", color = palette.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            TvActionButton("Actualizar USB / Biblioteca", palette, Icons.Filled.Refresh) { vm.scanLibrary() }
        }
        Spacer(Modifier.height(16.dp))
        if (albums.isEmpty()) {
            EmptyLibraryTvCard(vm, palette)
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 178.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(albums, key = { it.key }) { alb ->
                    TvAlbumCard(album = alb, palette = palette) { selectedAlbum = alb }
                }
            }
        }
    }
}

@Composable
private fun TvAlbumCard(album: TvAlbum, palette: TvThemePalette, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "albScale")
    Column(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) palette.elevated else palette.surface)
            .border(BorderStroke(if (focused) 2.5.dp else 1.dp, if (focused) palette.accent else palette.border), RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        TvAlbumArt(album.albumArtUri, palette, 158.dp, 10.dp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(10.dp))
        Text(album.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            "${album.artist}${if (album.year > 0) " · ${album.year}" else ""}",
            color = palette.textSecondary,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ArtistsTvScreen(vm: ElectronTvViewModel, palette: TvThemePalette) {
    val tracks by vm.filteredTracks.collectAsState()
    val settings by vm.settings.collectAsState()
    val currentTrack by vm.audio.currentTrack.collectAsState()
    val isPlaying by vm.audio.isPlaying.collectAsState()

    val artists = remember(tracks, settings.ignoreArtistPrefixes) {
        tracks.groupBy { it.albumArtist }
            .entries
            .sortedBy { Mp3tagKotlinEngine.stripPrefix(it.key, settings.ignoreArtistPrefixes).lowercase() }
    }
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    val activeTracks = remember(artists, selectedArtist) {
        selectedArtist?.let { name -> artists.firstOrNull { it.key == name }?.value } ?: tracks
    }

    Row(Modifier.fillMaxSize().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.width(290.dp).fillMaxHeight()) {
            Text("Artistas (${artists.size})", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                item {
                    TvActionButton("Todos los artistas", palette, selected = selectedArtist == null, modifier = Modifier.fillMaxWidth()) {
                        selectedArtist = null
                    }
                }
                items(artists, key = { it.key }) { (name, list) ->
                    TvActionButton("$name (${list.size})", palette, selected = selectedArtist == name, modifier = Modifier.fillMaxWidth()) {
                        selectedArtist = name
                    }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${selectedArtist ?: "Todas las canciones"} (${activeTracks.size})", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionButton("Reproducir", palette, Icons.Filled.PlayArrow, primary = true) {
                        vm.playTracks(activeTracks, 0, openNowPlaying = true)
                    }
                    TvActionButton("Aleatorio", palette, Icons.Filled.Shuffle) {
                        vm.playTracks(activeTracks.shuffled(), 0, openNowPlaying = true)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                itemsIndexed(activeTracks, key = { _, t -> t.id }) { idx, tr ->
                    TvTrackRow(tr, idx, tr.id == currentTrack?.id, isPlaying, palette, { vm.playTracks(activeTracks, idx, true) }, { vm.toggleLove(tr) })
                }
            }
        }
    }
}

@Composable
fun GenresTvScreen(vm: ElectronTvViewModel, palette: TvThemePalette) {
    val tracks by vm.filteredTracks.collectAsState()
    val currentTrack by vm.audio.currentTrack.collectAsState()
    val isPlaying by vm.audio.isPlaying.collectAsState()

    val genres = remember(tracks) {
        tracks.groupBy { it.genre }.entries.sortedBy { it.key.lowercase() }
    }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    val activeTracks = remember(genres, selectedGenre) {
        selectedGenre?.let { g -> genres.firstOrNull { it.key == g }?.value } ?: tracks
    }

    Row(Modifier.fillMaxSize().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.width(270.dp).fillMaxHeight()) {
            Text("Géneros (${genres.size})", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                item {
                    TvActionButton("Todos", palette, selected = selectedGenre == null, modifier = Modifier.fillMaxWidth()) { selectedGenre = null }
                }
                items(genres, key = { it.key }) { (name, list) ->
                    TvActionButton("$name (${list.size})", palette, selected = selectedGenre == name, modifier = Modifier.fillMaxWidth()) { selectedGenre = name }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${selectedGenre ?: "Todos los géneros"} (${activeTracks.size})", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                TvActionButton("Reproducir", palette, Icons.Filled.PlayArrow, primary = true) { vm.playTracks(activeTracks, 0, true) }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                itemsIndexed(activeTracks, key = { _, t -> t.id }) { idx, tr ->
                    TvTrackRow(tr, idx, tr.id == currentTrack?.id, isPlaying, palette, { vm.playTracks(activeTracks, idx, true) }, { vm.toggleLove(tr) })
                }
            }
        }
    }
}

@Composable
fun TracksTvScreen(vm: ElectronTvViewModel, palette: TvThemePalette) {
    val tracks by vm.filteredTracks.collectAsState()
    val query by vm.searchQuery.collectAsState()
    val currentTrack by vm.audio.currentTrack.collectAsState()
    val isPlaying by vm.audio.isPlaying.collectAsState()

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Canciones (${tracks.size})", color = palette.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = query,
                onValueChange = { vm.setSearchQuery(it) },
                placeholder = { Text("Buscar título, artista, álbum...", color = palette.textMuted) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.border,
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text
                ),
                modifier = Modifier.weight(1f)
            )
            TvActionButton("Reproducir todo", palette, Icons.Filled.PlayArrow, primary = true) { vm.playTracks(tracks, 0, true) }
            TvActionButton("Aleatorio", palette, Icons.Filled.Shuffle) { vm.playTracks(tracks.shuffled(), 0, true) }
        }
        Spacer(Modifier.height(14.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
            itemsIndexed(tracks, key = { _, t -> t.id }) { idx, tr ->
                TvTrackRow(tr, idx, tr.id == currentTrack?.id, isPlaying, palette, { vm.playTracks(tracks, idx, true) }, { vm.toggleLove(tr) })
            }
        }
    }
}

@Composable
fun PlaylistsTvScreen(vm: ElectronTvViewModel, palette: TvThemePalette) {
    val playlists by vm.playlists.collectAsState()
    val tracks by vm.tracks.collectAsState()
    val currentTrack by vm.audio.currentTrack.collectAsState()
    val isPlaying by vm.audio.isPlaying.collectAsState()

    var selectedId by remember(playlists) { mutableStateOf(playlists.firstOrNull()?.id) }
    var newName by remember { mutableStateOf("") }
    val active = playlists.firstOrNull { it.id == selectedId } ?: playlists.firstOrNull()
    val resolvedTracks = remember(active, tracks) {
        active?.let { Mp3tagKotlinEngine.resolvePlaylistTracks(it, tracks) } ?: emptyList()
    }

    Row(Modifier.fillMaxSize().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.width(300.dp).fillMaxHeight()) {
            Text("Listas y Listas Inteligentes", color = palette.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Nueva lista...", color = palette.textMuted, fontSize = 13.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.text, unfocusedTextColor = palette.text),
                    modifier = Modifier.weight(1f)
                )
                TvActionButton("", palette, Icons.Filled.Add, primary = true) {
                    if (newName.isNotBlank()) {
                        vm.createPlaylist(newName)
                        newName = ""
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                items(playlists, key = { it.id }) { pl ->
                    val prefix = if (pl.isSmart) "✦ " else "♪ "
                    TvActionButton("$prefix${pl.name}", palette, selected = pl.id == active?.id, modifier = Modifier.fillMaxWidth()) {
                        selectedId = pl.id
                    }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${active?.name ?: "Listas"} (${resolvedTracks.size})", color = palette.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionButton("Reproducir", palette, Icons.Filled.PlayArrow, primary = true) { vm.playTracks(resolvedTracks, 0, true) }
                    TvActionButton("Aleatorio", palette, Icons.Filled.Shuffle) { vm.playTracks(resolvedTracks.shuffled(), 0, true) }
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                itemsIndexed(resolvedTracks, key = { idx, t -> "${t.id}-$idx" }) { idx, tr ->
                    TvTrackRow(tr, idx, tr.id == currentTrack?.id, isPlaying, palette, { vm.playTracks(resolvedTracks, idx, true) }, { vm.toggleLove(tr) })
                }
            }
        }
    }
}

@Composable
fun FoldersTvScreen(vm: ElectronTvViewModel, palette: TvThemePalette) {
    val tracks by vm.tracks.collectAsState()
    val currentTrack by vm.audio.currentTrack.collectAsState()
    val isPlaying by vm.audio.isPlaying.collectAsState()

    val folders = remember(tracks) {
        tracks.groupBy { it.folderPath }.entries.sortedBy { it.key.lowercase() }
    }
    var selectedFolder by remember(folders) { mutableStateOf(folders.firstOrNull()?.key) }
    val folderTracks = remember(folders, selectedFolder) {
        folders.firstOrNull { it.key == selectedFolder }?.value ?: emptyList()
    }

    Row(Modifier.fillMaxSize().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.width(340.dp).fillMaxHeight()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Carpetas y USB (${folders.size})", color = palette.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                TvActionButton("", palette, Icons.Filled.Refresh) { vm.scanLibrary() }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                items(folders, key = { it.key }) { (path, list) ->
                    val isUsb = path.startsWith("/storage/") && !path.startsWith("/storage/emulated")
                    val shortName = path.substringAfterLast('/').ifBlank { path }
                    TvActionButton(
                        text = "$shortName (${list.size})",
                        palette = palette,
                        icon = if (isUsb) Icons.Filled.Usb else Icons.Filled.Folder,
                        selected = selectedFolder == path,
                        modifier = Modifier.fillMaxWidth()
                    ) { selectedFolder = path }
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(selectedFolder ?: "Conecta un USB o copia música al TV", color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                TvActionButton("Reproducir carpeta", palette, Icons.Filled.PlayArrow, primary = true) { vm.playTracks(folderTracks, 0, true) }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                itemsIndexed(folderTracks, key = { _, t -> t.id }) { idx, tr ->
                    TvTrackRow(tr, idx, tr.id == currentTrack?.id, isPlaying, palette, { vm.playTracks(folderTracks, idx, true) }, { vm.toggleLove(tr) })
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryTvCard(vm: ElectronTvViewModel, palette: TvThemePalette) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("No se encontraron canciones todavía", color = palette.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            "Conecta una memoria USB con tu música MP3/FLAC/WAV al Smart TV o copia canciones en la carpeta Music y pulsa Actualizar.",
            color = palette.textSecondary,
            fontSize = 15.sp
        )
        Spacer(Modifier.height(18.dp))
        TvActionButton("Escanear almacenamiento y USB", palette, Icons.Filled.Refresh, primary = true) {
            vm.scanLibrary()
        }
    }
}
