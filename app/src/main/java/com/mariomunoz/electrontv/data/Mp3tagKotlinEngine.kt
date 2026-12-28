package com.mariomunoz.electrontv.data

object Mp3tagKotlinEngine {

    fun stripPrefix(name: String, prefixes: List<String>): String {
        val t = name.trim()
        for (p in prefixes) {
            if (p.isNotEmpty() && t.startsWith(p, ignoreCase = true)) {
                return t.drop(p.length).trim()
            }
        }
        return t
    }

    fun resolvePlaylistTracks(playlist: TvPlaylist, allTracks: List<TvTrack>): List<TvTrack> {
        if (!playlist.isSmart) {
            val byId = allTracks.associateBy { it.id }
            return playlist.trackIds.mapNotNull { byId[it] }
        }
        var matched = allTracks.filter { tr ->
            if (playlist.rules.isEmpty()) true
            else if (playlist.matchAll) playlist.rules.all { evalRule(tr, it) }
            else playlist.rules.any { evalRule(tr, it) }
        }
        matched = when (playlist.sortBy) {
            "ratingDesc" -> matched.sortedWith(compareByDescending<TvTrack> { it.rating }.thenByDescending { it.playCount })
            "playCountDesc" -> matched.sortedWith(compareByDescending<TvTrack> { it.playCount }.thenByDescending { it.rating })
            "titleAsc" -> matched.sortedBy { it.title.lowercase() }
            else -> matched.sortedByDescending { it.dateAdded }
        }
        return if (playlist.limit > 0) matched.take(playlist.limit) else matched
    }

    private fun evalRule(tr: TvTrack, rule: SmartRule): Boolean {
        val target = rule.value
        val numericFields = setOf("year", "rating", "love", "playCount")
        if (rule.field in numericFields) {
            val lhs = when (rule.field) {
                "year" -> tr.year
                "rating" -> tr.rating
                "love" -> tr.love
                "playCount" -> tr.playCount
                else -> 0
            }
            val rhs = target.toIntOrNull() ?: 0
            return when (rule.operator) {
                "equals" -> lhs == rhs
                "gte" -> lhs >= rhs
                "lte" -> lhs <= rhs
                else -> lhs == rhs
            }
        }
        val lhsStr = when (rule.field) {
            "title" -> tr.title
            "artist" -> tr.artist
            "album" -> tr.album
            "genre" -> tr.genre
            else -> ""
        }.lowercase()
        val rhsStr = target.lowercase()
        return when (rule.operator) {
            "equals" -> lhsStr == rhsStr
            "contains" -> lhsStr.contains(rhsStr)
            else -> lhsStr.contains(rhsStr)
        }
    }

    // ---- Mp3tag Format Strings & Scripting ($num, $caps, $upper, $lower, $replace, $trim, %field%) ----
    fun getField(track: TvTrack, rawKey: String, index: Int = 0): String = when (rawKey.lowercase()) {
        "title" -> track.title
        "artist" -> track.artist
        "albumartist" -> track.albumArtist
        "album" -> track.album
        "genre" -> track.genre
        "year" -> if (track.year > 0) track.year.toString() else ""
        "track" -> if (track.trackNumber > 0) track.trackNumber.toString() else ""
        "discnumber" -> track.discNumber.toString()
        "composer" -> track.composer
        "comment" -> track.comment
        "_filename" -> track.fileName.substringBeforeLast('.')
        "_directory" -> track.folderPath.substringAfterLast('/')
        "_counter" -> (index + 1).toString()
        else -> track.customTags[rawKey.uppercase()].orEmpty()
    }

    fun formatString(template: String, track: TvTrack, index: Int = 0): String {
        var result = template
        // Evaluate placeholders %field%
        val placeholderRegex = Regex("""%([a-zA-Z0-9_]+)%""")
        result = placeholderRegex.replace(result) { m -> getField(track, m.groupValues[1], index) }

        // Evaluate common Mp3tag scripting functions iteratively (innermost first)
        val fnRegex = Regex("""\$(upper|lower|caps|caps2|trim|num|replace)\(([^()]*)\)""", RegexOption.IGNORE_CASE)
        var guard = 0
        while (fnRegex.containsMatchIn(result) && guard++ < 10) {
            result = fnRegex.replace(result) { m ->
                val fn = m.groupValues[1].lowercase()
                val args = m.groupValues[2].split(",")
                val a0 = args.getOrNull(0).orEmpty()
                when (fn) {
                    "upper" -> a0.uppercase()
                    "lower" -> a0.lowercase()
                    "trim" -> a0.trim()
                    "caps" -> toTitleCase(a0, preserveUpper = false)
                    "caps2" -> toTitleCase(a0, preserveUpper = true)
                    "num" -> {
                        val pad = args.getOrNull(1)?.trim()?.toIntOrNull() ?: 2
                        (a0.trim().toIntOrNull()?.toString() ?: a0.trim()).padStart(pad, '0')
                    }
                    "replace" -> {
                        val from = args.getOrNull(1).orEmpty()
                        val to = args.getOrNull(2).orEmpty()
                        if (from.isNotEmpty()) a0.replace(from, to) else a0
                    }
                    else -> a0
                }
            }
        }
        return result
    }

    fun parseFilenameToTags(track: TvTrack, pattern: String): TrackOverride? {
        val stem = track.fileName.substringBeforeLast('.')
        val fields = mutableListOf<String>()
        val regexBuilder = StringBuilder("^")
        var i = 0
        while (i < pattern.length) {
            if (pattern[i] == '%') {
                val end = pattern.indexOf('%', i + 1)
                if (end > i + 1) {
                    fields.add(pattern.substring(i + 1, end).lowercase())
                    regexBuilder.append(if (end == pattern.length - 1) "(.+)" else "(.+?)")
                    i = end + 1
                    continue
                }
            }
            val ch = pattern[i]
            if (ch in ".+*?^$()[]{}|\\") regexBuilder.append('\\')
            regexBuilder.append(ch)
            i++
        }
        regexBuilder.append('$')

        val match = runCatching { Regex(regexBuilder.toString(), RegexOption.IGNORE_CASE).find(stem) }.getOrNull()
            ?: return null

        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var trackNumber: Int? = null
        var year: Int? = null

        fields.forEachIndexed { idx, field ->
            val value = match.groupValues.getOrNull(idx + 1)?.trim().orEmpty()
            when (field) {
                "title" -> title = value
                "artist" -> artist = value
                "album" -> album = value
                "track" -> trackNumber = value.toIntOrNull()
                "year" -> year = value.take(4).toIntOrNull()
            }
        }
        return TrackOverride(
            title = title,
            artist = artist,
            album = album,
            trackNumber = trackNumber,
            year = year
        )
    }

    fun applyQuickAction(track: TvTrack, actionId: String): TrackOverride = when (actionId) {
        "case_title" -> TrackOverride(
            title = toTitleCase(track.title.trim(), preserveUpper = true),
            artist = toTitleCase(track.artist.trim(), preserveUpper = true),
            album = toTitleCase(track.album.trim(), preserveUpper = true)
        )
        "underscores" -> TrackOverride(
            title = track.title.replace('_', ' ').replace(Regex("\\s+"), " ").trim(),
            artist = track.artist.replace('_', ' ').replace(Regex("\\s+"), " ").trim(),
            album = track.album.replace('_', ' ').replace(Regex("\\s+"), " ").trim()
        )
        "feat_normalize" -> {
            val re = Regex("""\b(ft\.?|featuring)\b""", RegexOption.IGNORE_CASE)
            TrackOverride(
                title = track.title.replace(re, "feat."),
                artist = track.artist.replace(re, "feat.")
            )
        }
        "copy_album_artist" -> TrackOverride(albumArtist = track.artist)
        "swap_artist_title" -> TrackOverride(title = track.artist, artist = track.title)
        "clear_comments" -> TrackOverride(comment = "")
        else -> TrackOverride()
    }

    fun toTitleCase(input: String, preserveUpper: Boolean): String {
        val wordRegex = Regex("""(^|[\s\-(\[{/._])([^\s\-(\[{/._]+)""")
        return wordRegex.replace(input) { m ->
            val sep = m.groupValues[1]
            val word = m.groupValues[2]
            if (preserveUpper && word == word.uppercase() && word.length > 1) {
                sep + word
            } else {
                val base = if (preserveUpper) word else word.lowercase()
                sep + base.replaceFirstChar { it.uppercase() }
            }
        }
    }
}
