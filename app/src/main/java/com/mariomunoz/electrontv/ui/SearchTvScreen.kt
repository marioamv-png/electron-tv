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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SpaceBar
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mariomunoz.electrontv.ElectronTvViewModel
import com.mariomunoz.electrontv.data.TvAlbum

/**
 * Global VLC-style Smart TV Search:
 * - Left pane: Voice mic button + direct text input + 100% D-Pad on-screen keyboard (A-Z, 0-9) + Recent Searches.
 * - Right pane: Instant grouped results across Albums, Artists, Folders/USB, and Songs.
 */
@Composable
fun SearchTvScreen(
    vm: ElectronTvViewModel,
    palette: TvThemePalette,
    onVoiceSearch: () -> Unit
) {
    val allTracks by vm.tracks.collectAsState()
    val settings by vm.settings.collectAsState()
    val query by vm.searchQuery.collectAsState()
    val currentTrack by vm.audio.currentTrack.collectAsState()
    val isPlaying by vm.audio.isPlaying.collectAsState()

    val cleanQuery = query.trim().lowercase()

    val matchedTracks = remember(allTracks, cleanQuery) {
        if (cleanQuery.isEmpty()) emptyList()
        else allTracks.filter {
            it.title.lowercase().contains(cleanQuery) ||
                it.artist.lowercase().contains(cleanQuery) ||
                it.albumArtist.lowercase().contains(cleanQuery) ||
                it.album.lowercase().contains(cleanQuery) ||
                it.genre.lowercase().contains(cleanQuery) ||
                it.fileName.lowercase().contains(cleanQuery) ||
                it.folderPath.lowercase().contains(cleanQuery) ||
                (it.year > 0 && it.year.toString().contains(cleanQuery))
        }
    }

    val matchedAlbums = remember(matchedTracks) {
        matchedTracks.groupBy { "${it.album}__${it.albumArtist}" }
            .map { (key, list) ->
                val sorted = list.sortedWith(compareBy({ it.discNumber }, { it.trackNumber }))
                TvAlbum(
                    key = key,
                    name = sorted.first().album,
                    artist = sorted.first().albumArtist,
                    year = sorted.firstOrNull { it.year > 0 }?.year ?: 0,
                    albumArtUri = sorted.firstNotNullOfOrNull { it.albumArtUri },
                    tracks = sorted,
                    totalDurationMs = sorted.sumOf { it.durationMs }
                )
            }
    }

    val matchedArtists = remember(matchedTracks) {
        matchedTracks.groupBy { it.albumArtist }.entries.sortedBy { it.key.lowercase() }
    }

    val matchedFolders = remember(matchedTracks) {
        matchedTracks.groupBy { it.folderPath }.entries.sortedBy { it.key.lowercase() }
    }

    val keyRows = listOf(
        listOf("A", "B", "C", "D", "E", "F", "G"),
        listOf("H", "I", "J", "K", "L", "M", "N"),
        listOf("Ñ", "O", "P", "Q", "R", "S", "T"),
        listOf("U", "V", "W", "X", "Y", "Z", "0"),
        listOf("1", "2", "3", "4", "5", "6", "7"),
        listOf("8", "9", "-", "_", ".", "&", "'")
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Left: Smart TV D-Pad Keyboard + Voice + History (Zero popup friction!)
        Column(
            modifier = Modifier
                .width(360.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Buscar en Electron", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                TvActionButton("Voz", palette, Icons.Filled.Mic, primary = true) { onVoiceSearch() }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { vm.setSearchQuery(it) },
                placeholder = { Text("Artista, canción, álbum, género, USB...", color = palette.textMuted, fontSize = 13.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.border,
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Quick keyboard action row
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TvActionButton("Espacio", palette, Icons.Filled.SpaceBar, modifier = Modifier.weight(1f)) {
                    vm.setSearchQuery("$query ")
                }
                TvActionButton("", palette, Icons.Filled.Backspace) {
                    if (query.isNotEmpty()) vm.setSearchQuery(query.dropLast(1))
                }
                TvActionButton("Limpiar", palette, Icons.Filled.Clear) {
                    vm.setSearchQuery("")
                }
            }

            // Built-in D-Pad Grid Keyboard
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                keyRows.forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        row.forEach { ch ->
                            TvKeyCap(label = ch, palette = palette, modifier = Modifier.weight(1f)) {
                                vm.setSearchQuery(query + ch.lowercase())
                            }
                        }
                    }
                }
            }

            // Recent Searches
            if (settings.recentSearches.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Recientes", color = palette.textMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    TvActionButton("Borrar", palette) { vm.clearSearchHistory() }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(settings.recentSearches) { item ->
                        TvActionButton(item, palette, Icons.Filled.History) { vm.setSearchQuery(item) }
                    }
                }
            }
        }

        // Right: Live Grouped VLC-style Results
        Column(Modifier.weight(1f).fillMaxHeight()) {
            if (cleanQuery.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surface.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Búsqueda global instantánea", color = palette.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Escribe con el teclado D-Pad de la izquierda, pulsa «Voz» o usa la tecla Buscar de tu control remoto.",
                            color = palette.textSecondary,
                            fontSize = 15.sp
                        )
                        Text(
                            "Busca al mismo tiempo en Canciones, Álbumes, Artistas, Géneros y Carpetas USB (${allTracks.size} pistas indexadas).",
                            color = palette.textMuted,
                            fontSize = 13.sp
                        )
                    }
                }
            } else if (matchedTracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surface.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Sin resultados para «$query»", color = palette.textSecondary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${matchedTracks.size} canciones · ${matchedAlbums.size} álbumes · ${matchedArtists.size} artistas",
                        color = palette.text,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TvActionButton("Reproducir resultados", palette, Icons.Filled.PlayArrow, primary = true) {
                        vm.recordSearchQuery(query)
                        vm.playTracks(matchedTracks, 0, openNowPlaying = true)
                    }
                }

                Spacer(Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Grouped Albums Row
                    if (matchedAlbums.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Álbumes (${matchedAlbums.size})", color = palette.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(matchedAlbums.take(12), key = { "srch-alb-${it.key}" }) { alb ->
                                        VlcAlbumCarouselCard(album = alb, palette = palette) {
                                            vm.recordSearchQuery(query)
                                            vm.playTracks(alb.tracks, 0, openNowPlaying = true)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Grouped Artists Row
                    if (matchedArtists.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Artistas (${matchedArtists.size})", color = palette.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(matchedArtists.take(15), key = { "srch-art-${it.key}" }) { (artistName, list) ->
                                        TvActionButton("$artistName (${list.size})", palette, Icons.Filled.Person) {
                                            vm.recordSearchQuery(query)
                                            vm.playTracks(list, 0, openNowPlaying = true)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Grouped Folders Row
                    if (matchedFolders.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Carpetas / USB (${matchedFolders.size})", color = palette.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(matchedFolders.take(10), key = { "srch-dir-${it.key}" }) { (dir, list) ->
                                        val shortDir = dir.substringAfterLast('/').ifBlank { dir }
                                        TvActionButton("$shortDir (${list.size})", palette, Icons.Filled.Folder) {
                                            vm.recordSearchQuery(query)
                                            vm.playTracks(list, 0, openNowPlaying = true)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Songs Header + Items
                    item {
                        Text("Canciones (${matchedTracks.size})", color = palette.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    itemsIndexed(matchedTracks, key = { _, t -> "srch-tr-${t.id}" }) { idx, tr ->
                        TvTrackRow(
                            track = tr,
                            index = idx,
                            isCurrent = tr.id == currentTrack?.id,
                            isPlaying = isPlaying,
                            palette = palette,
                            onClick = {
                                vm.recordSearchQuery(query)
                                vm.playTracks(matchedTracks, idx, openNowPlaying = true)
                            },
                            onLoveClick = { vm.toggleLove(tr) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvKeyCap(
    label: String,
    palette: TvThemePalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.12f else 1f, label = "keyCap")
    Box(
        modifier = modifier
            .height(40.dp)
            .scale(scale)
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) palette.accent else palette.elevated)
            .border(BorderStroke(if (focused) 2.dp else 1.dp, if (focused) Color.White else palette.border), RoundedCornerShape(8.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
