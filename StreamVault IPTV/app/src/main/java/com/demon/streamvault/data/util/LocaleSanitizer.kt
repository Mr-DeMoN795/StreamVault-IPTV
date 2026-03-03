package com.demon.streamvault.data.util

object LocaleSanitizer {
    /**
     * Converts any Unicode decimal digits (e.g. Arabic-Indic) to ASCII 0-9.
     * Keeps all non-digit characters unchanged.
     */
    fun normalizeDigitsToAscii(input: String): String {
        if (input.isEmpty()) return input
        val out = StringBuilder(input.length)
        input.forEach { ch ->
            val numeric = Character.getNumericValue(ch)
            if (Character.isDigit(ch) && numeric in 0..9) {
                out.append(('0'.code + numeric).toChar())
            } else {
                out.append(ch)
            }
        }
        return out.toString()
    }
}
