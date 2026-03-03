package com.demon.streamvault.data.api

import com.demon.streamvault.data.util.LocaleSanitizer
import java.util.Locale

/**
 * Normalizes IPTV server URLs to ensure they work correctly with Retrofit.
 * 
 * Rules:
 * 1. If no protocol specified, assume HTTP (most Xtream servers use HTTP)
 * 2. Retrofit baseUrl MUST end with "/"
 * 3. Preserve user's protocol choice (http vs https)
 */
object UrlNormalizer {
    /**
     * Normalizes a server URL for use with Retrofit.
     * 
     * @param input The user-entered server URL
     * @return Normalized URL ending with "/"
     * 
     * Examples:
     * - "example.com:8080" -> "http://example.com:8080/"
     * - "http://example.com" -> "http://example.com/"
     * - "https://example.com:8443" -> "https://example.com:8443/"
     * - "http://example.com/" -> "http://example.com/" (no change)
     */
    fun normalizeBaseUrl(input: String): String {
        var url = LocaleSanitizer.normalizeDigitsToAscii(input).trim()
        
        // Remove trailing slashes first to avoid double slashes
        url = url.trimEnd('/')
        
        // If user entered without protocol, assume HTTP (most Xtream servers are HTTP)
        if (!url.startsWith("http://", ignoreCase = true) && 
            !url.startsWith("https://", ignoreCase = true)) {
            url = "http://$url"
        }

        // Common misconfiguration: using https with port 80 (plain HTTP) or http with port 443 (TLS).
        // If the port strongly implies the protocol, correct it so the app doesn't hit
        // "Unable to parse TLS packet header" when the server is actually HTTP.
        val lower = url.lowercase(Locale.ROOT)
        if (lower.startsWith("https://") && (lower.contains(":80/") || lower.endsWith(":80"))) {
            url = "http://" + url.substringAfter("://")
        } else if (lower.startsWith("http://") && (lower.contains(":443/") || lower.endsWith(":443"))) {
            url = "https://" + url.substringAfter("://")
        }
        
        // Retrofit baseUrl MUST end with "/"
        if (!url.endsWith("/")) {
            url += "/"
        }
        
        return url
    }

    /**
     * Extracts a base URL from full Xtream links (e.g., get.php, player_api.php).
     * If the input is already a base URL, it is normalized as-is.
     */
    fun normalizeXtreamBaseUrl(input: String): String {
        var raw = input.trim()
        if (raw.isBlank()) return normalizeBaseUrl(raw)

        if (!raw.startsWith("http://", ignoreCase = true) &&
            !raw.startsWith("https://", ignoreCase = true)
        ) {
            raw = "http://$raw"
        }

        return try {
            val uri = java.net.URI(raw)
            val host = uri.host ?: return normalizeBaseUrl(raw)
            val scheme = uri.scheme ?: "http"
            val port = if (uri.port != -1) ":${uri.port}" else ""
            val base = "$scheme://$host$port"
            normalizeBaseUrl(base)
        } catch (_: Exception) {
            normalizeBaseUrl(raw)
        }
    }
    
    /**
     * Validates that a URL looks like a valid server URL.
     */
    fun isValidServerUrl(url: String): Boolean {
        val normalized = normalizeBaseUrl(url)
        return normalized.startsWith("http://") || normalized.startsWith("https://")
    }
}
