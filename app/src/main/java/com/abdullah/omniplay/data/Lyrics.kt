package com.abdullah.omniplay.data

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

/** The words of a song. [timesMs] has one entry per line, or none when the words carry no times. */
data class Lyrics(val lines: List<String>, val timesMs: List<Long> = emptyList()) {

    val timed: Boolean get() = timesMs.isNotEmpty()

    /** The line being sung at [positionMs]; -1 before the first one, or without times. */
    fun lineAt(positionMs: Long): Int = timesMs.indexOfLast { it <= positionMs }
}

private val TIME = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
private val WORD_TIME = Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""")
private val OFFSET = Regex("""^\[offset:\s*([+-]?\d+)\s*]$""", RegexOption.IGNORE_CASE)
private val TAG = Regex("""^\[[a-zA-Z#]+:.*]$""")

/**
 * Reads `.lrc` text, or plain words if no line has a time. A line can carry several times, for a
 * chorus. Null when there is nothing to show.
 */
fun parseLyrics(text: String): Lyrics? {
    var offset = 0L
    val timed = mutableListOf<Pair<Long, String>>()
    val plain = mutableListOf<String>()
    text.removePrefix("\uFEFF").lineSequence().map { it.trim() }.forEach { line ->
        OFFSET.find(line)?.let {
            offset = it.groupValues[1].toLongOrNull() ?: 0L
            return@forEach
        }
        // Times count only at the start of the line.
        var rest = line
        val times = mutableListOf<Long>()
        while (true) {
            val time = TIME.matchAt(rest, 0) ?: break
            times += millis(time)
            rest = rest.substring(time.range.last + 1).trimStart()
        }
        if (times.isNotEmpty()) {
            val words = rest.replace(WORD_TIME, "").trim()
            times.forEach { timed += it to words }
        } else if (!TAG.matches(line)) {
            plain += line
        }
    }
    if (timed.any { it.second.isNotEmpty() }) {
        // A positive offset brings the words forward.
        val sorted = timed.sortedBy { it.first }
        return Lyrics(sorted.map { it.second }, sorted.map { (it.first - offset).coerceAtLeast(0L) })
    }
    val words = plain.dropWhile { it.isEmpty() }.dropLastWhile { it.isEmpty() }
    return if (words.isEmpty()) null else Lyrics(words)
}

private fun millis(time: MatchResult): Long {
    val (minutes, seconds, fraction) = time.destructured
    // ".5", ".50" and ".500" are all half a second.
    return minutes.toLong() * 60_000 + seconds.toLong() * 1_000 + fraction.padEnd(3, '0').toLong()
}

/** The text of a lyrics file, whatever its encoding. Null when it does not look like text. */
fun decodeText(bytes: ByteArray): String? {
    fun startsWith(vararg mark: Int) =
        bytes.size >= mark.size && mark.indices.all { bytes[it] == mark[it].toByte() }
    if (startsWith(0xFF, 0xFE) || startsWith(0xFE, 0xFF)) return String(bytes, Charsets.UTF_16)
    if (bytes.any { it == 0.toByte() }) return null
    return try {
        // Unlike String(), this refuses bytes that are not UTF-8.
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        String(bytes, Charset.forName("windows-1252"))
    }
}

/** The words in an ID3 `USLT` frame: encoding, language, a description, then the text. */
fun decodeUslt(data: ByteArray): String? {
    if (data.size < 5) return null
    val charset = when (data[0].toInt()) {
        0 -> Charsets.ISO_8859_1
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> return null
    }
    val width = if (data[0].toInt() in 1..2) 2 else 1
    var at = 4
    while (at + width <= data.size && (0 until width).any { data[at + it] != 0.toByte() }) at += width
    val start = at + width
    if (start >= data.size) return null
    return String(data, start, data.size - start, charset).trimEnd('\u0000')
}
