package com.demon.streamvault.data.util

import java.util.Locale

object SearchNormalizer {
    private val whitespaceRegex = Regex("\\s+")

    fun normalize(input: String): String {
        val base = input.lowercase(Locale.ROOT).trim()
        if (base.isEmpty()) return ""
        return base.replace(whitespaceRegex, " ")
    }
}
