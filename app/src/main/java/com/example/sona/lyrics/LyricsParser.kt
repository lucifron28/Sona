package com.example.sona.lyrics

data class LyricLine(
    val timestampMs: Long?,
    val text: String,
)

data class ParsedLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
)

private val LRC_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
private val LRC_METADATA_TAG_REGEX = Regex("""^\[[a-zA-Z]+:.*]$""")

fun parseLyrics(rawText: String): ParsedLyrics {
    val timedLines = mutableListOf<LyricLine>()
    val plainLines = mutableListOf<LyricLine>()

    rawText.lineSequence().forEach { rawLine ->
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) return@forEach

        val matches = LRC_TAG_REGEX.findAll(trimmed).toList()
        if (matches.isNotEmpty()) {
            val lyricText = LRC_TAG_REGEX.replace(trimmed, "").trim()
            if (lyricText.isNotEmpty()) {
                matches.forEach { match ->
                    parseLrcTimestampMs(match)?.let { timestampMs ->
                        timedLines += LyricLine(timestampMs = timestampMs, text = lyricText)
                    }
                }
            }
        } else if (!LRC_METADATA_TAG_REGEX.matches(trimmed)) {
            plainLines += LyricLine(timestampMs = null, text = trimmed)
        }
    }

    return if (timedLines.isNotEmpty()) {
        ParsedLyrics(
            lines = timedLines.sortedBy { it.timestampMs ?: 0L },
            isSynced = true,
        )
    } else {
        ParsedLyrics(
            lines = plainLines,
            isSynced = false,
        )
    }
}

fun activeLyricLineIndex(lyrics: ParsedLyrics, positionMs: Long): Int {
    if (!lyrics.isSynced || lyrics.lines.isEmpty()) return -1
    var activeIndex = -1
    for (index in lyrics.lines.indices) {
        val timestamp = lyrics.lines[index].timestampMs ?: continue
        if (timestamp <= positionMs) {
            activeIndex = index
        } else {
            break
        }
    }
    return activeIndex
}

private fun parseLrcTimestampMs(match: MatchResult): Long? {
    val minutes = match.groupValues[1].toLongOrNull() ?: return null
    val seconds = match.groupValues[2].toLongOrNull() ?: return null
    val fractionRaw = match.groupValues[3]
    val millis = when (fractionRaw.length) {
        0 -> 0L
        1 -> (fractionRaw.toLongOrNull() ?: return null) * 100L
        2 -> (fractionRaw.toLongOrNull() ?: return null) * 10L
        else -> fractionRaw.take(3).toLongOrNull() ?: return null
    }
    return minutes * 60_000L + seconds * 1_000L + millis
}
