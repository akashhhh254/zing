package com.example.model

data class LrcWord(
    val startTimeMs: Long,
    val text: String
)

data class LrcLine(
    val timeMs: Long,
    val text: String,
    val words: List<LrcWord> = emptyList()
)

data class SyncedLyricsState(
    val songId: String = "",
    val isAvailable: Boolean = false,
    val isSynchronized: Boolean = false,
    val hasWordTiming: Boolean = false,
    val lines: List<LrcLine> = emptyList(),
    val attribution: String = "",
    val statusMessage: String = ""
)

object LrcParser {
    private val LINE_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val WORD_TAG_REGEX = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>([^<]*)""")

    fun parse(songId: String, rawLrc: String?, attribution: String = ""): SyncedLyricsState {
        if (rawLrc.isNullOrBlank()) {
            return SyncedLyricsState(
                songId = songId,
                isAvailable = false,
                statusMessage = "Synchronized lyrics are not available for this track."
            )
        }

        val parsedLines = mutableListOf<LrcLine>()
        var detectedWordTiming = false

        rawLrc.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach
            // Skip metadata headers like [ar:Artist], [ti:Title], [offset:0]
            val matches = LINE_TAG_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) return@forEach

            val contentStart = matches.last().range.last + 1
            val rawContent = if (contentStart < trimmed.length) trimmed.substring(contentStart).trim() else ""

            val wordMatches = WORD_TAG_REGEX.findAll(rawContent).toList()
            val words: List<LrcWord>
            val cleanText: String
            if (wordMatches.isNotEmpty()) {
                detectedWordTiming = true
                words = wordMatches.mapNotNull { wm ->
                    val ts = toMillis(wm.groupValues[1], wm.groupValues[2], wm.groupValues[3])
                    val token = wm.groupValues[4]
                    if (token.isEmpty()) null else LrcWord(ts, token)
                }
                cleanText = words.joinToString("") { it.text }.trim()
            } else {
                words = emptyList()
                cleanText = rawContent
            }

            if (cleanText.isNotEmpty()) {
                matches.forEach { m ->
                    val ts = toMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                    parsedLines += LrcLine(timeMs = ts, text = cleanText, words = words)
                }
            }
        }

        if (parsedLines.isEmpty()) {
            // Do NOT pretend untimed plain text is synchronized
            return SyncedLyricsState(
                songId = songId,
                isAvailable = false,
                isSynchronized = false,
                statusMessage = "Timed LRC lyrics are not available for this track."
            )
        }

        val sorted = parsedLines.sortedBy { it.timeMs }
        return SyncedLyricsState(
            songId = songId,
            isAvailable = true,
            isSynchronized = true,
            hasWordTiming = detectedWordTiming,
            lines = sorted,
            attribution = attribution
        )
    }

    fun activeLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs + 120L) {
                idx = i
            } else {
                break
            }
        }
        return idx
    }

    private fun toMillis(minStr: String, secStr: String, fracStr: String): Long {
        val mins = minStr.toLongOrNull() ?: 0L
        val secs = secStr.toLongOrNull() ?: 0L
        val ms = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return mins * 60_000L + secs * 1_000L + ms
    }
}
