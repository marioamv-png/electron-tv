package com.mariomunoz.electrontv

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mariomunoz.electrontv.audio.AudioEngineController
import com.mariomunoz.electrontv.data.LibraryRepository
import com.mariomunoz.electrontv.data.LyricsResult
import com.mariomunoz.electrontv.data.Mp3tagKotlinEngine
import com.mariomunoz.electrontv.data.MusicBrainzReleaseDetail
import com.mariomunoz.electrontv.data.MusicBrainzReleaseSummary
import com.mariomunoz.electrontv.data.OnlineServices
import com.mariomunoz.electrontv.data.TrackOverride
import com.mariomunoz.electrontv.data.TvAlbum
import com.mariomunoz.electrontv.data.TvNavDestination
import com.mariomunoz.electrontv.data.TvPlaylist
import com.mariomunoz.electrontv.data.TvSettings
import com.mariomunoz.electrontv.data.TvStreamItem
import com.mariomunoz.electrontv.data.TvTrack
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ElectronTvViewModel(application: Application) : AndroidViewModel(application) {

    val repository = LibraryRepository(application)

    private val _settings = MutableStateFlow(repository.loadSettings())
    val settings: StateFlow<TvSettings> = _settings.asStateFlow()

    private val _tracks = MutableStateFlow<List<TvTrack>>(emptyList())
    val tracks: StateFlow<List<TvTrack>> = _tracks.asStateFlow()

    private val _playlists = MutableStateFlow(repository.loadPlaylists())
    val playlists: StateFlow<List<TvPlaylist>> = _playlists.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _activeNav = MutableStateFlow(TvNavDestination.HOME)
    val activeNav: StateFlow<TvNavDestination> = _activeNav.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sleepTimerMinutesLeft = MutableStateFlow(0)
    val sleepTimerMinutesLeft: StateFlow<Int> = _sleepTimerMinutesLeft.asStateFlow()
    private var sleepTimerJob: Job? = null

    private val _lyrics = MutableStateFlow(LyricsResult())
    val lyrics: StateFlow<LyricsResult> = _lyrics.asStateFlow()

    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // MusicBrainz Online Tag Source state
    private val _mbResults = MutableStateFlow<List<MusicBrainzReleaseSummary>>(emptyList())
    val mbResults: StateFlow<List<MusicBrainzReleaseSummary>> = _mbResults.asStateFlow()

    private val _mbDetail = MutableStateFlow<MusicBrainzReleaseDetail?>(null)
    val mbDetail: StateFlow<MusicBrainzReleaseDetail?> = _mbDetail.asStateFlow()

    private val _mbLoading = MutableStateFlow(false)
    val mbLoading: StateFlow<Boolean> = _mbLoading.asStateFlow()

    private val overrides = repository.loadOverrides()

    val audio = AudioEngineController(
        context = application,
        scope = viewModelScope,
        onTrackChanged = { tr -> onTrackStarted(tr) },
        onScrobbleThresholdReached = { tr ->
            viewModelScope.launch {
                OnlineServices.scrobbleTrack(_settings.value, tr, nowPlayingOnly = false)
            }
        }
    )

    val filteredTracks: StateFlow<List<TvTrack>> = combine(_tracks, _searchQuery) { all, q ->
        val clean = q.trim().lowercase()
        if (clean.isEmpty()) all
        else all.filter {
            it.title.lowercase().contains(clean) ||
                it.artist.lowercase().contains(clean) ||
                it.album.lowercase().contains(clean) ||
                it.genre.lowercase().contains(clean)
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val albums: StateFlow<List<TvAlbum>> = filteredTracks.combine(_settings) { list, _ ->
        list.groupBy { "${it.album}__${it.albumArtist}" }
            .map { (key, trs) ->
                val sorted = trs.sortedWith(compareBy<TvTrack> { it.discNumber }.thenBy { it.trackNumber }.thenBy { it.title })
                TvAlbum(
                    key = key,
                    name = sorted.first().album,
                    artist = sorted.first().albumArtist,
                    year = sorted.firstNotNullOfOrNull { it.year.takeIf { y -> y > 0 } } ?: 0,
                    albumArtUri = sorted.firstNotNullOfOrNull { it.albumArtUri },
                    tracks = sorted,
                    totalDurationMs = sorted.sumOf { it.durationMs }
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        audio.applySettings(_settings.value)
    }

    fun showMessage(msg: String) {
        _statusBanner.value = msg
        viewModelScope.launch {
            kotlinx.coroutines.delay(3200L)
            if (_statusBanner.value == msg) _statusBanner.value = null
        }
    }

    fun navigate(dest: TvNavDestination) {
        _activeNav.value = dest
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun scanLibrary() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            val scanned = repository.scanSmartTvMusic(overrides)
            _tracks.value = scanned
            _isScanning.value = false
            showMessage("Biblioteca lista: ${scanned.size} canciones")
        }
    }

    private fun onTrackStarted(track: TvTrack) {
        // Increment play count & store in VLC-style Recently Played history
        if (!track.id.startsWith("stream-")) {
            updateTrackOverride(track.id) { cur ->
                (cur ?: TrackOverride()).copy(playCount = track.playCount + 1)
            }
            updateSettings { s ->
                val nextRecent = (listOf(track.id) + s.recentTrackIds.filter { it != track.id }).take(20)
                s.copy(recentTrackIds = nextRecent)
            }
        }
        // Fetch lyrics (local .lrc or LRCLIB)
        viewModelScope.launch {
            _lyricsLoading.value = true
            _lyrics.value = if (track.id.startsWith("stream-")) LyricsResult()
            else OnlineServices.fetchLyrics(repository, track, _settings.value.onlineLyricsEnabled)
            _lyricsLoading.value = false
        }
        // Scrobble Now Playing
        if (!track.id.startsWith("stream-")) {
            viewModelScope.launch {
                OnlineServices.scrobbleTrack(_settings.value, track, nowPlayingOnly = true)
            }
        }
    }

    fun recordSearchQuery(q: String) {
        val clean = q.trim()
        if (clean.length < 2) return
        updateSettings { s ->
            val next = (listOf(clean) + s.recentSearches.filter { !it.equals(clean, ignoreCase = true) }).take(10)
            s.copy(recentSearches = next)
        }
    }

    fun clearSearchHistory() {
        updateSettings { it.copy(recentSearches = emptyList()) }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _sleepTimerMinutesLeft.value = 0
            showMessage("Temporizador de apagado desactivado")
            return
        }
        _sleepTimerMinutesLeft.value = minutes
        showMessage("Temporizador activado: pausa automática en $minutes min")
        sleepTimerJob = viewModelScope.launch {
            var remaining = minutes
            while (remaining > 0) {
                delay(60_000L)
                remaining--
                _sleepTimerMinutesLeft.value = remaining
            }
            audio.stop()
            showMessage("Temporizador finalizado — reproducción detenida")
        }
    }

    fun playNetworkStream(name: String, url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return
        val label = name.trim().ifEmpty { cleanUrl.substringAfter("://").take(36) }
        val streamTrack = TvTrack(
            id = "stream-${cleanUrl.hashCode()}",
            contentUri = cleanUrl,
            filePath = cleanUrl,
            fileName = label,
            folderPath = "Red / Streaming",
            title = label,
            artist = "Streaming en vivo",
            albumArtist = "Red / Radio",
            album = cleanUrl.substringAfter("://").substringBefore('/'),
            genre = "Radio Online",
            codec = "STREAM"
        )
        playTracks(listOf(streamTrack), 0, openNowPlaying = true)
        showMessage("Conectando con $label...")
    }

    fun saveNetworkStream(name: String, url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return
        val label = name.trim().ifEmpty { cleanUrl.substringAfter("://").take(32) }
        val item = TvStreamItem(id = "stream-${System.currentTimeMillis()}", name = label, url = cleanUrl)
        updateSettings { s -> s.copy(savedStreams = listOf(item) + s.savedStreams.filter { it.url != cleanUrl }) }
        showMessage("Emisora «$label» guardada")
    }

    fun deleteNetworkStream(id: String) {
        updateSettings { s -> s.copy(savedStreams = s.savedStreams.filter { it.id != id }) }
    }

    fun playTracks(list: List<TvTrack>, startIndex: Int, openNowPlaying: Boolean = false) {
        if (list.isEmpty()) return
        audio.playQueue(list, startIndex)
        if (openNowPlaying) _activeNav.value = TvNavDestination.NOW_PLAYING
    }

    fun toggleLove(track: TvTrack) {
        val next = when (track.love) {
            0 -> 1
            1 -> -1
            else -> 0
        }
        updateTrackOverride(track.id) { cur -> (cur ?: TrackOverride()).copy(love = next) }
    }

    fun setRating(track: TvTrack, stars: Int) {
        val next = if (track.rating == stars) 0 else stars.coerceIn(0, 5)
        updateTrackOverride(track.id) { cur -> (cur ?: TrackOverride()).copy(rating = next) }
    }

    fun updateSettings(transform: (TvSettings) -> TvSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        audio.applySettings(next)
        viewModelScope.launch { repository.saveSettings(next) }
    }

    fun updateEqBand(bandIndex: Short, levelMb: Int) {
        val bands = audio.setEqBandLevel(bandIndex, levelMb)
        updateSettings { it.copy(eqEnabled = true, eqPresetName = "Personalizado", eqBandsMb = bands) }
    }

    fun selectEqPreset(name: String) {
        val bands = audio.applyEqPreset(name)
        updateSettings { it.copy(eqEnabled = true, eqPresetName = name, eqBandsMb = bands) }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val next = _playlists.value + TvPlaylist(id = "pl-${System.currentTimeMillis()}", name = clean, isSmart = false)
        _playlists.value = next
        viewModelScope.launch { repository.savePlaylists(next) }
        showMessage("Lista «$clean» creada")
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        val next = _playlists.value.map { pl ->
            if (pl.id == playlistId && !pl.isSmart) pl.copy(trackIds = pl.trackIds + trackId) else pl
        }
        _playlists.value = next
        viewModelScope.launch { repository.savePlaylists(next) }
        showMessage("Canción añadida a la lista")
    }

    // ---- Mp3tag Studio TV Batch Operations ----
    fun updateTrackOverride(trackId: String, mutator: (TrackOverride?) -> TrackOverride) {
        val merged = mutator(overrides[trackId])
        overrides[trackId] = merged
        _tracks.value = _tracks.value.map { tr ->
            if (tr.id == trackId) repository.applyOverride(tr, merged) else tr
        }
        viewModelScope.launch { repository.saveOverrides(overrides.toMap()) }
    }

    fun batchApplyMp3tagOverrides(updates: Map<String, TrackOverride>, label: String) {
        if (updates.isEmpty()) return
        for ((id, patch) in updates) {
            val prev = overrides[id] ?: TrackOverride()
            overrides[id] = TrackOverride(
                title = patch.title ?: prev.title,
                artist = patch.artist ?: prev.artist,
                albumArtist = patch.albumArtist ?: prev.albumArtist,
                album = patch.album ?: prev.album,
                genre = patch.genre ?: prev.genre,
                year = patch.year ?: prev.year,
                trackNumber = patch.trackNumber ?: prev.trackNumber,
                trackCount = patch.trackCount ?: prev.trackCount,
                discNumber = patch.discNumber ?: prev.discNumber,
                discCount = patch.discCount ?: prev.discCount,
                composer = patch.composer ?: prev.composer,
                comment = patch.comment ?: prev.comment,
                customTags = patch.customTags ?: prev.customTags,
                customArtFile = patch.customArtFile ?: prev.customArtFile,
                playCount = patch.playCount ?: prev.playCount,
                rating = patch.rating ?: prev.rating,
                love = patch.love ?: prev.love
            )
        }
        _tracks.value = _tracks.value.map { tr ->
            val ov = overrides[tr.id]
            if (ov != null) repository.applyOverride(tr, ov) else tr
        }
        viewModelScope.launch { repository.saveOverrides(overrides.toMap()) }
        showMessage("$label: ${updates.size} pista(s) actualizada(s)")
    }

    fun runMp3tagQuickAction(targetTracks: List<TvTrack>, actionId: String, label: String) {
        val map = targetTracks.associate { tr -> tr.id to Mp3tagKotlinEngine.applyQuickAction(tr, actionId) }
        batchApplyMp3tagOverrides(map, label)
    }

    fun runMp3tagFilenameToTag(targetTracks: List<TvTrack>, pattern: String) {
        val map = mutableMapOf<String, TrackOverride>()
        for (tr in targetTracks) {
            Mp3tagKotlinEngine.parseFilenameToTags(tr, pattern)?.let { map[tr.id] = it }
        }
        if (map.isEmpty()) showMessage("Ningún archivo coincidió con el patrón")
        else batchApplyMp3tagOverrides(map, "Archivo → Tag")
    }

    fun runMp3tagAutoNumber(targetTracks: List<TvTrack>, startAt: Int = 1) {
        val total = startAt + targetTracks.size - 1
        val map = targetTracks.mapIndexed { idx, tr ->
            tr.id to TrackOverride(trackNumber = startAt + idx, trackCount = total)
        }.toMap()
        batchApplyMp3tagOverrides(map, "Autonumeración")
    }

    fun searchMusicBrainz(artist: String, album: String) {
        viewModelScope.launch {
            _mbLoading.value = true
            _mbDetail.value = null
            _mbResults.value = OnlineServices.searchMusicBrainz(artist, album)
            _mbLoading.value = false
        }
    }

    fun selectMusicBrainzRelease(releaseId: String) {
        viewModelScope.launch {
            _mbLoading.value = true
            _mbDetail.value = OnlineServices.fetchMusicBrainzRelease(releaseId)
            _mbLoading.value = false
        }
    }

    fun applyMusicBrainzToTracks(targetTracks: List<TvTrack>) {
        val detail = _mbDetail.value ?: return
        val artUri = detail.coverBytes?.let { repository.saveCustomCover(it) }
        val map = targetTracks.mapIndexed { idx, tr ->
            val mbTr = detail.tracks.getOrNull(idx)
            tr.id to TrackOverride(
                title = mbTr?.title,
                artist = mbTr?.artist ?: detail.albumArtist,
                albumArtist = detail.albumArtist,
                album = detail.title,
                year = detail.year.takeIf { it > 0 },
                genre = detail.genre.takeIf { it.isNotBlank() },
                trackNumber = mbTr?.trackNumber,
                trackCount = mbTr?.trackCount,
                discNumber = mbTr?.discNumber,
                customArtFile = artUri
            )
        }.toMap()
        batchApplyMp3tagOverrides(map, "MusicBrainz (${detail.title})")
        _mbDetail.value = null
        _mbResults.value = emptyList()
    }

    override fun onCleared() {
        audio.release()
        super.onCleared()
    }
}
