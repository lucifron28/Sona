package com.example.sona.data.backup

import com.example.sona.domain.model.Playlist
import com.example.sona.domain.model.Song
import com.example.sona.domain.model.SourceType

data class BackupSongRecord(
    val uri: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Long,
    val dateAdded: Long,
    val sourceType: String,
    val sourceUrl: String? = null,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val isFavorite: Boolean = false,
)

data class BackupPlaylistRecord(
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val songUris: List<String>,
)

data class LibraryBackupData(
    val version: Int = BACKUP_SCHEMA_VERSION,
    val exportedAt: Long,
    val songs: List<BackupSongRecord>,
    val playlists: List<BackupPlaylistRecord>,
)

const val BACKUP_SCHEMA_VERSION = 1

fun buildBackupData(
    songs: List<Song>,
    playlistsWithSongs: List<Pair<Playlist, List<Song>>>,
    exportedAt: Long,
): LibraryBackupData = LibraryBackupData(
    version = BACKUP_SCHEMA_VERSION,
    exportedAt = exportedAt,
    songs = songs.map { song ->
        BackupSongRecord(
            uri = song.uri,
            title = song.title,
            artist = song.artist,
            album = song.album,
            durationMs = song.durationMs,
            dateAdded = song.dateAdded,
            sourceType = song.sourceType.name,
            sourceUrl = song.sourceUrl,
            playCount = song.playCount,
            lastPlayedAt = song.lastPlayedAt,
            isFavorite = song.isFavorite,
        )
    },
    playlists = playlistsWithSongs.map { (playlist, playlistSongs) ->
        BackupPlaylistRecord(
            name = playlist.name,
            createdAt = playlist.createdAt,
            updatedAt = playlist.updatedAt,
            songUris = playlistSongs.map { it.uri },
        )
    },
)

fun BackupSongRecord.toDomainSong(): Song = Song(
    title = title.ifBlank { "Imported audio" },
    artist = artist.ifBlank { "Unknown artist" },
    album = album?.takeIf { it.isNotBlank() },
    durationMs = durationMs.coerceAtLeast(0L),
    uri = uri,
    dateAdded = dateAdded,
    sourceType = runCatching { SourceType.valueOf(sourceType) }.getOrDefault(SourceType.LOCAL_FILE),
    sourceUrl = sourceUrl,
    playCount = playCount.coerceAtLeast(0),
    lastPlayedAt = lastPlayedAt,
    isFavorite = isFavorite,
)

object LibraryBackupCodec {
    fun encode(data: LibraryBackupData): String = buildString {
        append("{\n")
        append("  \"version\": ").append(data.version).append(",\n")
        append("  \"exportedAt\": ").append(data.exportedAt).append(",\n")
        append("  \"songs\": [\n")
        data.songs.forEachIndexed { index, song ->
            append("    {\n")
            appendField("uri", song.uri, indent = "      ", comma = true)
            appendField("title", song.title, indent = "      ", comma = true)
            appendField("artist", song.artist, indent = "      ", comma = true)
            appendNullableField("album", song.album, indent = "      ", comma = true)
            appendLongField("durationMs", song.durationMs, indent = "      ", comma = true)
            appendLongField("dateAdded", song.dateAdded, indent = "      ", comma = true)
            appendField("sourceType", song.sourceType, indent = "      ", comma = true)
            appendNullableField("sourceUrl", song.sourceUrl, indent = "      ", comma = true)
            appendLongField("playCount", song.playCount.toLong(), indent = "      ", comma = true)
            appendNullableLongField("lastPlayedAt", song.lastPlayedAt, indent = "      ", comma = true)
            appendBooleanField("isFavorite", song.isFavorite, indent = "      ", comma = false)
            append("    }")
            if (index < data.songs.lastIndex) append(',')
            append('\n')
        }
        append("  ],\n")
        append("  \"playlists\": [\n")
        data.playlists.forEachIndexed { index, playlist ->
            append("    {\n")
            appendField("name", playlist.name, indent = "      ", comma = true)
            appendLongField("createdAt", playlist.createdAt, indent = "      ", comma = true)
            appendLongField("updatedAt", playlist.updatedAt, indent = "      ", comma = true)
            append("      \"songUris\": [")
            playlist.songUris.forEachIndexed { uriIndex, uri ->
                if (uriIndex > 0) append(", ")
                appendJsonString(uri)
            }
            append("]\n")
            append("    }")
            if (index < data.playlists.lastIndex) append(',')
            append('\n')
        }
        append("  ]\n")
        append("}\n")
    }

    fun decode(rawJson: String): LibraryBackupData {
        val root = JsonParser(rawJson).parseValue() as? Map<*, *>
            ?: error("Backup JSON must be an object.")
        val version = (root["version"] as? Number)?.toInt()
            ?: error("Backup missing version.")
        require(version == BACKUP_SCHEMA_VERSION) {
            "Unsupported backup version: $version."
        }
        val exportedAt = (root["exportedAt"] as? Number)?.toLong() ?: 0L
        val songsRaw = root["songs"] as? List<*> ?: emptyList<Any>()
        val playlistsRaw = root["playlists"] as? List<*> ?: emptyList<Any>()

        val songs = songsRaw.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val uri = (obj["uri"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            BackupSongRecord(
                uri = uri,
                title = (obj["title"] as? String).orEmpty(),
                artist = (obj["artist"] as? String).orEmpty(),
                album = obj["album"] as? String,
                durationMs = (obj["durationMs"] as? Number)?.toLong() ?: 0L,
                dateAdded = (obj["dateAdded"] as? Number)?.toLong() ?: 0L,
                sourceType = (obj["sourceType"] as? String) ?: SourceType.LOCAL_FILE.name,
                sourceUrl = obj["sourceUrl"] as? String,
                playCount = (obj["playCount"] as? Number)?.toInt() ?: 0,
                lastPlayedAt = (obj["lastPlayedAt"] as? Number)?.toLong(),
                isFavorite = (obj["isFavorite"] as? Boolean) ?: false,
            )
        }

        val playlists = playlistsRaw.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val name = (obj["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            val uris = (obj["songUris"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            BackupPlaylistRecord(
                name = name,
                createdAt = (obj["createdAt"] as? Number)?.toLong() ?: 0L,
                updatedAt = (obj["updatedAt"] as? Number)?.toLong() ?: 0L,
                songUris = uris,
            )
        }

        return LibraryBackupData(
            version = version,
            exportedAt = exportedAt,
            songs = songs,
            playlists = playlists,
        )
    }

    private fun StringBuilder.appendField(key: String, value: String, indent: String, comma: Boolean) {
        append(indent).append('"').append(key).append("\": ")
        appendJsonString(value)
        if (comma) append(',')
        append('\n')
    }

    private fun StringBuilder.appendNullableField(key: String, value: String?, indent: String, comma: Boolean) {
        append(indent).append('"').append(key).append("\": ")
        if (value == null) append("null") else appendJsonString(value)
        if (comma) append(',')
        append('\n')
    }

    private fun StringBuilder.appendLongField(key: String, value: Long, indent: String, comma: Boolean) {
        append(indent).append('"').append(key).append("\": ").append(value)
        if (comma) append(',')
        append('\n')
    }

    private fun StringBuilder.appendNullableLongField(key: String, value: Long?, indent: String, comma: Boolean) {
        append(indent).append('"').append(key).append("\": ").append(value?.toString() ?: "null")
        if (comma) append(',')
        append('\n')
    }

    private fun StringBuilder.appendBooleanField(key: String, value: Boolean, indent: String, comma: Boolean) {
        append(indent).append('"').append(key).append("\": ").append(value)
        if (comma) append(',')
        append('\n')
    }

    private fun StringBuilder.appendJsonString(value: String) {
        append('"')
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch < ' ') {
                    append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }
}

private class JsonParser(
    private val input: String,
) {
    private var index = 0

    fun parseValue(): Any? {
        skipWhitespace()
        if (index >= input.length) error("Unexpected end of JSON.")
        return when (val ch = input[index]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> expectLiteral("true", true)
            'f' -> expectLiteral("false", false)
            'n' -> expectLiteral("null", null)
            '-', in '0'..'9' -> parseNumber()
            else -> error("Unexpected character '$ch' at position $index.")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        index++ // '{'
        skipWhitespace()
        val map = linkedMapOf<String, Any?>()
        if (peek() == '}') {
            index++
            return map
        }
        while (true) {
            skipWhitespace()
            if (peek() != '"') error("Expected string key at position $index.")
            val key = parseString()
            skipWhitespace()
            if (peek() != ':') error("Expected ':' at position $index.")
            index++
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            when (peek()) {
                ',' -> index++
                '}' -> {
                    index++
                    return map
                }
                else -> error("Expected ',' or '}' at position $index.")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        index++ // '['
        skipWhitespace()
        val list = mutableListOf<Any?>()
        if (peek() == ']') {
            index++
            return list
        }
        while (true) {
            list += parseValue()
            skipWhitespace()
            when (peek()) {
                ',' -> index++
                ']' -> {
                    index++
                    return list
                }
                else -> error("Expected ',' or ']' at position $index.")
            }
        }
    }

    private fun parseString(): String {
        index++ // '"'
        return buildString {
            while (index < input.length) {
                val ch = input[index++]
                when (ch) {
                    '"' -> return toString()
                    '\\' -> {
                        if (index >= input.length) error("Unterminated escape in string.")
                        when (val escaped = input[index++]) {
                            '"' -> append('"')
                            '\\' -> append('\\')
                            '/' -> append('/')
                            'b' -> append('\b')
                            'f' -> append('\u000C')
                            'n' -> append('\n')
                            'r' -> append('\r')
                            't' -> append('\t')
                            'u' -> {
                                if (index + 4 > input.length) error("Invalid unicode escape.")
                                val code = input.substring(index, index + 4).toInt(16)
                                append(code.toChar())
                                index += 4
                            }
                            else -> error("Invalid escape '\\$escaped'.")
                        }
                    }
                    else -> append(ch)
                }
            }
            error("Unterminated string.")
        }
    }

    private fun parseNumber(): Number {
        val start = index
        if (input[index] == '-') index++
        while (index < input.length && input[index] in '0'..'9') index++
        var isDecimal = false
        if (index < input.length && input[index] == '.') {
            isDecimal = true
            index++
            while (index < input.length && input[index] in '0'..'9') index++
        }
        if (index < input.length && (input[index] == 'e' || input[index] == 'E')) {
            isDecimal = true
            index++
            if (index < input.length && (input[index] == '+' || input[index] == '-')) index++
            while (index < input.length && input[index] in '0'..'9') index++
        }
        val raw = input.substring(start, index)
        return if (isDecimal) raw.toDouble() else raw.toLong()
    }

    private fun <T> expectLiteral(literal: String, value: T): T {
        if (!input.startsWith(literal, startIndex = index)) {
            error("Expected '$literal' at position $index.")
        }
        index += literal.length
        return value
    }

    private fun skipWhitespace() {
        while (index < input.length && input[index].isWhitespace()) index++
    }

    private fun peek(): Char? = input.getOrNull(index)
}
