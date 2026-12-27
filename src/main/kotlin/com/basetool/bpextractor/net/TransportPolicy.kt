package com.basetool.bpextractor.net

import java.net.URI

/** Parses outbound URLs before any connection is opened. */
object TransportPolicy {
    const val PRODUCTION_INGEST = "https://ingest.profit-base.online"
    private val schemes = setOf("http", "https")
    private val loopback = setOf("localhost", "127.0.0.1", "[::1]")

    fun isLocalOrigin(url: String): Boolean {
        val uri = try {
            URI.create(url)
        } catch (_: IllegalArgumentException) {
            return false
        }
        return uri.scheme?.lowercase() in schemes && uri.host?.lowercase() in loopback &&
            uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null &&
            (uri.rawPath.isEmpty() || uri.rawPath == "/") && !uri.rawAuthority.endsWith(':') &&
            (uri.port == -1 || uri.port in 1..65535)
    }

    fun isIngestOrigin(url: String): Boolean =
        url.removeSuffix("/") == PRODUCTION_INGEST || isLocalOrigin(url)

    fun isAllowedServerUrl(url: String): Boolean {
        val uri = try {
            URI(url.trim())
        } catch (_: Exception) {
            return false
        }
        val host = uri.host?.lowercase() ?: return false
        if (uri.rawUserInfo != null) return false
        return when (uri.scheme?.lowercase()) {
            "https" -> true
            "http" -> host in loopback
            else -> false
        }
    }
}
