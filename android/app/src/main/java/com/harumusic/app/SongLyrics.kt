package com.harumusic.app

data class LyricLine(val timeMs: Long, val text: String)
data class SongLyrics(val plain: String?, val lines: List<LyricLine>)

private val timestamp = Regex("\\[(\\d{1,6}):([0-5]?\\d)(?:[.:](\\d{1,3}))?\\]")
private val offsetTag = Regex("\\[offset:([+-]?\\d{1,9})\\]", RegexOption.IGNORE_CASE)

internal fun parseLyrics(lrc: String): List<LyricLine> {
    val offset = offsetTag.find(lrc)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    return lrc.lineSequence().flatMap { row ->
        val tags = timestamp.findAll(row).toList()
        val text = tags.lastOrNull()?.let { row.substring(it.range.last + 1).trim() }.orEmpty()
        tags.asSequence().map { tag ->
            val (_, minutes, seconds, fraction) = tag.groupValues
            val time = minutes.toLong() * 60_000 + seconds.toLong() * 1_000 + fraction.padEnd(3, '0').toLong()
            LyricLine((time + offset).coerceAtLeast(0), text)
        }
    }.sortedBy { it.timeMs }.toList()
}

internal fun List<LyricLine>.activeAt(positionMs: Long): Int {
    var low = 0
    var high = size
    while (low < high) {
        val mid = low + (high - low) / 2
        if (this[mid].timeMs <= positionMs) low = mid + 1 else high = mid
    }
    return low - 1
}
