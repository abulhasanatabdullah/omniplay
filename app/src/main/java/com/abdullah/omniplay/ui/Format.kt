package com.abdullah.omniplay.ui

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.util.Locale
import kotlin.math.abs

/** h:mm:ss when the file is an hour or longer, m:ss otherwise. */
fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

/** Signed offset used by the seek preview overlay, e.g. "+00:35". */
fun formatOffset(ms: Long): String {
    val sign = if (ms < 0) "-" else "+"
    val total = abs(ms) / 1000
    return String.format(Locale.US, "%s%02d:%02d", sign, total / 60, total % 60)
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0) return ""
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return String.format(Locale.US, if (value >= 10 || unit == 0) "%.0f %s" else "%.1f %s", value, units[unit])
}

fun extractVideoCodec(context: Context, uri: Uri, fallbackMime: String): String {
    return runCatching {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        var codecMime: String? = null
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("video/")) {
                codecMime = mime
                break
            }
        }
        extractor.release()
        codecMime?.let { formatMimeToCodecName(it) }
    }.getOrNull() ?: formatMimeToCodecName(fallbackMime)
}

fun formatMimeToCodecName(mime: String): String = when (mime.lowercase(Locale.US)) {
    "video/avc" -> "H.264 / AVC"
    "video/hevc" -> "H.265 / HEVC"
    "video/x-vnd.on2.vp8" -> "VP8"
    "video/x-vnd.on2.vp9" -> "VP9"
    "video/av01" -> "AV1"
    "video/mp4v-es" -> "MPEG-4"
    "video/3gpp" -> "H.263"
    "video/x-matroska" -> "MKV (Matroska)"
    else -> if (mime.startsWith("video/")) mime.removePrefix("video/").uppercase(Locale.US) else mime
}
