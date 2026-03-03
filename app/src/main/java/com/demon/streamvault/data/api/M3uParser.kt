package com.demon.streamvault.data.api

data class M3uEntry(
    val name: String,
    val group: String?,
    val logo: String?,
    val url: String
)

object M3uParser {
    fun parse(text: String): List<M3uEntry> {
        val lines = text.lineSequence().map { it.trim() }.toList()
        val out = ArrayList<M3uEntry>()

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                val name = parseDisplayName(line)
                val group = parseAttr(line, "group-title")
                val logo = parseAttr(line, "tvg-logo")

                // Next non-empty, non-comment line is the URL
                var j = i + 1
                var url: String? = null
                while (j < lines.size) {
                    val candidate = lines[j]
                    if (candidate.isNotBlank() && !candidate.startsWith("#")) {
                        url = candidate
                        break
                    }
                    j++
                }

                if (!url.isNullOrBlank()) {
                    val finalName = name.ifBlank { parseAttr(line, "tvg-name") ?: "Channel" }
                    out.add(M3uEntry(finalName, group, logo, url))
                }

                i = if (j > i) j else i + 1
            } else {
                i++
            }
        }

        return out
    }

    private fun parseDisplayName(extinf: String): String {
        val comma = extinf.indexOf(',')
        if (comma == -1 || comma == extinf.length - 1) return ""
        return extinf.substring(comma + 1).trim()
    }

    private fun parseAttr(line: String, key: String): String? {
        val regex = Regex("""$key="([^"]*)"""", RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.getOrNull(1)?.trim().takeIf { !it.isNullOrBlank() }
    }
}
