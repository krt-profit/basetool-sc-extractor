package com.basetool.bpextractor.ui.refinery

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalEndpointTest {
    @Test
    fun editingTheEndpointInvalidatesReadinessAndDoesNotBlockOfflineOcr() = runBlocking {
        var calls = 0
        val state = RefineryUiState(clientFor = {
            calls++
            error("Unexpected connection")
        })
        state.usePrimary = true
        state.ollamaStatus = OllamaStatus.Ready
        state.maxReached = 3
        state.editEndpoint("https://remote.example")
        state.recheckOllama(this)
        assertFalse(state.endpointAllowed)
        assertFalse(state.preflightReady)
        assertTrue(state.maxReached == 0)
        state.chooseAssistance(this, primary = false, secondary = false)
        assertTrue(state.preflightReady)
        assertTrue(calls == 0)
    }
}
