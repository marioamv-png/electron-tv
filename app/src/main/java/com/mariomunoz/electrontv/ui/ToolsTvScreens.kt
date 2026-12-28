package com.mariomunoz.electrontv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mariomunoz.electrontv.ElectronTvViewModel
import com.mariomunoz.electrontv.audio.BUILTIN_TV_EQ_PRESETS
import com.mariomunoz.electrontv.data.TrackOverride
import com.mariomunoz.electrontv.data.TvTrack

// ---- 1. Hardware Equalizer Screen (100% D-Pad Remote Friendly) ----
@Composable
fun EqualizerTvScreen(vm: ElectronTvViewModel, palette: TvThemePalette) {
    val settings by vm.settings.collectAsState()
    val bands by vm.audio.eqBands.collectAsState()

    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Ecualizador de Audio Smart TV", color = palette.text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text("Usa el control remoto para elegir preajustes o ajustar cada frecuencia.", color = palette.textSecondary, fontSize = 14.sp)
            }
            TvActionButton(
                text = if (settings.eqEnabled) "Ecualizador: ACTIVADO" else "Ecualizador: DESACTIVADO",
                palette = palette,
                primary = settings.eqEnabled
            ) { vm.updateSettings { it.copy(eqEnabled = !it.eqEnabled) } }
        }

        Spacer(Modifier.height(18.dp))

        Text("Preajustes rápidos", color = palette.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            BUILTIN_TV_EQ_PRESETS.keys.take(5).forEach { name ->
                TvActionButton(name, palette, selected = settings.eqPresetName == name) { vm.selectEqPreset(name) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            BUILTIN_TV_EQ_PRESETS.keys.drop(5).forEach { name ->
                TvActionButton(name, palette, selected = settings.eqPresetName == name) { vm.selectEqPreset(name) }
            }
        }

        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .padding(20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            if (bands.isEmpty()) {
                Text("Reproduce una canción para inicializar las bandas del ecualizador hardware del Smart TV.", color = palette.textMuted, fontSize = 15.sp)
            } else {
                bands.forEach { band ->
                    val db = band.levelMb / 100f
                    val freqLabel = if (band.centerFreqHz >= 1000) "${band.centerFreqHz / 1000} kHz" else "${band.centerFreqHz} Hz"
                    val norm = if (band.maxMb > band.minMb) {
                        ((band.levelMb - band.minMb).toFloat() / (band.maxMb - band.minMb).toFloat()).coerceIn(0f, 1f)
                    } else 0.5f

                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(String.format("%+.1f dB", db), color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        TvActionButton("", palette, Icons.Filled.Add) { vm.updateEqBand(band.index, band.levelMb + 200) }
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(130.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(palette.elevated),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(norm.coerceAtLeast(0.06f))
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Brush.verticalGradient(listOf(palette.accent, palette.accentSecondary)))
                            )
                        }
                        TvActionButton("", palette, Icons.Filled.Remove) { vm.updateEqBand(band.index, band.levelMb - 200) }
                        Text(freqLabel, color = palette.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // BassBoost & Virtualizer for TV Soundbars / Speakers
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(palette.surface).padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Refuerzo de Graves (BassBoost)", color = palette.text, fontWeight = FontWeight.Bold)
                    Text("${settings.bassBoostStrength / 10}%", color = palette.accent, fontSize = 14.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionButton("-10%", palette) {
                        vm.updateSettings { it.copy(eqEnabled = true, bassBoostStrength = (it.bassBoostStrength - 100).coerceAtLeast(0)) }
                    }
                    TvActionButton("+10%", palette) {
                        vm.updateSettings { it.copy(eqEnabled = true, bassBoostStrength = (it.bassBoostStrength + 100).coerceAtMost(1000)) }
                    }
                }
            }

            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(palette.surface).padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Sonido Envolvente (Virtualizer)", color = palette.text, fontWeight = FontWeight.Bold)
                    Text("${settings.virtualizerStrength / 10}%", color = palette.accent, fontSize = 14.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionButton("-10%", palette) {
                        vm.updateSettings { it.copy(eqEnabled = true, virtualizerStrength = (it.virtualizerStrength - 100).coerceAtLeast(0)) }
                    }
                    TvActionButton("+10%", palette) {
                        vm.updateSettings { it.copy(eqEnabled = true, virtualizerStrength = (it.virtualizerStrength + 100).coerceAtMost(1000)) }
                    }
                }
            }
        }
    }
}

// ---- 2. Mp3tag Studio for Android TV ----
@Composable
fun Mp3tagTvScreen(vm: ElectronTvViewModel, palette: TvThemePalette) {
    val tracks by vm.tracks.collectAsState()
    val albums by vm.albums.collectAsState()
    val mbResults by vm.mbResults.collectAsState()
    val mbDetail by vm.mbDetail.collectAsState()
    val mbLoading by vm.mbLoading.collectAsState()

    var selectedTrackId by remember(tracks) { mutableStateOf(tracks.firstOrNull()?.id) }
    var batchAlbumMode by remember { mutableStateOf(false) }
    var subTool by remember { mutableStateOf("panel") } // panel | actions | convert | musicbrainz

    val selectedTrack = tracks.firstOrNull { it.id == selectedTrackId } ?: tracks.firstOrNull()
    val batchTargets: List<TvTrack> = remember(selectedTrack, batchAlbumMode, albums) {
        if (selectedTrack == null) emptyList()
        else if (!batchAlbumMode) listOf(selectedTrack)
        else albums.firstOrNull { it.name == selectedTrack.album && it.artist == selectedTrack.albumArtist }?.tracks ?: listOf(selectedTrack)
    }

    var fTitle by remember { mutableStateOf("") }
    var fArtist by remember { mutableStateOf("") }
    var fAlbum by remember { mutableStateOf("") }
    var fYear by remember { mutableStateOf("") }
    var fGenre by remember { mutableStateOf("") }
    var fTrack by remember { mutableStateOf("") }
    var filenamePattern by remember { mutableStateOf("%track% - %artist% - %title%") }

    LaunchedEffect(selectedTrack?.id) {
        selectedTrack?.let {
            fTitle = it.title
            fArtist = it.artist
            fAlbum = it.album
            fYear = if (it.year > 0) it.year.toString() else ""
            fGenre = it.genre
            fTrack = if (it.trackNumber > 0) it.trackNumber.toString() else ""
        }
    }

    Row(Modifier.fillMaxSize().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        // Left: Track Selector
        Column(Modifier.width(330.dp).fillMaxHeight()) {
            Text("Estudio Mp3tag TV", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            TvActionButton(
                text = if (batchAlbumMode) "Modo: Álbum completo (${batchTargets.size})" else "Modo: Pista individual",
                palette = palette,
                selected = batchAlbumMode,
                modifier = Modifier.fillMaxWidth()
            ) { batchAlbumMode = !batchAlbumMode }
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                items(tracks, key = { it.id }) { tr ->
                    TvActionButton(
                        text = "${tr.title} — ${tr.artist}",
                        palette = palette,
                        selected = tr.id == selectedTrack?.id,
                        modifier = Modifier.fillMaxWidth()
                    ) { selectedTrackId = tr.id }
                }
            }
        }

        // Right: Mp3tag Tools
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvActionButton("Panel de Etiquetas", palette, Icons.Filled.Tag, selected = subTool == "panel") { subTool = "panel" }
                TvActionButton("Acciones / Autonum.", palette, Icons.Filled.AutoFixHigh, selected = subTool == "actions") { subTool = "actions" }
                TvActionButton("Archivo → Tag", palette, selected = subTool == "convert") { subTool = "convert" }
                TvActionButton("MusicBrainz Online", palette, Icons.Filled.Public, selected = subTool == "musicbrainz") { subTool = "musicbrainz" }
            }

            Spacer(Modifier.height(16.dp))

            if (selectedTrack == null) {
                Text("Escanea tu música primero para editar etiquetas.", color = palette.textMuted)
            } else {
                when (subTool) {
                    "panel" -> {
                        Text("Editando ${batchTargets.size} archivo(s): ${selectedTrack.fileName}", color = palette.textSecondary, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        val tfColors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.accent, focusedTextColor = palette.text, unfocusedTextColor = palette.text)
                        if (!batchAlbumMode) {
                            OutlinedTextField(value = fTitle, onValueChange = { fTitle = it }, label = { Text("Título") }, colors = tfColors, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = fArtist, onValueChange = { fArtist = it }, label = { Text("Artista") }, colors = tfColors, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = fAlbum, onValueChange = { fAlbum = it }, label = { Text("Álbum") }, colors = tfColors, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = fGenre, onValueChange = { fGenre = it }, label = { Text("Género") }, colors = tfColors, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = fYear, onValueChange = { fYear = it }, label = { Text("Año") }, colors = tfColors, modifier = Modifier.width(120.dp))
                            if (!batchAlbumMode) {
                                OutlinedTextField(value = fTrack, onValueChange = { fTrack = it }, label = { Text("Pista #") }, colors = tfColors, modifier = Modifier.width(110.dp))
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        TvActionButton("Guardar cambios (${batchTargets.size})", palette, Icons.Filled.Save, primary = true) {
                            val map = batchTargets.associate { tr ->
                                tr.id to TrackOverride(
                                    title = if (!batchAlbumMode) fTitle else null,
                                    artist = fArtist,
                                    albumArtist = fArtist,
                                    album = fAlbum,
                                    genre = fGenre,
                                    year = fYear.toIntOrNull(),
                                    trackNumber = if (!batchAlbumMode) fTrack.toIntOrNull() else null
                                )
                            }
                            vm.batchApplyMp3tagOverrides(map, "Guardar Panel Mp3tag")
                        }
                    }

                    "actions" -> {
                        Text("Acciones en lote sobre ${batchTargets.size} pista(s):", color = palette.textSecondary)
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvActionButton("Conversión estándar (Tipo Título + Limpiar espacios)", palette, modifier = Modifier.fillMaxWidth()) {
                                vm.runMp3tagQuickAction(batchTargets, "case_title", "Tipo Título")
                            }
                            TvActionButton("Reemplazar guiones bajos (_) por espacios", palette, modifier = Modifier.fillMaxWidth()) {
                                vm.runMp3tagQuickAction(batchTargets, "underscores", "Limpiar guiones bajos")
                            }
                            TvActionButton("Normalizar «ft.» / «featuring» → «feat.»", palette, modifier = Modifier.fillMaxWidth()) {
                                vm.runMp3tagQuickAction(batchTargets, "feat_normalize", "Normalizar feat.")
                            }
                            TvActionButton("Copiar Artista → Artista del Álbum", palette, modifier = Modifier.fillMaxWidth()) {
                                vm.runMp3tagQuickAction(batchTargets, "copy_album_artist", "Copiar Artista del Álbum")
                            }
                            TvActionButton("Intercambiar Artista ↔ Título", palette, modifier = Modifier.fillMaxWidth()) {
                                vm.runMp3tagQuickAction(batchTargets, "swap_artist_title", "Intercambiar Artista/Título")
                            }
                            TvActionButton("Asistente de Autonumeración (1/${batchTargets.size} ...)", palette, primary = true, modifier = Modifier.fillMaxWidth()) {
                                vm.runMp3tagAutoNumber(batchTargets, 1)
                            }
                        }
                    }

                    "convert" -> {
                        Text("Convertidor Nombre de archivo → Etiquetas (Mp3tag)", color = palette.text, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = filenamePattern,
                            onValueChange = { filenamePattern = it },
                            label = { Text("Patrón (ej. %track% - %artist% - %title%)") },
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.text, unfocusedTextColor = palette.text),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("%track% - %title%", "%artist% - %title%", "%track% - %artist% - %title%").forEach { p ->
                                TvActionButton(p, palette) { filenamePattern = p }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        TvActionButton("Extraer etiquetas a ${batchTargets.size} pista(s)", palette, Icons.Filled.Check, primary = true) {
                            vm.runMp3tagFilenameToTag(batchTargets, filenamePattern)
                        }
                    }

                    "musicbrainz" -> {
                        Text("Fuentes online: MusicBrainz + Cover Art Archive", color = palette.text, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        TvActionButton(
                            text = if (mbLoading) "Consultando MusicBrainz..." else "Buscar «$fArtist — $fAlbum»",
                            palette = palette,
                            icon = Icons.Filled.Search,
                            primary = true
                        ) { vm.searchMusicBrainz(fArtist, fAlbum) }
                        Spacer(Modifier.height(12.dp))

                        val detail = mbDetail
                        if (detail != null) {
                            Text("Álbum seleccionado: ${detail.title} (${detail.year}) · ${detail.tracks.size} pistas", color = palette.accent, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            TvActionButton("Aplicar etiquetas y carátula oficial a ${batchTargets.size} pista(s)", palette, Icons.Filled.Check, primary = true) {
                                vm.applyMusicBrainzToTracks(batchTargets)
                            }
                        } else {
                            mbResults.forEach { rel ->
                                Spacer(Modifier.height(6.dp))
                                TvActionButton(
                                    text = "${rel.title} — ${rel.artist} (${rel.year} · ${rel.trackCount} pistas)",
                                    palette = palette,
                                    modifier = Modifier.fillMaxWidth()
                                ) { vm.selectMusicBrainzRelease(rel.id) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---- 3. Settings, Remote Shortcuts & About Credits Screen ----
@Composable
fun SettingsTvScreen(vm: ElectronTvViewModel, palette: TvThemePalette) {
    val settings by vm.settings.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("Ajustes y Acerca de", color = palette.text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)

        // Credits card requested by user
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.horizontalGradient(listOf(palette.accent.copy(alpha = 0.24f), palette.surface)))
                .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(20.dp)
        ) {
            Text("Electron TV — Android TV", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text("Creado por Mario Muñoz · Versión 1.1.1", color = palette.accent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Reproductor de música optimizado para Smart TV con Media3 ExoPlayer, ecualizador hardware, letras sincronizadas LRCLIB y Estudio Mp3tag.",
                color = palette.textSecondary,
                fontSize = 14.sp
            )
        }

        // Theme selector
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.surface).padding(18.dp)
        ) {
            Text("Tema visual", color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TV_THEMES.take(4).forEach { th ->
                    TvActionButton(th.name, palette, selected = settings.themeId == th.id) {
                        vm.updateSettings { it.copy(themeId = th.id) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TV_THEMES.drop(4).forEach { th ->
                    TvActionButton(th.name, palette, selected = settings.themeId == th.id) {
                        vm.updateSettings { it.copy(themeId = th.id) }
                    }
                }
            }
        }

        // Playback & Lyrics toggles
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.surface).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Reproducción y Servicios Online", color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvActionButton(
                    text = "Letras online LRCLIB: ${if (settings.onlineLyricsEnabled) "SÍ" else "NO"}",
                    palette = palette,
                    selected = settings.onlineLyricsEnabled
                ) { vm.updateSettings { it.copy(onlineLyricsEnabled = !it.onlineLyricsEnabled) } }

                TvActionButton(
                    text = "Velocidad: ${settings.playbackSpeed}x",
                    palette = palette
                ) {
                    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                    val next = speeds.firstOrNull { it > settings.playbackSpeed + 0.01f } ?: speeds.first()
                    vm.updateSettings { it.copy(playbackSpeed = next) }
                }

                TvActionButton(
                    text = "Scrobble < 30s: ${if (settings.lastFmScrobbleShortTracks) "SÍ" else "NO"}",
                    palette = palette,
                    selected = settings.lastFmScrobbleShortTracks
                ) { vm.updateSettings { it.copy(lastFmScrobbleShortTracks = !it.lastFmScrobbleShortTracks) } }
            }
        }

        // Smart TV Remote Shortcuts
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.surface).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Atajos del Control Remoto (Smart TV — estilo VLC)", color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("• Flechas ↑ ↓ ← → : Navegar por Inicio, carruseles, teclado D-Pad del buscador y ecualizador", color = palette.textSecondary, fontSize = 14.sp)
            Text("• Botón Buscar / Micrófono : Abrir Buscador Global instantáneo o dictar por voz", color = palette.textSecondary, fontSize = 14.sp)
            Text("• Botón OK / Enter : Reproducir pista, abrir álbum o activar opción", color = palette.textSecondary, fontSize = 14.sp)
            Text("• Botón Play / Pause del control remoto : Pausar o reanudar desde cualquier pantalla", color = palette.textSecondary, fontSize = 14.sp)
            Text("• Botones Siguiente / Anterior / Avance rápido : Cambiar pista o saltar ±10 segundos", color = palette.textSecondary, fontSize = 14.sp)
            Text("• Botón Atrás (Back) : Regresar a Inicio (doble Atrás para salir sin cortes accidentales)", color = palette.textSecondary, fontSize = 14.sp)
        }
    }
}
