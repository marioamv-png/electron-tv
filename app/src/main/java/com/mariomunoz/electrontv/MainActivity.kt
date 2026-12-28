package com.mariomunoz.electrontv

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mariomunoz.electrontv.data.TvNavDestination
import com.mariomunoz.electrontv.ui.AlbumsTvScreen
import com.mariomunoz.electrontv.ui.ArtistsTvScreen
import com.mariomunoz.electrontv.ui.EqualizerTvScreen
import com.mariomunoz.electrontv.ui.FoldersTvScreen
import com.mariomunoz.electrontv.ui.GenresTvScreen
import com.mariomunoz.electrontv.ui.HomeTvScreen
import com.mariomunoz.electrontv.ui.Mp3tagTvScreen
import com.mariomunoz.electrontv.ui.NowPlayingTvScreen
import com.mariomunoz.electrontv.ui.PlaylistsTvScreen
import com.mariomunoz.electrontv.ui.SearchTvScreen
import com.mariomunoz.electrontv.ui.SettingsTvScreen
import com.mariomunoz.electrontv.ui.StreamsTvScreen
import com.mariomunoz.electrontv.ui.TracksTvScreen
import com.mariomunoz.electrontv.ui.TvActionButton
import com.mariomunoz.electrontv.ui.TvAlbumArt
import com.mariomunoz.electrontv.ui.themeById

class MainActivity : ComponentActivity() {

    private val vm: ElectronTvViewModel by viewModels()
    private var lastBackPressedAt = 0L

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            vm.scanLibrary()
        }

    private val voiceSearchLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val spoken = result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                    ?.trim()
                if (!spoken.isNullOrEmpty()) {
                    vm.setSearchQuery(spoken)
                    vm.recordSearchQuery(spoken)
                    vm.navigate(TvNavDestination.SEARCH)
                    vm.showMessage("Búsqueda por voz: «$spoken»")
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestAudioPermissionsAndScan()

        // VLC-style Back button ergonomics: go back to Home first, double-Back to exit
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (vm.activeNav.value != TvNavDestination.HOME) {
                        vm.navigate(TvNavDestination.HOME)
                        return
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastBackPressedAt < 2200L) {
                        finish()
                    } else {
                        lastBackPressedAt = now
                        vm.showMessage("Pulsa Atrás otra vez para salir de Electron")
                    }
                }
            }
        )

        setContent {
            ElectronTvRoot(vm = vm, onVoiceSearch = ::launchVoiceSearch)
        }
    }

    private fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Di el nombre de una canción, artista o álbum...")
        }
        runCatching {
            voiceSearchLauncher.launch(intent)
        }.onFailure {
            vm.navigate(TvNavDestination.SEARCH)
            vm.showMessage("Voz no disponible en este TV; usa el teclado D-Pad integrado")
        }
    }

    private fun requestAudioPermissionsAndScan() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            add(Manifest.permission.RECORD_AUDIO)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            vm.scanLibrary()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    // Handle physical Smart TV Remote buttons globally (including Search & Media keys)
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_SEARCH -> {
                    vm.navigate(TvNavDestination.SEARCH)
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    vm.audio.togglePlayPause()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                    if (!vm.audio.isPlaying.value) vm.audio.togglePlayPause()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    if (vm.audio.isPlaying.value) vm.audio.togglePlayPause()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_NEXT -> {
                    vm.audio.next()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                    vm.audio.previous()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_STOP -> {
                    vm.audio.stop()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    vm.audio.seekBy(10_000L)
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    vm.audio.seekBy(-10_000L)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

private fun navIcon(dest: TvNavDestination): ImageVector = when (dest) {
    TvNavDestination.HOME -> Icons.Filled.Home
    TvNavDestination.SEARCH -> Icons.Filled.Search
    TvNavDestination.NOW_PLAYING -> Icons.Filled.LibraryMusic
    TvNavDestination.ALBUMS -> Icons.Filled.Album
    TvNavDestination.ARTISTS -> Icons.Filled.Person
    TvNavDestination.GENRES -> Icons.Filled.Category
    TvNavDestination.TRACKS -> Icons.Filled.MusicNote
    TvNavDestination.PLAYLISTS -> Icons.Filled.QueueMusic
    TvNavDestination.FOLDERS -> Icons.Filled.Folder
    TvNavDestination.STREAMS -> Icons.Filled.Radio
    TvNavDestination.EQUALIZER -> Icons.Filled.GraphicEq
    TvNavDestination.MP3TAG -> Icons.Filled.Tag
    TvNavDestination.SETTINGS -> Icons.Filled.Settings
}

@Composable
private fun ElectronTvRoot(
    vm: ElectronTvViewModel,
    onVoiceSearch: () -> Unit
) {
    val settings by vm.settings.collectAsState()
    val activeNav by vm.activeNav.collectAsState()
    val currentTrack by vm.audio.currentTrack.collectAsState()
    val isPlaying by vm.audio.isPlaying.collectAsState()
    val statusBanner by vm.statusBanner.collectAsState()

    val palette = themeById(settings.themeId)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                // Left VLC-style TV Navigation Rail (100% D-Pad optimized)
                Column(
                    modifier = Modifier
                        .width(235.dp)
                        .fillMaxHeight()
                        .background(palette.surface)
                        .border(1.dp, palette.border)
                        .padding(horizontal = 14.dp, vertical = 16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(palette.accent, palette.accentSecondary)))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Electron", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "TV 1.1",
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.accent.copy(alpha = 0.18f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                        items(TvNavDestination.entries) { dest ->
                            TvActionButton(
                                text = dest.label,
                                palette = palette,
                                icon = navIcon(dest),
                                selected = activeNav == dest,
                                modifier = Modifier.fillMaxWidth()
                            ) { vm.navigate(dest) }
                        }
                    }

                    Text(
                        "Mario Muñoz · v1.1",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 6.dp, start = 6.dp)
                    )
                }

                // Right Main Stage
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (activeNav) {
                        TvNavDestination.HOME -> HomeTvScreen(vm, palette, onVoiceSearch)
                        TvNavDestination.SEARCH -> SearchTvScreen(vm, palette, onVoiceSearch)
                        TvNavDestination.NOW_PLAYING -> NowPlayingTvScreen(vm, palette)
                        TvNavDestination.ALBUMS -> AlbumsTvScreen(vm, palette)
                        TvNavDestination.ARTISTS -> ArtistsTvScreen(vm, palette)
                        TvNavDestination.GENRES -> GenresTvScreen(vm, palette)
                        TvNavDestination.TRACKS -> TracksTvScreen(vm, palette)
                        TvNavDestination.PLAYLISTS -> PlaylistsTvScreen(vm, palette)
                        TvNavDestination.FOLDERS -> FoldersTvScreen(vm, palette)
                        TvNavDestination.STREAMS -> StreamsTvScreen(vm, palette)
                        TvNavDestination.EQUALIZER -> EqualizerTvScreen(vm, palette)
                        TvNavDestination.MP3TAG -> Mp3tagTvScreen(vm, palette)
                        TvNavDestination.SETTINGS -> SettingsTvScreen(vm, palette)
                    }
                }
            }

            // Bottom Mini Now Playing Bar (always accessible + quick Search button)
            if (activeNav != TvNavDestination.NOW_PLAYING && currentTrack != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .background(palette.surface)
                        .border(1.dp, palette.border)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TvAlbumArt(currentTrack!!.albumArtUri, palette, 50.dp, 8.dp)
                    Column(Modifier.weight(1f)) {
                        Text(currentTrack!!.title, color = palette.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${currentTrack!!.artist} · ${currentTrack!!.album}", color = palette.textSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TvActionButton("", palette, Icons.Filled.Search) { vm.navigate(TvNavDestination.SEARCH) }
                    TvActionButton("", palette, Icons.Filled.SkipPrevious) { vm.audio.previous() }
                    TvActionButton(
                        "",
                        palette,
                        icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        primary = true
                    ) { vm.audio.togglePlayPause() }
                    TvActionButton("", palette, Icons.Filled.SkipNext) { vm.audio.next() }
                    TvActionButton("Pantalla Cine", palette, Icons.Filled.LibraryMusic) {
                        vm.navigate(TvNavDestination.NOW_PLAYING)
                    }
                }
            }
        }

        // Toast Banner
        statusBanner?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 90.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(palette.elevated)
                    .border(1.dp, palette.accent, RoundedCornerShape(99.dp))
                    .padding(horizontal = 22.dp, vertical = 10.dp)
            ) {
                Text(msg, color = palette.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
