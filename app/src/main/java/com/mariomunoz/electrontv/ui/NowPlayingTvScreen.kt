package com.mariomunoz.electrontv.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mariomunoz.electrontv.ElectronTvViewModel
import com.mariomunoz.electrontv.data.RepeatModeTv
import com.mariomunoz.electrontv.data.TvNavDestination
import com.mariomunoz.electrontv.data.formatMs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NowPlayingTvScreen(
    vm: ElectronTvViewModel,
    palette: TvThemePalette
) {
    val track by vm.audio.currentTrack.collectAsState()
    val isPlaying by vm.audio.isPlaying.collectAsState()
    val clock by vm.audio.clock.collectAsState()
    val queue by vm.audio.queue.collectAsState()
    val queueIndex by vm.audio.currentIndex.collectAsState()
    val shuffle by vm.audio.shuffle.collectAsState()
    val repeat by vm.audio.repeat.collectAsState()
    val spectrum by vm.audio.spectrum.collectAsState()
    val lyrics by vm.lyrics.collectAsState()
    val lyricsLoading by vm.lyricsLoading.collectAsState()
    val settings by vm.settings.collectAsState()
    val sleepMinutes by vm.sleepTimerMinutesLeft.collectAsState()

    var rightTab by remember { mutableStateOf("visualizer") } // visualizer | lyrics | queue | info
    var syncedMode by remember { mutableStateOf(true) }

    val currentTrack = track
    if (currentTrack == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Sin reproducción activa", color = palette.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Elige una canción desde Álbumes, Artistas o Carpetas / USB con el control remoto.",
                    color = palette.textSecondary,
                    fontSize = 16.sp
                )
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Cinema blurred album art backdrop for Smart TV
        if (!currentTrack.albumArtUri.isNullOrBlank()) {
            AsyncImage(
                model = currentTrack.albumArtUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(48.dp)
                    .alpha(0.24f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(palette.bg.copy(alpha = 0.55f), palette.bg.copy(alpha = 0.94f)))
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            // Left Showcase Column: Giant Cover + Info + Remote Controls
            Column(
                modifier = Modifier
                    .width(420.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TvAlbumArt(uri = currentTrack.albumArtUri, palette = palette, size = 270.dp, cornerRadius = 20.dp)
                Spacer(Modifier.height(20.dp))

                Text(
                    text = currentTrack.title,
                    color = palette.text,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = currentTrack.artist,
                    color = palette.accent,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${currentTrack.album}${if (currentTrack.year > 0) " · ${currentTrack.year}" else ""} · ${currentTrack.codec}",
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(16.dp))

                // Progress bar + timestamps
                val progress = if (clock.durationMs > 0L) {
                    (clock.positionMs.toFloat() / clock.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = palette.accent,
                    trackColor = palette.elevated
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatMs(clock.positionMs), color = palette.textMuted, fontSize = 13.sp)
                    Text(formatMs(clock.durationMs), color = palette.textMuted, fontSize = 13.sp)
                }

                Spacer(Modifier.height(16.dp))

                // Main D-Pad playback controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvActionButton("", palette, icon = Icons.Filled.Shuffle, selected = shuffle) { vm.audio.toggleShuffle() }
                    TvActionButton("", palette, icon = Icons.Filled.SkipPrevious) { vm.audio.previous() }
                    TvActionButton("", palette, icon = Icons.Filled.Replay10) { vm.audio.seekBy(-10_000L) }
                    TvActionButton(
                        text = "",
                        palette = palette,
                        icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        primary = true
                    ) { vm.audio.togglePlayPause() }
                    TvActionButton("", palette, icon = Icons.Filled.Forward10) { vm.audio.seekBy(10_000L) }
                    TvActionButton("", palette, icon = Icons.Filled.SkipNext) { vm.audio.next() }
                    TvActionButton(
                        text = "",
                        palette = palette,
                        icon = if (repeat == RepeatModeTv.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        selected = repeat != RepeatModeTv.OFF
                    ) { vm.audio.cycleRepeat() }
                }

                Spacer(Modifier.height(12.dp))

                // Love, Quick Rating & VLC-style Quick OSD Row (Sleep Timer, Speed, EQ)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionButton(
                        text = if (currentTrack.love == 1) "Favorita" else "Me encanta",
                        palette = palette,
                        icon = if (currentTrack.love == 1) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        selected = currentTrack.love == 1
                    ) { vm.toggleLove(currentTrack) }
                    TvActionButton(
                        text = if (currentTrack.rating > 0) "${currentTrack.rating} ★" else "Valorar",
                        palette = palette,
                        icon = Icons.Filled.Star,
                        selected = currentTrack.rating > 0
                    ) { vm.setRating(currentTrack, (currentTrack.rating % 5) + 1) }
                }

                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionButton(
                        text = if (sleepMinutes > 0) "${sleepMinutes}m" else "Temporizador",
                        palette = palette,
                        icon = Icons.Filled.Bedtime,
                        selected = sleepMinutes > 0
                    ) {
                        val steps = listOf(0, 15, 30, 45, 60)
                        val next = steps.firstOrNull { it > sleepMinutes } ?: 0
                        vm.setSleepTimer(next)
                    }
                    TvActionButton(
                        text = "${settings.playbackSpeed}x",
                        palette = palette,
                        icon = Icons.Filled.Speed,
                        selected = settings.playbackSpeed != 1.0f
                    ) {
                        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                        val next = speeds.firstOrNull { it > settings.playbackSpeed + 0.01f } ?: speeds.first()
                        vm.updateSettings { it.copy(playbackSpeed = next) }
                    }
                    TvActionButton(
                        text = "EQ",
                        palette = palette,
                        icon = Icons.Filled.Equalizer,
                        selected = settings.eqEnabled
                    ) { vm.navigate(TvNavDestination.EQUALIZER) }
                }
            }

            // Right Interactive Stage: Visualizer 4K / Synced Karaoke Lyrics / Queue
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surface.copy(alpha = 0.72f))
                    .padding(20.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionButton("Visualizador", palette, Icons.Filled.GraphicEq, selected = rightTab == "visualizer") {
                        rightTab = "visualizer"
                    }
                    TvActionButton("Letras", palette, Icons.Filled.Lyrics, selected = rightTab == "lyrics") {
                        rightTab = "lyrics"
                    }
                    TvActionButton("Cola (${queue.size})", palette, Icons.Filled.QueueMusic, selected = rightTab == "queue") {
                        rightTab = "queue"
                    }
                    TvActionButton("Info", palette, Icons.Filled.Info, selected = rightTab == "info") {
                        rightTab = "info"
                    }
                }

                Spacer(Modifier.height(18.dp))

                when (rightTab) {
                    "visualizer" -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("bars" to "Barras", "mirror" to "Espejo", "wave" to "Onda", "circle" to "Circular")
                                .forEach { (id, label) ->
                                    TvActionButton(label, palette, selected = settings.visualizerMode == id) {
                                        vm.updateSettings { it.copy(visualizerMode = id) }
                                    }
                                }
                        }
                        Spacer(Modifier.height(16.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.bg.copy(alpha = 0.65f))
                                .padding(16.dp)
                        ) {
                            TvVisualizerCanvas(
                                spectrum = spectrum,
                                mode = settings.visualizerMode,
                                accent = palette.accent,
                                accentSecondary = palette.accentSecondary
                            )
                        }
                    }

                    "lyrics" -> {
                        if (lyrics.syncedLines.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Fuente: ${lyrics.source}", color = palette.textMuted, fontSize = 13.sp)
                                TvActionButton(
                                    text = if (syncedMode) "Ver texto completo" else "Ver sincronizada",
                                    palette = palette
                                ) { syncedMode = !syncedMode }
                            }
                            Spacer(Modifier.height(12.dp))
                        }

                        when {
                            lyricsLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Buscando letra en LRCLIB...", color = palette.textSecondary, fontSize = 18.sp)
                            }
                            lyrics.instrumental -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("♪ Pista instrumental ♪", color = palette.accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            }
                            syncedMode && lyrics.syncedLines.isNotEmpty() -> {
                                val listState = rememberLazyListState()
                                val activeIdx = remember(clock.positionMs, lyrics.syncedLines) {
                                    lyrics.syncedLines.indexOfLast { it.timeMs <= clock.positionMs + 120L }
                                }
                                LaunchedEffect(activeIdx) {
                                    if (activeIdx >= 0) {
                                        listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                                    }
                                }
                                LazyColumn(
                                    state = listState,
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    itemsIndexed(lyrics.syncedLines) { idx, line ->
                                        val active = idx == activeIdx
                                        Text(
                                            text = line.text.ifBlank { "♪" },
                                            color = if (active) Color.White else palette.textMuted.copy(alpha = if (idx < activeIdx) 0.45f else 0.72f),
                                            fontSize = if (active) 28.sp else 20.sp,
                                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                            lineHeight = 34.sp
                                        )
                                    }
                                }
                            }
                            lyrics.plainText.isNotBlank() -> {
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                    Text(
                                        text = lyrics.plainText,
                                        color = palette.text,
                                        fontSize = 19.sp,
                                        lineHeight = 30.sp
                                    )
                                }
                            }
                            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    "No se encontró letra local (.lrc) ni en LRCLIB para esta canción.",
                                    color = palette.textMuted,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }

                    "queue" -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(queue, key = { idx, t -> "${t.id}-$idx" }) { idx, tr ->
                                TvTrackRow(
                                    track = tr,
                                    index = idx,
                                    isCurrent = idx == queueIndex,
                                    isPlaying = isPlaying,
                                    palette = palette,
                                    onClick = { vm.audio.playQueueIndex(idx) }
                                )
                            }
                        }
                    }

                    "info" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Información del medio (VLC Info)", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("Título: ${currentTrack.title}", color = palette.textSecondary, fontSize = 15.sp)
                            Text("Artista: ${currentTrack.artist}", color = palette.textSecondary, fontSize = 15.sp)
                            Text("Álbum: ${currentTrack.album}", color = palette.textSecondary, fontSize = 15.sp)
                            Text("Género: ${currentTrack.genre} · Año: ${if (currentTrack.year > 0) currentTrack.year else "—"}", color = palette.textSecondary, fontSize = 15.sp)
                            Text("Formato: ${currentTrack.codec}${if (currentTrack.bitrateKbps > 0) " · ${currentTrack.bitrateKbps} kbps" else ""}", color = palette.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("Reproducciones: ${currentTrack.playCount} · Duración: ${formatMs(currentTrack.durationMs)}", color = palette.textSecondary, fontSize = 15.sp)
                            Text("Ruta: ${currentTrack.filePath}", color = palette.textMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvVisualizerCanvas(
    spectrum: FloatArray,
    mode: String,
    accent: Color,
    accentSecondary: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val brush = Brush.linearGradient(
            colors = listOf(accent, accentSecondary),
            start = Offset(0f, size.height),
            end = Offset(size.width, 0f)
        )
        val count = spectrum.size.coerceAtLeast(1)

        when (mode) {
            "circle" -> {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseR = minOf(size.width, size.height) * 0.24f
                for (i in spectrum.indices) {
                    val angle = (i.toFloat() / count) * 2f * PI.toFloat() - (PI.toFloat() / 2f)
                    val len = spectrum[i] * minOf(size.width, size.height) * 0.24f + 8f
                    val start = Offset(center.x + cos(angle) * baseR, center.y + sin(angle) * baseR)
                    val end = Offset(center.x + cos(angle) * (baseR + len), center.y + sin(angle) * (baseR + len))
                    drawLine(brush = brush, start = start, end = end, strokeWidth = 6f, cap = StrokeCap.Round)
                }
            }

            "wave" -> {
                val path = Path()
                val step = size.width / (count - 1).coerceAtLeast(1)
                val midY = size.height / 2f
                spectrum.forEachIndexed { i, v ->
                    val x = i * step
                    val signed = if (i % 2 == 0) v else -v
                    val y = midY + signed * (size.height * 0.42f)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path = path, brush = brush, style = Stroke(width = 5f, cap = StrokeCap.Round))
            }

            "mirror" -> {
                val gap = 6f
                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)
                val mid = size.height / 2f
                for (i in spectrum.indices) {
                    val h = (spectrum[i] * (size.height * 0.46f)).coerceAtLeast(6f)
                    val x = i * (barW + gap)
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, mid - h),
                        size = Size(barW, h * 2f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }

            else -> {
                val gap = 6f
                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)
                for (i in spectrum.indices) {
                    val h = (spectrum[i] * (size.height - 16f)).coerceAtLeast(8f)
                    val x = i * (barW + gap)
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
    }
}
