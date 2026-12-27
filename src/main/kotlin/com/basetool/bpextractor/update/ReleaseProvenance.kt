package com.basetool.bpextractor.update

import dev.sigstore.KeylessVerifier
import dev.sigstore.VerificationOptions
import dev.sigstore.bundle.Bundle
import dev.sigstore.strings.StringMatcher
import dev.sigstore.trustroot.SigstoreTrustedRoot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.HexFormat

/** Verifies public Sigstore bundles against the exact release workflow identity and MSI digest. */
internal object ReleaseProvenance {
    private const val WORKFLOW = "https://github.com/${UpdateChecker.REPO}/.github/workflows/ci.yml"
    private const val ISSUER = "https://token.actions.githubusercontent.com"
    private val verifier by lazy {
        KeylessVerifier.builder().trustedRootProvider {
            checkNotNull(javaClass.getResourceAsStream("/sigstore-trusted-root.json")).use {
                SigstoreTrustedRoot.from(it)
            }
        }.build()
    }

    fun covers(tag: String, sha256: String, response: String): Boolean {
        if (!tag.matches(Regex("""v\d+\.\d+\.\d+""")) || !UpdateChecker.isSha256Hex(sha256)) return false
        val entries = runCatching { Json.parseToJsonElement(response).jsonObject["attestations"]?.jsonArray }
            .getOrNull() ?: return false
        val identity = VerificationOptions.CertificateMatcher.fulcio()
            .issuer(StringMatcher.string(ISSUER))
            .subjectAlternativeName(StringMatcher.string("$WORKFLOW@refs/tags/$tag"))
            .build()
        val policy = VerificationOptions.builder().addCertificateMatchers(identity).build()
        val digest = HexFormat.of().parseHex(sha256)
        return entries.any { entry ->
            try {
                val bundle = Bundle.from(entry.jsonObject.getValue("bundle").toString().reader())
                val envelope = bundle.dsseEnvelope.orElse(null) ?: return@any false
                verifier.verify(digest, bundle, policy)
                val statement = Json.parseToJsonElement(envelope.payloadAsString).jsonObject
                statement["_type"]?.jsonPrimitive?.content == "https://in-toto.io/Statement/v1" &&
                    statement["predicateType"]?.jsonPrimitive?.content == "https://slsa.dev/provenance/v1"
            } catch (_: Exception) {
                false
            }
        }
    }
}
