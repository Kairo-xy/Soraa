package com.example.core

import java.util.Locale

/**
 * Natural alphanumeric comparator so "page_2.jpg" sorts before "page_10.jpg".
 */
object NaturalSort : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        val sa = a.lowercase(Locale.ROOT)
        val sb = b.lowercase(Locale.ROOT)
        var ia = 0
        var ib = 0
        while (ia < sa.length && ib < sb.length) {
            val ca = sa[ia]
            val cb = sb[ib]
            if (ca.isDigit() && cb.isDigit()) {
                val startA = ia
                while (ia < sa.length && sa[ia].isDigit()) ia++
                val startB = ib
                while (ib < sb.length && sb[ib].isDigit()) ib++
                val numA = sa.substring(startA, ia).trimStart('0').ifEmpty { "0" }
                val numB = sb.substring(startB, ib).trimStart('0').ifEmpty { "0" }
                if (numA.length != numB.length) return numA.length.compareTo(numB.length)
                val cmp = numA.compareTo(numB)
                if (cmp != 0) return cmp
            } else {
                if (ca != cb) return ca.compareTo(cb)
                ia++
                ib++
            }
        }
        return sa.length.compareTo(sb.length)
    }

    fun isSafeArchiveEntry(entryName: String): Boolean {
        if (entryName.isBlank() || entryName.contains('\u0000')) return false
        val normalized = entryName.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.contains("://")) return false
        val segments = normalized.split('/')
        return segments.none { it == ".." }
    }

    fun isImageEntry(name: String): Boolean {
        if (!isSafeArchiveEntry(name)) return false
        val lower = name.lowercase(Locale.ROOT)
        if (lower.startsWith("__macosx/") || lower.substringAfterLast('/').startsWith("._")) return false
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
            lower.endsWith(".png") || lower.endsWith(".webp") ||
            lower.endsWith(".gif") || lower.endsWith(".bmp")
    }
}

object FormatUtils {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var v = bytes.toDouble()
        var idx = 0
        while (v >= 1024.0 && idx < units.lastIndex) {
            v /= 1024.0
            idx++
        }
        return if (idx == 0) "$bytes B" else String.format(Locale.US, "%.1f %s", v, units[idx])
    }

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSec = ms / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
    }

    fun stripHtml(raw: String): String {
        return raw
            .replace(Regex("<(script|style)[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</(p|div|h[1-6]|li|tr|blockquote)>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }
}
