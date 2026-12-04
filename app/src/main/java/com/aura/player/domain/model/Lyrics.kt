package com.aura.player.domain.model

data class LyricLine(val timeMs: Long, val text: String)

data class ParsedLyrics(val lines: List<LyricLine>, val plain: String, val isSynced: Boolean)

private val timeTag = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?\]""")
private val offsetTag = Regex("""^\[offset:\s*([+-]?\d+)\]""", RegexOption.IGNORE_CASE)
private val metaTag = Regex("""^\[[A-Za-z]+:.*\]$""")

/** Parses LRC (several timestamps per line, [offset:] tag). Text without timestamps becomes plain lyrics. */
fun parseLyrics(raw: String): ParsedLyrics {
    val lines = ArrayList<LyricLine>()
    var fileOffset = 0L
    for (row in raw.lineSequence()) {
        val r = row.trim()
        if (r.isEmpty()) continue
        val offsetMatch = offsetTag.find(r)
        if (offsetMatch != null) {
            fileOffset = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
            continue
        }
        if (metaTag.matches(r)) continue
        val stamps = timeTag.findAll(r).toList()
        if (stamps.isEmpty()) continue
        val text = r.substring(stamps.last().range.last + 1).trim()
        for (m in stamps) {
            val min = m.groupValues[1].toLong()
            val sec = m.groupValues[2].toLong()
            val frac = m.groupValues[3]
            val ms = when (frac.length) { 0 -> 0L; 1 -> frac.toLong() * 100; 2 -> frac.toLong() * 10; else -> frac.take(3).toLong() }
            lines += LyricLine(min * 60_000 + sec * 1_000 + ms, text)
        }
    }
    if (lines.isNotEmpty()) {
        val sorted = lines.map { it.copy(timeMs = (it.timeMs - fileOffset).coerceAtLeast(0L)) }.sortedBy { it.timeMs }
        return ParsedLyrics(sorted, sorted.joinToString("\n") { it.text }, isSynced = true)
    }
    return ParsedLyrics(emptyList(), raw.replace("\r\n", "\n").trim(), isSynced = false)
}
