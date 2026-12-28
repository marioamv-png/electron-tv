package com.mariomunoz.electrontv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import com.mariomunoz.electrontv.data.TvTrack
import com.mariomunoz.electrontv.data.formatDurationCompact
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

    var artistMode by remember { mutableStateOf("all") } // all | track | album
    var sortAsc by remember { mutableStateOf(true) }
    var selectedArtist by remember { mutableStateOf<String?>(null) }
    var selectedAlbumKey by remember { mutableStateOf<String?>(null) }

    val artistModeLabel = when (artistMode) {
        "track" -> "Artistas de pista"
        "album" -> "Artistas de álbum"
        else -> "Todos los artistas"
    }

    val artists = remember(tracks, artistMode, sortAsc, settings.ignoreArtistPrefixes) {
        val counts = linkedMapOf<String, Int>()
        for (t in tracks) {
            val names = when (artistMode) {
                "album" -> listOf(t.albumArtist.ifBlank { t.artist })
                "track" -> listOf(t.artist)
                else -> linkedSetOf(t.albumArtist, t.artist).filter { it.isNotBlank() }
            }
            for (n in names) {
                counts[n] = (counts[n] ?: 0) + 1
            }
        }
        val list = counts.entries.map { it.key to it.value }
        val comparator = compareBy<Pair<String, Int>> {
            Mp3tagKotlinEngine.stripPrefix(it.first, settings.ignoreArtistPrefixes).lowercase()
        }
        if (sortAsc) list.sortedWith(comparator) else list.sortedWith(comparator.reversed())
    }

    val artistTracks = remember(tracks, selectedArtist, artistMode) {
        val sel = selectedArtist ?: return@remember tracks
        tracks.filter { t ->
            when (artistMode) {
                "album" -> t.albumArtist.ifBlank { t.artist } == sel
                "track" -> t.artist == sel
                else -> t.albumArtist == sel || t.artist == sel
            }
        }
    }

    val artistAlbums = remember(artistTracks) {
        artistTracks.groupBy { "${it.album}__${it.albumArtist}" }
            .map { (key, list) ->
                val sorted = list.sortedWith(compareBy<TvTrack> { it.discNumber }.thenBy { it.trackNumber }.thenBy { it.title })
                TvAlbum(
                    key = key,
                    name = sorted.first().album,
                    artist = sorted.first().albumArtist.ifBlank { sorted.first().artist },
                    year = sorted.firstNotNullOfOrNull { it.year.takeIf { y -> y > 0 } } ?: 0,
                    albumArtUri = sorted.firstNotNullOfOrNull { it.albumArtUri },
                    tracks = sorted,
                    totalDurationMs = sorted.sumOf { it.durationMs }
                )
            }
            .sortedWith(compareByDescending<TvAlbum> { it.year }.thenBy { it.name.lowercase() })
    }

    val visibleTracks = remember(artistTracks, selectedAlbumKey) {
        val base = if (selectedAlbumKey != null) {
            artistTracks.filter { "${it.album}__${it.albumArtist}" == selectedAlbumKey }
        } else artistTracks
        base.sortedWith(
            compareBy<TvTrack> { it.album.lowercase() }
                .thenBy { it.discNumber }
                .thenBy { it.trackNumber }
                .thenBy { it.title.lowercase() }
        )
    }

    val totalDurationMs = remember(visibleTracks) { visibleTracks.sumOf { it.durationMs } }

    // Exact 3-column Dopamine / Electron Desktop layout tuned so Songs column always has wide readable titles on Smart TV
    Row(modifier = Modifier.fillMaxSize().background(palette.bg)) {
        // ---- COLUMN 1: ARTISTS ----
        Column(modifier = Modifier.width(196.dp).fillMaxHeight().background(palette.surface.copy(alpha = 0.55f))) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(palette.surface)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "${artists.size}",
                        color = palette.accent,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    CompactHeaderChip(
                        text = "$artistModeLabel ▾",
                        palette = palette,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        artistMode = when (artistMode) {
                            "all" -> "track"
                            "track" -> "album"
                            else -> "all"
                        }
                        selectedArtist = null
                        selectedAlbumKey = null
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (selectedArtist != null) {
                        CompactHeaderIcon(Icons.Filled.Close, palette) {
                            selectedArtist = null
                            selectedAlbumKey = null
                        }
                    }
                    CompactHeaderIcon(Icons.Filled.SwapVert, palette) { sortAsc = !sortAsc }
                }
            }
            HorizontalDivider(color = palette.border)

            LazyColumn(
                contentPadding = PaddingValues(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(artists, key = { it.first }) { (name, count) ->
                    val isSelected = selectedArtist == name
                    ArtistListRowItem(
                        name = name,
                        count = count,
                        selected = isSelected,
                        palette = palette
                    ) {
                        selectedArtist = if (isSelected) null else name
                        selectedAlbumKey = null
                    }
                }
            }
        }

        VerticalDivider(color = palette.border)

        // ---- COLUMN 2: ALBUMS (2-column cover grid) ----
        Column(modifier = Modifier.width(232.dp).fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(palette.surface)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${artistAlbums.size}",
                        color = palette.accent,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("Álbumes", color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                if (selectedAlbumKey != null) {
                    CompactHeaderIcon(Icons.Filled.Close, palette) { selectedAlbumKey = null }
                }
            }
            HorizontalDivider(color = palette.border)

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(artistAlbums, key = { it.key }) { alb ->
                    val isSel = selectedAlbumKey == alb.key
                    ArtistAlbumGridTile(
                        album = alb,
                        selected = isSel,
                        palette = palette
                    ) {
                        selectedAlbumKey = if (isSel) null else alb.key
                    }
                }
            }
        }

        VerticalDivider(color = palette.border)

        // ---- COLUMN 3: SONGS (Clean list with number, title, artist·album, 5 stars, heart, duration) ----
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(palette.surface)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${visibleTracks.size}",
                        color = palette.accent,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("Canciones", color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "· ${formatDurationCompact(totalDurationMs)}",
                        color = palette.textMuted,
                        fontSize = 13.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CompactHeaderChip(text = "▷ Reproducir", palette = palette) {
                        if (visibleTracks.isNotEmpty()) vm.playTracks(visibleTracks, 0, openNowPlaying = true)
                    }
                    CompactHeaderIcon(Icons.Filled.Shuffle, palette) {
                        if (visibleTracks.isNotEmpty()) vm.playTracks(visibleTracks.shuffled(), 0, openNowPlaying = true)
                    }
                }
            }
            HorizontalDivider(color = palette.border)

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(visibleTracks, key = { _, t -> t.id }) { idx, tr ->
                    ArtistSongRowItem(
                        track = tr,
                        index = idx,
                        isCurrent = tr.id == currentTrack?.id,
                        isPlaying = isPlaying,
                        palette = palette,
                        onPlay = { vm.playTracks(visibleTracks, idx, openNowPlaying = true) },
                        onRate = { stars -> vm.setRating(tr, stars) },
                        onLove = { vm.toggleLove(tr) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactHeaderChip(
    text: String,
    palette: TvThemePalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (focused) palette.accent.copy(alpha = 0.25f) else Color.Transparent)
            .border(1.dp, if (focused) palette.accent else Color.Transparent, RoundedCornerShape(6.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = if (focused) Color.White else palette.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactHeaderIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    palette: TvThemePalette,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (focused) palette.accent.copy(alpha = 0.28f) else Color.Transparent)
            .border(1.dp, if (focused) palette.accent else Color.Transparent, RoundedCornerShape(6.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = if (focused) Color.White else palette.textSecondary, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun ArtistListRowItem(
    name: String,
    count: Int,
    selected: Boolean,
    palette: TvThemePalette,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused && selected -> palette.accent.copy(alpha = 0.36f)
        selected -> palette.accent.copy(alpha = 0.22f)
        focused -> palette.elevated
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .border(1.5.dp, if (focused) palette.accent else Color.Transparent, RoundedCornerShape(7.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = name,
            color = if (selected) palette.accent else if (focused) Color.White else palette.textSecondary,
            fontSize = 13.5.sp,
            fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "$count",
            color = if (selected) palette.accent.copy(alpha = 0.85f) else palette.textMuted,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun ArtistAlbumGridTile(
    album: TvAlbum,
    selected: Boolean,
    palette: TvThemePalette,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, label = "artAlbScale")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    selected -> palette.accent.copy(alpha = 0.2f)
                    focused -> palette.elevated
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (focused || selected) 2.dp else 0.dp,
                color = if (focused || selected) palette.accent else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        TvAlbumArt(
            uri = album.albumArtUri,
            palette = palette,
            size = 118.dp,
            cornerRadius = 8.dp,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = album.name,
            color = if (selected || focused) Color.White else palette.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${if (album.year > 0) "${album.year} · " else ""}${album.artist}",
            color = palette.textMuted,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ArtistSongRowItem(
    track: TvTrack,
    index: Int,
    isCurrent: Boolean,
    isPlaying: Boolean,
    palette: TvThemePalette,
    onPlay: () -> Unit,
    onRate: (Int) -> Unit,
    onLove: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> palette.elevated
        isCurrent -> palette.accent.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.5.dp, if (focused) palette.accent else Color.Transparent, RoundedCornerShape(8.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onPlay)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            if (isCurrent && isPlaying) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
            } else {
                Text(
                    text = "${if (track.trackNumber > 0) track.trackNumber else index + 1}",
                    color = if (isCurrent) palette.accent else palette.textMuted,
                    fontSize = 12.5.sp
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isCurrent) palette.accent else Color.White,
                fontSize = 14.sp,
                fontWeight = if (isCurrent || focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.artist} · ${track.album}",
                color = palette.textMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        // 5-star rating (compact so song titles stay wide & readable on TV)
        Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
            for (star in 1..5) {
                Icon(
                    imageVector = if (star <= track.rating) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = "$star estrellas",
                    tint = if (star <= track.rating) Color(0xFFF59E0B) else palette.textMuted.copy(alpha = 0.5f),
                    modifier = Modifier
                        .size(13.dp)
                        .clickable { onRate(star) }
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        // Heart button
        Icon(
            imageVector = if (track.love == 1) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = "Favorita",
            tint = if (track.love == 1) palette.accent else palette.textMuted.copy(alpha = 0.7f),
            modifier = Modifier
                .size(15.dp)
                .clickable(onClick = onLove)
        )
        Spacer(Modifier.width(10.dp))
        // Duration
        Text(
            text = formatMs(track.durationMs),
            color = palette.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.width(38.dp)
        )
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
