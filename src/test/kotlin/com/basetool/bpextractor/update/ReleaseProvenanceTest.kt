package com.basetool.bpextractor.update

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReleaseProvenanceTest {
    private val tag = "v2.15.0"
    private val digest = "e05d68911133a706f723ff26f94e6de2a838dcfce4bda08ac92fd12761cf745c"
    private val bundle = requireNotNull(javaClass.getResourceAsStream("/release-v2.15.0.sigstore.json"))
        .bufferedReader().use { it.readText() }
    private val response = """{"attestations":[{"bundle":$bundle}]}"""

    @Test
    fun acceptsPublishedWorkflowProof() {
        assertTrue(ReleaseProvenance.covers(tag, digest, response))
    }

    @Test
    fun rejectsOtherIdentityOrDigest() {
        assertFalse(ReleaseProvenance.covers("v2.15.1", digest, response))
        assertFalse(ReleaseProvenance.covers(tag, "0".repeat(64), response))
    }

    @Test
    fun refusesTamperedSignature() {
        val tampered = response.replaceFirst("\"sig\":\"", "\"sig\":\"AAAA")
        assertFalse(ReleaseProvenance.covers(tag, digest, tampered))
    }

    @Test
    fun missingOrMalformedProofFailsClosed() {
        for (invalid in listOf("{}", "invalid", """{"attestations":[]}""", """{"attestations":[{"bundle":{}}]}""")) {
            assertFalse(ReleaseProvenance.covers(tag, digest, invalid))
        }
    }
}
