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
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.material.icons.filled.Menu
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mariomunoz.electrontv.data.TvNavDestination
import com.mariomunoz.electrontv.ui.AlbumsTvScreen
import com.mariomunoz.electrontv.ui.ArtistsTvScreen
import com.mariomunoz.electrontv.ui.DisneyTvStyle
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
    val focusManager = LocalFocusManager.current
    // Starts collapsed to icon rail whenever a section is selected; expands automatically when D-Pad focuses the rail
    var railExpanded by remember { mutableStateOf(false) }
    val railWidth by animateDpAsState(if (railExpanded) 216.dp else 66.dp, label = "railWidth")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (palette.id == "disney_plus") DisneyTvStyle.BackdropGradient
                else Brush.radialGradient(listOf(palette.elevated.copy(alpha = 0.55f), palette.bg), radius = 1400f)
            )
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                // Disney+ Style Left Auto-Collapsing TV Navigation Rail
                Column(
                    modifier = Modifier
                        .width(railWidth)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xF50A0D16), palette.surface.copy(alpha = 0.92f))
                            )
                        )
                        .border(1.dp, Color(0x1CFFFFFF))
                        .onFocusChanged { state ->
                            if (!state.hasFocus) railExpanded = false
                        }
                        .padding(horizontal = if (railExpanded) 12.dp else 8.dp, vertical = 14.dp),
                    horizontalAlignment = if (railExpanded) Alignment.Start else Alignment.CenterHorizontally
                ) {
                    // Brand / Expand toggle button
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (railExpanded) Arrangement.Start else Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { railExpanded = !railExpanded }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(palette.accent, palette.accentSecondary)))
                                .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                        )
                        if (railExpanded) {
                            Spacer(Modifier.width(10.dp))
                            Text("ELECTRON", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp, maxLines = 1)
                            Text("+", color = palette.accentSecondary, fontSize = 18.sp, fontWeight = FontWeight.Black)
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        horizontalAlignment = if (railExpanded) Alignment.Start else Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(TvNavDestination.entries) { dest ->
                            TvNavRailItem(
                                label = dest.label,
                                icon = navIcon(dest),
                                selected = activeNav == dest,
                                expanded = railExpanded,
                                palette = palette,
                                onFocusGained = { railExpanded = true },
                                onClick = {
                                    vm.navigate(dest)
                                    // Immediately collapse rail to icon-only mode so content gets maximum TV screen width
                                    railExpanded = false
                                    focusManager.moveFocus(FocusDirection.Right)
                                }
                            )
                        }
                    }

                    if (railExpanded) {
                        Text(
                            "Mario Muñoz · v1.1.1",
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = "Expandir menú",
                            tint = palette.textMuted,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { railExpanded = true }
                        )
                    }
                }

                // Right Main Stage (gets full widescreen width when rail is collapsed to icons!)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onFocusChanged { if (it.hasFocus) railExpanded = false }
                ) {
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

@Composable
private fun TvNavRailItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    expanded: Boolean,
    palette: com.mariomunoz.electrontv.ui.TvThemePalette,
    onFocusGained: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> Color(0x33FFFFFF)
        selected -> palette.accent.copy(alpha = 0.30f)
        else -> Color.Transparent
    }
    val borderColor = when {
        focused -> DisneyTvStyle.FocusWhite
        selected -> palette.accentSecondary.copy(alpha = 0.7f)
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(BorderStroke(if (focused) 2.dp else 1.dp, borderColor), RoundedCornerShape(10.dp))
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocusGained()
            }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = if (expanded) 10.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
    ) {
        if (selected || focused) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (focused) Color.White else palette.accentSecondary)
            )
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (focused || selected) Color.White else palette.textSecondary,
            modifier = Modifier.size(21.dp)
        )
        if (expanded) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                color = if (focused || selected) Color.White else palette.text,
                fontSize = 14.sp,
                fontWeight = if (focused || selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
