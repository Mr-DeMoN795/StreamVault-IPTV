package com.demon.streamvault.data.api

fun buildXtreamStreamUrl(
    serverUrl: String,
    type: String,
    username: String,
    password: String,
    id: String,
    extension: String
): String {
    val base = serverUrl.trimEnd('/')
    val ext = extension.trim().trimStart('.')
    return "$base/$type/$username/$password/$id.$ext"
}
