package com.basetool.bpextractor.net.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** Resolves the device flow as one set of same-origin endpoints. */
@Serializable
internal data class IssuerEndpoints(
    val issuer: String,
    @SerialName("device_authorization_endpoint") val device: String,
    @SerialName("token_endpoint") val token: String,
    @SerialName("revocation_endpoint") val revoke: String,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun discover(issuer: String, http: HttpClient): IssuerEndpoints {
            val request = HttpRequest.newBuilder(URI.create("$issuer/.well-known/openid-configuration"))
                .timeout(Duration.ofSeconds(4))
                .header("Accept", "application/json")
                .build()
            val response = try {
                http.send(request, HttpResponse.BodyHandlers.ofString())
            } catch (_: IOException) {
                return fallback(issuer)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                throw DeviceGrantException("Issuer discovery interrupted")
            }
            if (response.statusCode() != 200) return fallback(issuer)
            return parse(issuer, response.body())
        }

        internal fun parse(issuer: String, body: String): IssuerEndpoints {
            val origin = URI.create(issuer)
            val endpoints = try {
                json.decodeFromString<IssuerEndpoints>(body)
            } catch (_: IllegalArgumentException) {
                throw DeviceGrantException("Invalid issuer discovery document")
            }
            val urls = listOf(endpoints.device, endpoints.token, endpoints.revoke)
            if (issuer != endpoints.issuer || urls.any { !sameOrigin(origin, it) }) {
                throw DeviceGrantException("Untrusted issuer discovery document")
            }
            return endpoints
        }

        private fun sameOrigin(origin: URI, endpoint: String): Boolean {
            val url = try {
                URI.create(endpoint)
            } catch (_: IllegalArgumentException) {
                return false
            }
            return url.scheme == origin.scheme && url.host.equals(origin.host, ignoreCase = true) &&
                url.port == origin.port && url.rawUserInfo == null && url.rawFragment == null &&
                !url.rawPath.isNullOrEmpty()
        }

        private fun fallback(issuer: String): IssuerEndpoints {
            val base = "$issuer/protocol/openid-connect"
            return IssuerEndpoints(issuer, "$base/auth/device", "$base/token", "$base/revoke")
        }
    }
}
