package com.mariomunoz.electrontv.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

class LibraryRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val dataDir: File = File(context.filesDir, "electron-tv-data").apply { mkdirs() }
    val coversDir: File = File(dataDir, "covers").apply { mkdirs() }
    val lyricsCacheDir: File = File(dataDir, "lyrics-cache").apply { mkdirs() }

    private val settingsFile = File(dataDir, "settings.json")
    private val playlistsFile = File(dataDir, "playlists.json")
    private val overridesFile = File(dataDir, "track-overrides.json")

    private val audioExtensions = setOf("mp3", "flac", "wav", "ogg", "opus", "m4a", "aac", "wma", "webm", "aiff")

    fun loadSettings(): TvSettings {
        return runCatching {
            if (settingsFile.exists()) json.decodeFromString<TvSettings>(settingsFile.readText())
            else TvSettings()
        }.getOrDefault(TvSettings())
    }

    suspend fun saveSettings(settings: TvSettings) = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(dataDir, "settings.json.tmp")
            tmp.writeText(json.encodeToString(settings))
            tmp.renameTo(settingsFile)
        }
    }

    fun defaultPlaylists(): List<TvPlaylist> = listOf(
        TvPlaylist(
            id = "smart-loved",
            name = "Favoritas",
            isSmart = true,
            rules = listOf(SmartRule("love", "equals", "1")),
            sortBy = "dateAddedDesc"
        ),
        TvPlaylist(
            id = "smart-top-rated",
            name = "Mejor valoradas (4+ ★)",
            isSmart = true,
            rules = listOf(SmartRule("rating", "gte", "4")),
            sortBy = "ratingDesc",
            limit = 100
        ),
        TvPlaylist(
            id = "smart-most-played",
            name = "Más escuchadas",
            isSmart = true,
            rules = listOf(SmartRule("playCount", "gte", "1")),
            sortBy = "playCountDesc",
            limit = 50
        ),
        TvPlaylist(
            id = "smart-recent",
            name = "Añadidas recientemente",
            isSmart = true,
            rules = emptyList(),
            sortBy = "dateAddedDesc",
            limit = 50
        )
    )

    fun loadPlaylists(): List<TvPlaylist> {
        return runCatching {
            if (playlistsFile.exists()) json.decodeFromString<List<TvPlaylist>>(playlistsFile.readText())
            else defaultPlaylists()
        }.getOrDefault(defaultPlaylists())
    }

    suspend fun savePlaylists(list: List<TvPlaylist>) = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(dataDir, "playlists.json.tmp")
            tmp.writeText(json.encodeToString(list))
            tmp.renameTo(playlistsFile)
        }
    }

    fun loadOverrides(): MutableMap<String, TrackOverride> {
        return runCatching {
            if (overridesFile.exists()) {
                json.decodeFromString<Map<String, TrackOverride>>(overridesFile.readText()).toMutableMap()
            } else mutableMapOf()
        }.getOrDefault(mutableMapOf())
    }

    suspend fun saveOverrides(map: Map<String, TrackOverride>) = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(dataDir, "track-overrides.json.tmp")
            tmp.writeText(json.encodeToString(map))
            tmp.renameTo(overridesFile)
        }
    }

    fun saveCustomCover(bytes: ByteArray): String {
        val hash = MessageDigest.getInstance("SHA-1")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
        val file = File(coversDir, "$hash.jpg")
        if (!file.exists()) file.writeBytes(bytes)
        return Uri.fromFile(file).toString()
    }

    /**
     * Fast Smart TV library scan:
     * 1. Queries Android MediaStore (covers internal storage + mounted USB drives indexed by TV).
     * 2. Also scans readable /storage/<USB-UUID> volumes directly in case the TV hasn't indexed a USB stick yet.
     * 3. Merges persisted Mp3tag edits, play counts, ratings, love status, and custom covers.
     */
    suspend fun scanSmartTvMusic(
        overrides: Map<String, TrackOverride>
    ): List<TvTrack> = withContext(Dispatchers.IO) {
        val result = mutableListOf<TvTrack>()
        val seenPaths = HashSet<String>()

        // 1) MediaStore Audio scan
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.DATA)
            add(MediaStore.Audio.Media.DATE_ADDED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
                add(MediaStore.Audio.Media.COMPOSER)
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} > 10000"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) cursor.getColumnIndex(MediaStore.Audio.Media.GENRE) else -1
                val albArtistCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST) else -1
                val composerCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) cursor.getColumnIndex(MediaStore.Audio.Media.COMPOSER) else -1
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE) else -1

                val artBaseUri = Uri.parse("content://media/external/audio/albumart")

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, mediaId).toString()
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val fileName = cursor.getString(nameCol).orEmpty().ifBlank { File(filePath).name }
                    val ext = fileName.substringAfterLast('.', "").lowercase()
                    if (ext.isNotBlank() && ext !in audioExtensions) continue

                    val dedupKey = if (filePath.isNotBlank()) filePath.lowercase() else contentUri
                    if (!seenPaths.add(dedupKey)) continue

                    val albumId = cursor.getLong(albumIdCol)
                    val artUri = if (albumId > 0) ContentUris.withAppendedId(artBaseUri, albumId).toString() else null
                    val rawTrack = cursor.getInt(trackCol)
                    val discNumber = if (rawTrack >= 1000) rawTrack / 1000 else 1
                    val trackNumber = if (rawTrack >= 1000) rawTrack % 1000 else rawTrack

                    val artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Artista desconocido"
                    val albumArtist = (if (albArtistCol >= 0) cursor.getString(albArtistCol) else null)
                        ?.takeIf { it.isNotBlank() } ?: artist
                    val album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Álbum desconocido"
                    val genre = (if (genreCol >= 0) cursor.getString(genreCol) else null)?.takeIf { it.isNotBlank() } ?: "Sin género"
                    val composer = (if (composerCol >= 0) cursor.getString(composerCol) else null).orEmpty()
                    val bitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol) / 1000 else 0

                    val trackId = "ms-$mediaId"
                    val base = TvTrack(
                        id = trackId,
                        contentUri = contentUri,
                        filePath = filePath,
                        fileName = fileName,
                        folderPath = File(filePath).parent ?: "/Almacenamiento",
                        title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast('.'),
                        artist = artist,
                        albumArtist = albumArtist,
                        album = album,
                        genre = genre,
                        year = cursor.getInt(yearCol),
                        trackNumber = trackNumber,
                        discNumber = discNumber.coerceAtLeast(1),
                        durationMs = cursor.getLong(durCol),
                        bitrateKbps = bitrate,
                        codec = ext.uppercase().ifBlank { "AUDIO" },
                        albumArtUri = artUri,
                        composer = composer,
                        dateAdded = cursor.getLong(addedCol) * 1000L
                    )
                    result.add(applyOverride(base, overrides[trackId]))
                }
            }
        }

        // 2) Fallback direct scan of mounted USB drives on Smart TV (/storage/<UUID>)
        val storageRoot = File("/storage")
        storageRoot.listFiles()?.forEach { volume ->
            if (volume.isDirectory && volume.canRead() && volume.name !in setOf("emulated", "self")) {
                scanDirectoryFallback(volume, seenPaths, overrides, result)
            }
        }

        result
    }

    private fun scanDirectoryFallback(
        root: File,
        seenPaths: MutableSet<String>,
        overrides: Map<String, TrackOverride>,
        out: MutableList<TvTrack>
    ) {
        val stack = ArrayDeque<File>()
        stack.add(root)
        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (child in children) {
                if (child.isDirectory && !child.name.startsWith(".")) {
                    stack.add(child)
                } else if (child.isFile) {
                    val ext = child.extension.lowercase()
                    if (ext !in audioExtensions) continue
                    val lower = child.absolutePath.lowercase()
                    if (!seenPaths.add(lower)) continue

                    val id = "usb-${lower.hashCode()}"
                    val retriever = MediaMetadataRetriever()
                    var title = child.nameWithoutExtension
                    var artist = "Artista desconocido"
                    var album = "Álbum desconocido"
                    var genre = "Sin género"
                    var year = 0
                    var durationMs = 0L
                    var trackNum = 0

                    runCatching {
                        retriever.setDataSource(child.absolutePath)
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.takeIf { it.isNotBlank() }?.let { genre = it }
                        year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.take(4)?.toIntOrNull() ?: 0
                        durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        trackNum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                            ?.substringBefore("/")?.toIntOrNull() ?: 0
                    }
                    runCatching { retriever.release() }

                    val folderCover = findLocalFolderCover(child.parentFile)
                    val base = TvTrack(
                        id = id,
                        contentUri = Uri.fromFile(child).toString(),
                        filePath = child.absolutePath,
                        fileName = child.name,
                        folderPath = child.parent ?: root.absolutePath,
                        title = title,
                        artist = artist,
                        albumArtist = artist,
                        album = album,
                        genre = genre,
                        year = year,
                        trackNumber = trackNum,
                        durationMs = durationMs,
                        codec = ext.uppercase(),
                        albumArtUri = folderCover,
                        dateAdded = child.lastModified()
                    )
                    out.add(applyOverride(base, overrides[id]))
                }
            }
        }
    }

    private fun findLocalFolderCover(dir: File?): String? {
        if (dir == null || !dir.isDirectory) return null
        val names = setOf("cover", "folder", "front", "album", "artwork")
        val exts = setOf("jpg", "jpeg", "png", "webp")
        val found = dir.listFiles()?.firstOrNull { f ->
            f.isFile && f.extension.lowercase() in exts && f.nameWithoutExtension.lowercase() in names
        }
        return found?.let { Uri.fromFile(it).toString() }
    }

    fun readLocalSidecarLyrics(track: TvTrack): String? {
        if (track.filePath.isBlank()) return null
        val audio = File(track.filePath)
        val parent = audio.parentFile ?: return null
        val base = audio.nameWithoutExtension
        for (ext in listOf("lrc", "srt", "txt")) {
            val candidate = File(parent, "$base.$ext")
            if (candidate.exists() && candidate.canRead()) {
                return runCatching { candidate.readText().trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
            }
        }
        return null
    }

    fun applyOverride(track: TvTrack, ov: TrackOverride?): TvTrack {
        if (ov == null) return track
        return track.copy(
            title = ov.title ?: track.title,
            artist = ov.artist ?: track.artist,
            albumArtist = ov.albumArtist ?: track.albumArtist,
            album = ov.album ?: track.album,
            genre = ov.genre ?: track.genre,
            year = ov.year ?: track.year,
            trackNumber = ov.trackNumber ?: track.trackNumber,
            trackCount = ov.trackCount ?: track.trackCount,
            discNumber = ov.discNumber ?: track.discNumber,
            discCount = ov.discCount ?: track.discCount,
            composer = ov.composer ?: track.composer,
            comment = ov.comment ?: track.comment,
            customTags = ov.customTags ?: track.customTags,
            albumArtUri = ov.customArtFile ?: track.albumArtUri,
            playCount = ov.playCount ?: track.playCount,
            rating = ov.rating ?: track.rating,
            love = ov.love ?: track.love
        )
    }
}
