package com.mariomunoz.electrontv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

object OnlineServices {

    private const val USER_AGENT = "ElectronTV/1.0 (MarioMunoz)"

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun httpGetText(urlStr: String, timeoutMs: Int = 8000): String? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } finally {
            conn.disconnect()
        }
    }

    private fun httpGetBytes(urlStr: String, timeoutMs: Int = 10000): ByteArray? {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", USER_AGENT)
        }
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { it.readBytes() }
            } else null
        } finally {
            conn.disconnect()
        }
    }

    // ---- Synced Lyrics Parser (.lrc & .srt) ----
    fun parseSyncedLyrics(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        val lines = mutableListOf<LyricLine>()
        val timeRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
        for (row in raw.lines()) {
            val matches = timeRegex.findAll(row).toList()
            if (matches.isEmpty()) continue
            val text = row.replace(timeRegex, "").trim()
            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = m.groupValues[3]
                val ms = when (fracStr.length) {
                    0 -> 0L
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    else -> fracStr.take(3).toLongOrNull() ?: 0L
                }
                lines.add(LyricLine(min * 60_000L + sec * 1000L + ms, text))
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    // ---- LRCLIB Online Synced Lyrics with Disk Cache ----
    suspend fun fetchLyrics(
        repo: LibraryRepository,
        track: TvTrack,
        onlineEnabled: Boolean
    ): LyricsResult = withContext(Dispatchers.IO) {
        // 1) Local sidecar .lrc / .txt next to audio file
        val local = repo.readLocalSidecarLyrics(track)
        if (!local.isNullOrBlank()) {
            val synced = parseSyncedLyrics(local)
            return@withContext LyricsResult(
                syncedLines = synced,
                plainText = if (synced.isEmpty()) local else synced.joinToString("\n") { it.text },
                source = "local"
            )
        }

        if (!onlineEnabled) return@withContext LyricsResult()

        // 2) Disk cache
        val key = sha1("${track.artist.lowercase()}|${track.title.lowercase()}|${track.album.lowercase()}")
        val cacheFile = File(repo.lyricsCacheDir, "$key.json")
        if (cacheFile.exists()) {
            runCatching {
                val obj = JSONObject(cacheFile.readText())
                val syncedRaw = obj.optString("syncedLyrics", "")
                val plainRaw = obj.optString("plainLyrics", "")
                val inst = obj.optBoolean("instrumental", false)
                val synced = parseSyncedLyrics(syncedRaw)
                return@withContext LyricsResult(
                    syncedLines = synced,
                    plainText = plainRaw.ifBlank { synced.joinToString("\n") { it.text } },
                    instrumental = inst,
                    source = "lrclib (caché)"
                )
            }
        }

        // 3) Query LRCLIB
        runCatching {
            val durSec = (track.durationMs / 1000L).coerceAtLeast(0L)
            val exactUrl = "https://lrclib.net/api/get?artist_name=${enc(track.artist)}&track_name=${enc(track.title)}" +
                (if (track.album != "Álbum desconocido") "&album_name=${enc(track.album)}" else "") +
                (if (durSec > 0) "&duration=$durSec" else "")

            var obj: JSONObject? = httpGetText(exactUrl)?.let { JSONObject(it) }
            if (obj == null) {
                val searchUrl = "https://lrclib.net/api/search?q=${enc("${track.artist} ${track.title}")}"
                val arrText = httpGetText(searchUrl)
                if (arrText != null) {
                    val arr = JSONArray(arrText)
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        if (item.optString("syncedLyrics").isNotBlank()) {
                            obj = item
                            break
                        }
                        if (obj == null) obj = item
                    }
                }
            }

            if (obj != null) {
                val syncedRaw = obj.optString("syncedLyrics", "")
                val plainRaw = obj.optString("plainLyrics", "")
                val inst = obj.optBoolean("instrumental", false)
                if (syncedRaw.isNotBlank() || plainRaw.isNotBlank() || inst) {
                    cacheFile.writeText(obj.toString())
                }
                val synced = parseSyncedLyrics(syncedRaw)
                return@withContext LyricsResult(
                    syncedLines = synced,
                    plainText = plainRaw.ifBlank { synced.joinToString("\n") { it.text } },
                    instrumental = inst,
                    source = "lrclib"
                )
            }
        }
        LyricsResult()
    }

    // ---- MusicBrainz + Cover Art Archive (Mp3tag Online Tag Source) ----
    suspend fun searchMusicBrainz(artist: String, album: String): List<MusicBrainzReleaseSummary> =
        withContext(Dispatchers.IO) {
            val parts = mutableListOf<String>()
            if (artist.isNotBlank()) parts.add("artist:\"$artist\"")
            if (album.isNotBlank()) parts.add("release:\"$album\"")
            if (parts.isEmpty()) return@withContext emptyList()

            val url = "https://musicbrainz.org/ws/2/release/?query=${enc(parts.joinToString(" AND "))}&fmt=json&limit=12"
            val raw = httpGetText(url, 10000) ?: return@withContext emptyList()
            val releases = JSONObject(raw).optJSONArray("releases") ?: return@withContext emptyList()
            val out = mutableListOf<MusicBrainzReleaseSummary>()
            for (i in 0 until releases.length()) {
                val r = releases.getJSONObject(i)
                val credits = r.optJSONArray("artist-credit")
                val artistName = buildString {
                    if (credits != null) {
                        for (c in 0 until credits.length()) {
                            append(credits.getJSONObject(c).optString("name", ""))
                        }
                    }
                }
                val date = r.optString("date", "")
                out.add(
                    MusicBrainzReleaseSummary(
                        id = r.optString("id"),
                        title = r.optString("title"),
                        artist = artistName,
                        year = date.take(4).toIntOrNull() ?: 0,
                        country = r.optString("country", ""),
                        trackCount = r.optInt("track-count", 0)
                    )
                )
            }
            out
        }

    suspend fun fetchMusicBrainzRelease(releaseId: String): MusicBrainzReleaseDetail? =
        withContext(Dispatchers.IO) {
            val url = "https://musicbrainz.org/ws/2/release/${enc(releaseId)}?inc=recordings+artist-credits+genres+tags&fmt=json"
            val raw = httpGetText(url, 10000) ?: return@withContext null
            val rel = JSONObject(raw)

            val credits = rel.optJSONArray("artist-credit")
            val albumArtist = buildString {
                if (credits != null) {
                    for (c in 0 until credits.length()) {
                        append(credits.getJSONObject(c).optString("name", ""))
                    }
                }
            }
            val year = rel.optString("date", "").take(4).toIntOrNull() ?: 0
            val genresArr = rel.optJSONArray("genres") ?: rel.optJSONArray("tags")
            val genre = if (genresArr != null && genresArr.length() > 0) {
                genresArr.getJSONObject(0).optString("name", "Sin género")
            } else "Sin género"

            val tracks = mutableListOf<MusicBrainzReleaseTrack>()
            val media = rel.optJSONArray("media")
            if (media != null) {
                for (m in 0 until media.length()) {
                    val medium = media.getJSONObject(m)
                    val discNum = medium.optInt("position", m + 1)
                    val trArr = medium.optJSONArray("tracks") ?: continue
                    for (t in 0 until trArr.length()) {
                        val tr = trArr.getJSONObject(t)
                        val trCredits = tr.optJSONArray("artist-credit")
                        val trArtist = buildString {
                            if (trCredits != null) {
                                for (c in 0 until trCredits.length()) {
                                    append(trCredits.getJSONObject(c).optString("name", ""))
                                }
                            }
                        }.ifBlank { albumArtist }
                        tracks.add(
                            MusicBrainzReleaseTrack(
                                trackNumber = tr.optString("number").toIntOrNull() ?: (t + 1),
                                trackCount = trArr.length(),
                                discNumber = discNum,
                                title = tr.optString("title", ""),
                                artist = trArtist
                            )
                        )
                    }
                }
            }

            val coverBytes = runCatching {
                httpGetBytes("https://coverartarchive.org/release/${enc(releaseId)}/front-500", 8000)
            }.getOrNull()

            MusicBrainzReleaseDetail(
                id = releaseId,
                title = rel.optString("title", ""),
                albumArtist = albumArtist,
                year = year,
                genre = genre,
                coverBytes = coverBytes,
                tracks = tracks
            )
        }

    // ---- Scrobbling: Last.fm & ListenBrainz ----
    suspend fun scrobbleTrack(settings: TvSettings, track: TvTrack, nowPlayingOnly: Boolean) =
        withContext(Dispatchers.IO) {
            // ListenBrainz
            if (settings.listenBrainzEnabled && settings.listenBrainzToken.isNotBlank()) {
                runCatching {
                    val type = if (nowPlayingOnly) "playing_now" else "single"
                    val item = JSONObject().apply {
                        if (!nowPlayingOnly) put("listened_at", System.currentTimeMillis() / 1000L)
                        put(
                            "track_metadata",
                            JSONObject().apply {
                                put("artist_name", track.artist)
                                put("track_name", track.title)
                                put("release_name", track.album)
                            }
                        )
                    }
                    val body = JSONObject().apply {
                        put("listen_type", type)
                        put("payload", JSONArray().put(item))
                    }.toString()

                    val conn = (URL("https://api.listenbrainz.org/1/submit-listens").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        setRequestProperty("Authorization", "Token ${settings.listenBrainzToken}")
                        setRequestProperty("Content-Type", "application/json")
                    }
                    conn.outputStream.use { it.write(body.toByteArray()) }
                    conn.responseCode
                    conn.disconnect()
                }
            }

            // Last.fm
            if (settings.lastFmEnabled &&
                settings.lastFmApiKey.isNotBlank() &&
                settings.lastFmApiSecret.isNotBlank() &&
                settings.lastFmSessionKey.isNotBlank()
            ) {
                if (!nowPlayingOnly && !settings.lastFmScrobbleShortTracks && track.durationMs < 30_000L) {
                    return@withContext
                }
                runCatching {
                    val params = sortedMapOf(
                        "api_key" to settings.lastFmApiKey,
                        "artist" to track.artist,
                        "album" to track.album,
                        "method" to if (nowPlayingOnly) "track.updateNowPlaying" else "track.scrobble",
                        "sk" to settings.lastFmSessionKey,
                        "track" to track.title
                    )
                    if (!nowPlayingOnly) {
                        params["timestamp"] = (System.currentTimeMillis() / 1000L).toString()
                    }
                    val sigRaw = params.entries.joinToString("") { "${it.key}${it.value}" } + settings.lastFmApiSecret
                    val apiSig = md5(sigRaw)
                    val form = (params + ("api_sig" to apiSig) + ("format" to "json"))
                        .entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }

                    val conn = (URL("https://ws.audioscrobbler.com/2.0/").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    }
                    conn.outputStream.use { it.write(form.toByteArray()) }
                    conn.responseCode
                    conn.disconnect()
                }
            }
        }

    private fun sha1(input: String): String =
        MessageDigest.getInstance("SHA-1").digest(input.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun md5(input: String): String =
        MessageDigest.getInstance("MD5").digest(input.toByteArray()).joinToString("") { "%02x".format(it) }
}
