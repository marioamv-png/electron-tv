package com.mariomunoz.electrontv.audio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.media.audiofx.Visualizer
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.mariomunoz.electrontv.data.RepeatModeTv
import com.mariomunoz.electrontv.data.TvSettings
import com.mariomunoz.electrontv.data.TvTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

data class EqBandInfo(
    val index: Short,
    val centerFreqHz: Int,
    val levelMb: Int,
    val minMb: Int,
    val maxMb: Int
)

data class PlaybackClockState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

val BUILTIN_TV_EQ_PRESETS: Map<String, List<Float>> = linkedMapOf(
    "Flat" to listOf(0f, 0f, 0f, 0f, 0f),
    "Rock" to listOf(0.55f, 0.25f, -0.25f, 0.45f, 0.65f),
    "Pop" to listOf(-0.1f, 0.4f, 0.5f, 0.1f, -0.15f),
    "Full Bass" to listOf(0.85f, 0.65f, 0.1f, -0.35f, -0.55f),
    "Full Bass & Treble" to listOf(0.6f, 0.2f, -0.35f, 0.45f, 0.7f),
    "Classical" to listOf(0.05f, 0f, 0f, -0.25f, -0.45f),
    "Dance" to listOf(0.7f, 0.35f, -0.2f, 0.3f, 0.45f),
    "Jazz" to listOf(0.35f, 0.15f, -0.15f, 0.25f, 0.4f),
    "Live" to listOf(-0.2f, 0.25f, 0.4f, 0.3f, 0.2f),
    "Cinema TV" to listOf(0.5f, 0.15f, 0.35f, 0.45f, 0.3f)
)

@OptIn(UnstableApi::class)
class AudioEngineController(
    context: Context,
    private val scope: CoroutineScope,
    private val onTrackChanged: (TvTrack) -> Unit,
    private val onScrobbleThresholdReached: (TvTrack) -> Unit
) {
    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var visualizer: Visualizer? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _clock = MutableStateFlow(PlaybackClockState())
    val clock: StateFlow<PlaybackClockState> = _clock.asStateFlow()

    private val _queue = MutableStateFlow<List<TvTrack>>(emptyList())
    val queue: StateFlow<List<TvTrack>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _currentTrack = MutableStateFlow<TvTrack?>(null)
    val currentTrack: StateFlow<TvTrack?> = _currentTrack.asStateFlow()

    private val _shuffle = MutableStateFlow(false)
    val shuffle: StateFlow<Boolean> = _shuffle.asStateFlow()

    private val _repeat = MutableStateFlow(RepeatModeTv.OFF)
    val repeat: StateFlow<RepeatModeTv> = _repeat.asStateFlow()

    private val _eqBands = MutableStateFlow<List<EqBandInfo>>(emptyList())
    val eqBands: StateFlow<List<EqBandInfo>> = _eqBands.asStateFlow()

    private val _spectrum = MutableStateFlow(FloatArray(48) { 0.05f })
    val spectrum: StateFlow<FloatArray> = _spectrum.asStateFlow()

    private var scrobbledTrackId: String? = null
    private var hasRealVisualizerData = false
    private var tickerJob: Job? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val idx = player.currentMediaItemIndex
                val q = _queue.value
                if (idx in q.indices) {
                    _currentIndex.value = idx
                    val tr = q[idx]
                    _currentTrack.value = tr
                    scrobbledTrackId = null
                    onTrackChanged(tr)
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachAudioEffects(audioSessionId)
            }
        })

        attachAudioEffects(player.audioSessionId)
        startClockAndVisualizerLoop()
    }

    private fun attachAudioEffects(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        releaseEffects()

        runCatching {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            val minMb = eq.bandLevelRange[0].toInt()
            val maxMb = eq.bandLevelRange[1].toInt()
            val list = (0 until eq.numberOfBands).map { i ->
                val band = i.toShort()
                EqBandInfo(
                    index = band,
                    centerFreqHz = eq.getCenterFreq(band) / 1000,
                    levelMb = eq.getBandLevel(band).toInt(),
                    minMb = minMb,
                    maxMb = maxMb
                )
            }
            _eqBands.value = list
        }

        runCatching {
            bassBoost = BassBoost(0, sessionId)
        }
        runCatching {
            virtualizer = Virtualizer(0, sessionId)
        }
        runCatching {
            val viz = Visualizer(sessionId).apply {
                captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) {}
                        override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                            if (fft == null || fft.size < 4) return
                            hasRealVisualizerData = true
                            val bars = FloatArray(48)
                            val bins = fft.size / 2
                            for (i in bars.indices) {
                                val bin = ((i.toFloat() / bars.size) * (bins * 0.45f)).toInt().coerceIn(1, bins - 1)
                                val re = fft[bin * 2].toFloat()
                                val im = fft[bin * 2 + 1].toFloat()
                                val mag = hypot(re, im)
                                bars[i] = (mag / 64f).coerceIn(0.04f, 1f)
                            }
                            _spectrum.value = bars
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                enabled = true
            }
            visualizer = viz
        }
    }

    private fun startClockAndVisualizerLoop() {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main) {
            var phase = 0f
            while (isActive) {
                val pos = player.currentPosition.coerceAtLeast(0L)
                val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                    ?: _currentTrack.value?.durationMs
                    ?: 0L
                _clock.value = PlaybackClockState(pos, dur)

                // Scrobble check at 50% or 4 minutes
                val curTrack = _currentTrack.value
                if (curTrack != null && scrobbledTrackId != curTrack.id && dur > 0L && player.isPlaying) {
                    val threshold = minOf(240_000L, dur / 2L)
                    if (pos >= threshold) {
                        scrobbledTrackId = curTrack.id
                        onScrobbleThresholdReached(curTrack)
                    }
                }

                // Fallback smooth musical spectrum when RECORD_AUDIO isn't granted on TV
                if (!hasRealVisualizerData) {
                    if (player.isPlaying) {
                        phase += 0.22f
                        val bars = FloatArray(48) { i ->
                            val norm = i / 48f
                            val bass = (1f - norm * 0.55f)
                            val wave = 0.25f +
                                0.35f * abs(sin(phase * 1.1f + i * 0.27f)) +
                                0.25f * abs(sin(phase * 1.9f - i * 0.14f))
                            (wave * bass).coerceIn(0.06f, 0.96f)
                        }
                        _spectrum.value = bars
                    } else {
                        _spectrum.value = FloatArray(48) { 0.05f }
                    }
                }

                delay(120L)
            }
        }
    }

    fun playQueue(tracks: List<TvTrack>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        _queue.value = tracks
        _currentIndex.value = safeIndex
        val items = tracks.map { tr ->
            MediaItem.Builder()
                .setMediaId(tr.id)
                .setUri(Uri.parse(tr.contentUri))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(tr.title)
                        .setArtist(tr.artist)
                        .setAlbumTitle(tr.album)
                        .setArtworkUri(tr.albumArtUri?.let { Uri.parse(it) })
                        .build()
                )
                .build()
        }
        player.setMediaItems(items, safeIndex, 0L)
        player.prepare()
        player.play()
        val first = tracks[safeIndex]
        _currentTrack.value = first
        scrobbledTrackId = null
        onTrackChanged(first)
    }

    fun playQueueIndex(index: Int) {
        if (index in _queue.value.indices) {
            player.seekTo(index, 0L)
            player.play()
        }
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause()
        else if (player.mediaItemCount > 0) player.play()
    }

    fun next() {
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
    }

    fun previous() {
        if (player.currentPosition > 3500L) player.seekTo(0L)
        else if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
        else player.seekTo(0L)
    }

    fun stop() {
        player.pause()
        player.seekTo(0L)
    }

    fun seekTo(ms: Long) {
        player.seekTo(ms.coerceAtLeast(0L))
    }

    fun seekBy(deltaMs: Long) {
        seekTo(player.currentPosition + deltaMs)
    }

    fun toggleShuffle() {
        val next = !_shuffle.value
        _shuffle.value = next
        player.shuffleModeEnabled = next
    }

    fun cycleRepeat() {
        val next = when (_repeat.value) {
            RepeatModeTv.OFF -> RepeatModeTv.ALL
            RepeatModeTv.ALL -> RepeatModeTv.ONE
            RepeatModeTv.ONE -> RepeatModeTv.OFF
        }
        _repeat.value = next
        player.repeatMode = when (next) {
            RepeatModeTv.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeTv.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeTv.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    fun applySettings(settings: TvSettings) {
        player.playbackParameters = PlaybackParameters(settings.playbackSpeed.coerceIn(0.5f, 2.0f))

        equalizer?.let { eq ->
            runCatching {
                eq.enabled = settings.eqEnabled
                if (settings.eqBandsMb.isNotEmpty()) {
                    val minMb = eq.bandLevelRange[0].toInt()
                    val maxMb = eq.bandLevelRange[1].toInt()
                    settings.eqBandsMb.forEachIndexed { idx, mb ->
                        if (idx < eq.numberOfBands) {
                            eq.setBandLevel(idx.toShort(), mb.coerceIn(minMb, maxMb).toShort())
                        }
                    }
                }
                refreshEqBandsState(eq)
            }
        }
        bassBoost?.let { bb ->
            runCatching {
                bb.enabled = settings.eqEnabled && settings.bassBoostStrength > 0
                bb.setStrength(settings.bassBoostStrength.coerceIn(0, 1000).toShort())
            }
        }
        virtualizer?.let { vz ->
            runCatching {
                vz.enabled = settings.eqEnabled && settings.virtualizerStrength > 0
                vz.setStrength(settings.virtualizerStrength.coerceIn(0, 1000).toShort())
            }
        }
    }

    fun setEqBandLevel(bandIndex: Short, levelMb: Int): List<Int> {
        val eq = equalizer ?: return emptyList()
        return runCatching {
            val minMb = eq.bandLevelRange[0].toInt()
            val maxMb = eq.bandLevelRange[1].toInt()
            eq.setBandLevel(bandIndex, levelMb.coerceIn(minMb, maxMb).toShort())
            refreshEqBandsState(eq)
            _eqBands.value.map { it.levelMb }
        }.getOrDefault(emptyList())
    }

    fun applyEqPreset(presetName: String): List<Int> {
        val eq = equalizer ?: return emptyList()
        val ratios = BUILTIN_TV_EQ_PRESETS[presetName] ?: BUILTIN_TV_EQ_PRESETS["Flat"]!!
        return runCatching {
            val minMb = eq.bandLevelRange[0].toInt()
            val maxMb = eq.bandLevelRange[1].toInt()
            val maxAbs = minOf(abs(minMb), abs(maxMb))
            for (i in 0 until eq.numberOfBands) {
                val r = ratios.getOrElse(i) { ratios.last() }
                val level = (r * maxAbs).toInt().coerceIn(minMb, maxMb)
                eq.setBandLevel(i.toShort(), level.toShort())
            }
            refreshEqBandsState(eq)
            _eqBands.value.map { it.levelMb }
        }.getOrDefault(emptyList())
    }

    private fun refreshEqBandsState(eq: Equalizer) {
        val minMb = eq.bandLevelRange[0].toInt()
        val maxMb = eq.bandLevelRange[1].toInt()
        _eqBands.value = (0 until eq.numberOfBands).map { i ->
            val b = i.toShort()
            EqBandInfo(b, eq.getCenterFreq(b) / 1000, eq.getBandLevel(b).toInt(), minMb, maxMb)
        }
    }

    private fun releaseEffects() {
        runCatching { visualizer?.release() }
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        visualizer = null
        equalizer = null
        bassBoost = null
        virtualizer = null
    }

    fun release() {
        tickerJob?.cancel()
        releaseEffects()
        player.release()
    }
}
