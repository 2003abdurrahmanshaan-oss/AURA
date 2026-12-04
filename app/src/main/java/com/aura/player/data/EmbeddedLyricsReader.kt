package com.aura.player.data

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.InputStream
import java.nio.charset.Charset

/**
 * Reads lyrics stored inside the audio file itself: MP3 (ID3v2 USLT frame) and FLAC (Vorbis comment).
 * Other formats return null; use "Import" to attach a .lrc / .txt file instead.
 */
object EmbeddedLyricsReader {

    fun read(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { readFrom(BufferedInputStream(it)) }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun readFrom(input: InputStream): String? {
        val magic = ByteArray(4)
        if (!input.readFully(magic)) return null
        return when {
            magic[0] == 'I'.code.toByte() && magic[1] == 'D'.code.toByte() && magic[2] == '3'.code.toByte() -> readId3(input, magic)
            String(magic, Charsets.ISO_8859_1) == "fLaC" -> readFlac(input)
            else -> null
        }
    }

    // ---------------- ID3v2 ----------------

    private fun readId3(input: InputStream, magic: ByteArray): String? {
        val rest = ByteArray(6)
        if (!input.readFully(rest)) return null
        val version = magic[3].toInt()
        val flags = rest[1].toInt()
        val size = syncsafe(rest, 2)
        if (size <= 0 || size > 16 * 1024 * 1024) return null
        val tag = ByteArray(size)
        if (!input.readFully(tag)) return null

        var pos = 0
        if (flags and 0x40 != 0 && version >= 3 && tag.size >= 4) {
            val ext = if (version == 4) syncsafe(tag, 0) else readInt(tag, 0) + 4
            pos += ext
        }
        val idLen = if (version == 2) 3 else 4
        val headerLen = if (version == 2) 6 else 10
        while (pos + headerLen <= tag.size) {
            if (tag[pos].toInt() == 0) break // padding
            val id = String(tag, pos, idLen, Charsets.ISO_8859_1)
            val frameSize = when (version) {
                2 -> ((tag[pos + 3].toInt() and 0xFF) shl 16) or ((tag[pos + 4].toInt() and 0xFF) shl 8) or (tag[pos + 5].toInt() and 0xFF)
                4 -> syncsafe(tag, pos + 4)
                else -> readInt(tag, pos + 4)
            }
            val start = pos + headerLen
            if (frameSize < 0 || start + frameSize > tag.size) break
            if (id == "USLT" || id == "ULT") return decodeUslt(tag, start, frameSize)
            pos = start + frameSize
        }
        return null
    }

    private fun decodeUslt(tag: ByteArray, start: Int, size: Int): String? {
        if (size < 5) return null
        val enc = tag[start].toInt()
        var p = start + 4 // encoding byte + 3 language bytes
        val end = start + size
        val wide = enc == 1 || enc == 2
        // Skip the content descriptor (terminated string).
        while (p < end) {
            if (wide) {
                if (p + 1 < end && tag[p].toInt() == 0 && tag[p + 1].toInt() == 0) { p += 2; break }
                p += 2
            } else {
                if (tag[p].toInt() == 0) { p += 1; break }
                p += 1
            }
        }
        if (p >= end) return null
        val charset: Charset = when (enc) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        return String(tag, p, end - p, charset).trimEnd('\u0000')
    }

    // ---------------- FLAC ----------------

    private fun readFlac(input: InputStream): String? {
        while (true) {
            val h = ByteArray(4)
            if (!input.readFully(h)) return null
            val last = h[0].toInt() and 0x80 != 0
            val type = h[0].toInt() and 0x7F
            val len = ((h[1].toInt() and 0xFF) shl 16) or ((h[2].toInt() and 0xFF) shl 8) or (h[3].toInt() and 0xFF)
            if (type == 4) {
                if (len > 8 * 1024 * 1024) return null
                val block = ByteArray(len)
                if (!input.readFully(block)) return null
                return parseVorbisLyrics(block)
            }
            if (!input.skipFully(len.toLong())) return null
            if (last) return null
        }
    }

    private fun parseVorbisLyrics(b: ByteArray): String? {
        var p = 0
        fun le(): Int { val v = (b[p].toInt() and 0xFF) or ((b[p + 1].toInt() and 0xFF) shl 8) or
            ((b[p + 2].toInt() and 0xFF) shl 16) or ((b[p + 3].toInt() and 0xFF) shl 24); p += 4; return v }
        if (b.size < 8) return null
        p += le() // vendor string
        if (p + 4 > b.size) return null
        val count = le()
        repeat(count) {
            if (p + 4 > b.size) return null
            val l = le()
            if (l < 0 || p + l > b.size) return null
            val comment = String(b, p, l, Charsets.UTF_8)
            p += l
            val eq = comment.indexOf('=')
            if (eq > 0) {
                val key = comment.substring(0, eq).uppercase()
                if (key == "LYRICS" || key == "UNSYNCEDLYRICS") return comment.substring(eq + 1)
            }
        }
        return null
    }

    // ---------------- helpers ----------------

    private fun syncsafe(b: ByteArray, o: Int) =
        ((b[o].toInt() and 0x7F) shl 21) or ((b[o + 1].toInt() and 0x7F) shl 14) or
            ((b[o + 2].toInt() and 0x7F) shl 7) or (b[o + 3].toInt() and 0x7F)

    private fun readInt(b: ByteArray, o: Int) =
        ((b[o].toInt() and 0xFF) shl 24) or ((b[o + 1].toInt() and 0xFF) shl 16) or
            ((b[o + 2].toInt() and 0xFF) shl 8) or (b[o + 3].toInt() and 0xFF)

    private fun InputStream.readFully(buf: ByteArray): Boolean {
        var off = 0
        while (off < buf.size) {
            val n = read(buf, off, buf.size - off)
            if (n < 0) return false
            off += n
        }
        return true
    }

    private fun InputStream.skipFully(count: Long): Boolean {
        var left = count
        while (left > 0) {
            val n = skip(left)
            if (n <= 0) { if (read() < 0) return false else left-- } else left -= n
        }
        return true
    }
}
