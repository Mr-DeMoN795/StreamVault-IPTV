package com.demon.streamvault.ui.util

import com.demon.streamvault.data.model.LiveChannel
import java.util.Locale

/**
 * Groups Live channels that are essentially the same brand but different mirrors/variants.
 * Example: "BeIN Sport FHD M 1" and "BeIN Sport FHD M 2" -> "BeIN Sport FHD".
 */
fun liveGroupName(rawName: String): String {
    val n = rawName.trim().replace(Regex("\\s+"), " ")

    // Remove common mirror/variant tokens like "(Q)", "(M)", "(S)", "(Y)", "(G)" etc.
    // We only strip short parenthesized tags (1-3 letters) to avoid removing meaningful descriptors.
    val normalized = n.replace(Regex("\\s*\\(([A-Za-z]{1,3})\\)\\s*"), " ").trim().replace(Regex("\\s+"), " ")

    // Common IPTV naming patterns:
    //  - "... M 1", "... M1", "... Mirror 1", "... 1"
    //  - Sometimes suffix includes extra tokens like "(Backup)".
    val withoutMirror = normalized
        .replace(Regex("(?i)\\s+(mirror)\\s*\\d+.*$"), "")
        .replace(Regex("(?i)\\s+M\\s*\\d+.*$"), "")
        .replace(Regex("(?i)\\s+CH\\s*\\d+.*$"), "")
        .replace(Regex("(?i)\\s+backup\\s*\\d*.*$"), "")
        .trim()

    // If the name ends with a simple channel number, drop it only when it looks like a variant.
    // (We avoid stripping years by limiting to 1-2 digits.)
    return withoutMirror.replace(Regex("\\s+[0-9]{1,2}$"), "").trim()
}

/**
 * Stable key for navigation.
 */
fun liveGroupKey(rawName: String): String {
    val base = liveGroupName(rawName).lowercase(Locale.ROOT)
    return base
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .ifBlank { "group" }
}

data class LiveChannelGroup(
    val key: String,
    val displayName: String,
    val channels: List<LiveChannel>
)

/**
 * Build grouped tiles for the Live browse grid.
 */
fun groupLiveChannels(channels: List<LiveChannel>): List<LiveChannelGroup> {
    if (channels.isEmpty()) return emptyList()
    return channels
        .groupBy { liveGroupKey(it.name) }
        .map { (k, list) ->
            val title = liveGroupName(list.first().name)
            LiveChannelGroup(
                key = k,
                displayName = title,
                channels = list
            )
        }
        .sortedBy { it.displayName.lowercase(Locale.ROOT) }
}
