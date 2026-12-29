package com.mariomunoz.electrontv.data

import kotlinx.serialization.Serializable

@Serializable
data class TvTrack(
    val id: String,
    val contentUri: String,
    val filePath: String,
    val fileName: String,
    val folderPath: String,
    val title: String,
    val artist: String,
    val albumArtist: String,
    val album: String,
    val genre: String = "Sin género",
    val year: Int = 0,
    val trackNumber: Int = 0,
    val trackCount: Int = 0,
    val discNumber: Int = 1,
    val discCount: Int = 1,
    val durationMs: Long = 0L,
    val bitrateKbps: Int = 0,
    val codec: String = "AUDIO",
    val albumArtUri: String? = null,
    val composer: String = "",
    val comment: String = "",
    val customTags: Map<String, String> = emptyMap(),
    val dateAdded: Long = 0L,
    val playCount: Int = 0,
    val rating: Int = 0, // 0..5
    val love: Int = 0    // -1, 0, 1
)

data class TvAlbum(
    val key: String,
    val name: String,
    val artist: String,
    val year: Int,
    val albumArtUri: String?,
    val tracks: List<TvTrack>,
    val totalDurationMs: Long
)

@Serializable
data class SmartRule(
    val field: String, // title, artist, album, genre, year, rating, love, playCount
    val operator: String, // contains, equals, gte, lte
    val value: String
)

@Serializable
data class TvPlaylist(
    val id: String,
    val name: String,
    val isSmart: Boolean = false,
    val trackIds: List<String> = emptyList(),
    val matchAll: Boolean = true,
    val rules: List<SmartRule> = emptyList(),
    val sortBy: String = "dateAddedDesc",
    val limit: Int = 0
)

@Serializable
data class TvStreamItem(
    val id: String,
    val name: String,
    val url: String
)

@Serializable
data class TvSettings(
    val themeId: String = "disney_plus",
    val playbackSpeed: Float = 1.0f,
    val crossfadeEnabled: Boolean = false,
    val crossfadeSeconds: Int = 4,
    val showVisualizer: Boolean = true,
    val visualizerMode: String = "bars", // bars, mirror, wave, circle
    val onlineLyricsEnabled: Boolean = true,
    val ignoreArtistPrefixes: List<String> = listOf("The ", "Los ", "Las ", "El ", "La "),
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Flat",
    val eqBandsMb: List<Int> = emptyList(), // millibels for Android hardware EQ
    val bassBoostStrength: Int = 0,         // 0..1000
    val virtualizerStrength: Int = 0,       // 0..1000
    val recentTrackIds: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val savedStreams: List<TvStreamItem> = listOf(
        TvStreamItem("stream-lofi", "Lofi Beats Radio (Demo)", "https://streams.ilovemusic.de/iloveradio17.mp3"),
        TvStreamItem("stream-chill", "Chillout Lounge Radio (Demo)", "https://streams.ilovemusic.de/iloveradio7.mp3")
    ),
    val lastFmEnabled: Boolean = false,
    val lastFmApiKey: String = "",
    val lastFmApiSecret: String = "",
    val lastFmSessionKey: String = "",
    val lastFmScrobbleShortTracks: Boolean = false,
    val listenBrainzEnabled: Boolean = false,
    val listenBrainzToken: String = ""
)

@Serializable
data class TrackOverride(
    val title: String? = null,
    val artist: String? = null,
    val albumArtist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val year: Int? = null,
    val trackNumber: Int? = null,
    val trackCount: Int? = null,
    val discNumber: Int? = null,
    val discCount: Int? = null,
    val composer: String? = null,
    val comment: String? = null,
    val customTags: Map<String, String>? = null,
    val customArtFile: String? = null,
    val playCount: Int? = null,
    val rating: Int? = null,
    val love: Int? = null
)

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class LyricsResult(
    val syncedLines: List<LyricLine> = emptyList(),
    val plainText: String = "",
    val instrumental: Boolean = false,
    val source: String = "none"
)

data class MusicBrainzReleaseSummary(
    val id: String,
    val title: String,
    val artist: String,
    val year: Int,
    val country: String,
    val trackCount: Int
)

data class MusicBrainzReleaseTrack(
    val trackNumber: Int,
    val trackCount: Int,
    val discNumber: Int,
    val title: String,
    val artist: String
)

data class MusicBrainzReleaseDetail(
    val id: String,
    val title: String,
    val albumArtist: String,
    val year: Int,
    val genre: String,
    val coverBytes: ByteArray?,
    val tracks: List<MusicBrainzReleaseTrack>
)

enum class RepeatModeTv { OFF, ALL, ONE }

enum class TvNavDestination(val label: String) {
    HOME("Inicio"),
    SEARCH("Buscar"),
    NOW_PLAYING("En reproducción"),
    ALBUMS("Álbumes"),
    ARTISTS("Artistas"),
    GENRES("Géneros"),
    TRACKS("Canciones"),
    PLAYLISTS("Listas"),
    FOLDERS("Carpetas / USB"),
    STREAMS("Red / Radio"),
    EQUALIZER("Ecualizador"),
    MP3TAG("Estudio Mp3tag"),
    SETTINGS("Ajustes")
}

fun formatMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatDurationCompact(ms: Long): String {
    if (ms <= 0L) return "0m"
    val totalMin = ms / 60_000L
    val h = totalMin / 60L
    val m = totalMin % 60L
    return when {
        h > 0 -> "${h}h ${m}m"
        totalMin > 0 -> "${totalMin}m"
        else -> "${ms / 1000L}s"
    }
}
