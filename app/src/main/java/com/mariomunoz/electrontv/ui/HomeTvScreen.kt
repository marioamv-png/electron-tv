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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mariomunoz.electrontv.ElectronTvViewModel
import com.mariomunoz.electrontv.data.TvAlbum
import com.mariomunoz.electrontv.data.TvNavDestination
import com.mariomunoz.electrontv.data.TvTrack

@Composable
fun HomeTvScreen(
    vm: ElectronTvViewModel,
    palette: TvThemePalette,
    onVoiceSearch: () -> Unit
) {
    val tracks by vm.tracks.collectAsState()
    val albums by vm.albums.collectAsState()
    val settings by vm.settings.collectAsState()

    val recentTracks = remember(tracks, settings.recentTrackIds) {
        val byId = tracks.associateBy { it.id }
        settings.recentTrackIds.mapNotNull { byId[it] }
    }
    val lovedTracks = remember(tracks) { tracks.filter { it.love == 1 }.take(15) }
    val recentlyAdded = remember(tracks) { tracks.sortedByDescending { it.dateAdded }.take(15) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // VLC-style Top Hero & Instant Search Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.horizontalGradient(listOf(palette.accent.copy(alpha = 0.22f), palette.surface)))
                    .border(1.dp, palette.accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Electron TV", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${tracks.size} canciones · ${albums.size} álbumes · Listo para Smart TV",
                        color = palette.textSecondary,
                        fontSize = 15.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionButton("Buscar", palette, Icons.Filled.Search, primary = true) {
                        vm.navigate(TvNavDestination.SEARCH)
                    }
                    TvActionButton("Voz", palette, Icons.Filled.Mic) { onVoiceSearch() }
                    TvActionButton("Aleatorio", palette, Icons.Filled.Shuffle) {
                        if (tracks.isNotEmpty()) vm.playTracks(tracks.shuffled(), 0, openNowPlaying = true)
                    }
                    TvActionButton("USB / Actualizar", palette, Icons.Filled.Refresh) { vm.scanLibrary() }
                }
            }
        }

        // VLC-style Quick Browse Tiles Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Explorar", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                val shortcuts = listOf(
                    Triple("Buscar", Icons.Filled.Search, TvNavDestination.SEARCH),
                    Triple("Álbumes", Icons.Filled.Album, TvNavDestination.ALBUMS),
                    Triple("Artistas", Icons.Filled.Person, TvNavDestination.ARTISTS),
                    Triple("Carpetas / USB", Icons.Filled.Folder, TvNavDestination.FOLDERS),
                    Triple("Red / Radio", Icons.Filled.Radio, TvNavDestination.STREAMS),
                    Triple("Listas", Icons.Filled.QueueMusic, TvNavDestination.PLAYLISTS),
                    Triple("Ecualizador", Icons.Filled.GraphicEq, TvNavDestination.EQUALIZER),
                    Triple("Estudio Mp3tag", Icons.Filled.Tag, TvNavDestination.MP3TAG),
                    Triple("Ajustes", Icons.Filled.Settings, TvNavDestination.SETTINGS)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(shortcuts) { (label, icon, dest) ->
                        VlcTileCard(label = label, icon = icon, palette = palette) { vm.navigate(dest) }
                    }
                }
            }
        }

        // Recently Played Carousel (Continue Listening)
        if (recentTracks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Continuar escuchando", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(recentTracks, key = { "rec-${it.id}" }) { tr ->
                            VlcTrackCarouselCard(track = tr, palette = palette) {
                                val idx = recentTracks.indexOf(tr).coerceAtLeast(0)
                                vm.playTracks(recentTracks, idx, openNowPlaying = true)
                            }
                        }
                    }
                }
            }
        }

        // Albums Horizontal Carousel
        if (albums.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Álbumes (${albums.size})", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(albums.take(24), key = { "home-alb-${it.key}" }) { alb ->
                            VlcAlbumCarouselCard(album = alb, palette = palette) {
                                vm.playTracks(alb.tracks, 0, openNowPlaying = true)
                            }
                        }
                    }
                }
            }
        }

        // Loved Tracks Carousel
        if (lovedTracks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Tus favoritas ♥", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(lovedTracks, key = { "fav-${it.id}" }) { tr ->
                            VlcTrackCarouselCard(track = tr, palette = palette) {
                                val idx = lovedTracks.indexOf(tr).coerceAtLeast(0)
                                vm.playTracks(lovedTracks, idx, openNowPlaying = true)
                            }
                        }
                    }
                }
            }
        }

        // Recently Added Carousel
        if (recentlyAdded.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Añadidas recientemente", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(recentlyAdded, key = { "new-${it.id}" }) { tr ->
                            VlcTrackCarouselCard(track = tr, palette = palette) {
                                val idx = recentlyAdded.indexOf(tr).coerceAtLeast(0)
                                vm.playTracks(recentlyAdded, idx, openNowPlaying = true)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VlcTileCard(
    label: String,
    icon: ImageVector,
    palette: TvThemePalette,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.07f else 1f, label = "tileScale")
    Column(
        modifier = Modifier
            .width(154.dp)
            .height(106.dp)
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) palette.accent else palette.surface)
            .border(BorderStroke(if (focused) 2.5.dp else 1.dp, if (focused) Color.White else palette.border), RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (focused) Color.White.copy(alpha = 0.22f) else palette.accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (focused) Color.White else palette.accent, modifier = Modifier.size(22.dp))
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun VlcAlbumCarouselCard(
    album: TvAlbum,
    palette: TvThemePalette,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "carAlb")
    Column(
        modifier = Modifier
            .width(172.dp)
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) palette.elevated else palette.surface)
            .border(BorderStroke(if (focused) 2.5.dp else 1.dp, if (focused) palette.accent else palette.border), RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        TvAlbumArt(album.albumArtUri, palette, 152.dp, 10.dp)
        Spacer(Modifier.height(8.dp))
        Text(album.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album.artist, color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun VlcTrackCarouselCard(
    track: TvTrack,
    palette: TvThemePalette,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "carTr")
    Column(
        modifier = Modifier
            .width(164.dp)
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) palette.elevated else palette.surface)
            .border(BorderStroke(if (focused) 2.5.dp else 1.dp, if (focused) palette.accent else palette.border), RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        TvAlbumArt(track.albumArtUri, palette, 144.dp, 10.dp)
        Spacer(Modifier.height(8.dp))
        Text(track.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(track.artist, color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
