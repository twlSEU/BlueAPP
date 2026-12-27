package com.example.blue.feature.payment

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class ListenerRecoveryTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val waits = Channel<Unit>(Channel.RENDEZVOUS)
    private var now = 100L
    private val calls = mutableListOf<Boolean>()
    private val delays = mutableListOf<Long>()
    private var granted = true
    private var reject = false
    private val binding = object : ListenerBinding {
        override var supportsReset = true
        override fun allowed() = granted
        override fun request(reset: Boolean) {
            calls += reset
            if (reject) throw SecurityException()
        }
    }
    private val controller = ListenerRecovery(scope, { now }) {
        delays += it
        waits.receive()
    }
    private val state get() = controller.state.value
    private fun advance() = assertTrue(waits.trySend(Unit).isSuccess)

    @After fun close() { scope.cancel() }

    @Test fun manualRetryRespondsImmediatelyAndTimesOutWithoutACallback() {
        controller.recover(binding, manual = true)
        controller.recover(binding, manual = true)
        assertEquals(ListenerState.CONNECTING, state)
        assertEquals(listOf(false), calls)
        advance()
        assertEquals(listOf(false, true), calls)
        assertEquals(ListenerState.CONNECTING, state)
        advance()
        assertEquals(ListenerState.FAILED, state)
        assertEquals(listOf(2000L, 3000L), delays)
        controller.recover(binding, manual = true)
        assertEquals(ListenerState.CONNECTING, state)
        assertEquals(listOf(false, true, false), calls)
    }

    @Test fun pendingSystemBindWinsWithoutAnyRebind() {
        controller.recover(binding)
        assertEquals(listOf(500L), delays)
        controller.connected(Any())
        assertFalse(waits.trySend(Unit).isSuccess)
        controller.recover(binding)
        assertTrue(calls.isEmpty())
        assertEquals(ListenerState.CONNECTED, state)
    }

    @Test fun rebindCallbackCancelsResetAndLateServiceDestructionCannotDisconnectReplacement() {
        val old = Any()
        val current = Any()
        controller.recover(binding)
        advance()
        controller.connected(old)
        assertEquals(listOf(false), calls)
        assertFalse(waits.trySend(Unit).isSuccess)
        controller.connected(current)
        controller.disconnected(old, binding)
        assertFalse(controller.isConnected(old))
        assertTrue(controller.isConnected(current))
        assertEquals(ListenerState.CONNECTED, state)
    }

    @Test fun repeatedDisconnectsAreBoundedButManualRetryStaysAvailable() {
        val token = Any()
        controller.recover(binding)
        controller.connected(token)
        controller.disconnected(token, binding)
        advance()
        assertEquals(listOf(false), calls)
        controller.connected(token)
        controller.disconnected(token, binding)
        assertEquals(ListenerState.DISCONNECTED, state)
        controller.recover(binding)
        assertEquals(ListenerState.DISCONNECTED, state)
        controller.recover(binding, manual = true)
        assertEquals(listOf(false, false), calls)
    }

    @Test fun returningAfterCooldownCanRecoverAndLateConnectionIsAccepted() {
        controller.recover(binding)
        repeat(3) { advance() }
        assertEquals(ListenerState.FAILED, state)
        controller.recover(binding)
        assertEquals(ListenerState.FAILED, state)
        now += 15_000
        controller.recover(binding)
        assertEquals(ListenerState.CONNECTING, state)
        repeat(3) { advance() }
        controller.connected(Any())
        assertEquals(ListenerState.CONNECTED, state)
    }

    @Test fun olderAndroidUsesOrdinaryRebindOnly() {
        binding.supportsReset = false
        controller.recover(binding, manual = true)
        repeat(2) { advance() }
        assertEquals(listOf(false), calls)
        assertEquals(ListenerState.FAILED, state)
    }

    @Test fun absenceOrLossOfGrantPreventsFurtherRequests() {
        granted = false
        controller.recover(binding, manual = true)
        assertTrue(calls.isEmpty())
        granted = true
        controller.recover(binding)
        advance()
        granted = false
        advance()
        assertEquals(ListenerState.DISCONNECTED, state)
        assertEquals(listOf(false), calls)
    }

    @Test fun stopCancelsQueuedWorkAndClearsOwnership() {
        val token = Any()
        controller.recover(binding, manual = true)
        controller.stop()
        assertFalse(waits.trySend(Unit).isSuccess)
        assertEquals(ListenerState.DISCONNECTED, state)
        controller.recover(binding)
        assertEquals(ListenerState.CONNECTING, state)
        controller.connected(token)
        controller.stop()
        controller.disconnected(token, binding)
        assertFalse(controller.isConnected(token))
        assertEquals(ListenerState.DISCONNECTED, state)
        assertEquals(listOf(false), calls)
    }

    @Test fun systemRejectionIsShownAsFailure() {
        reject = true
        controller.recover(binding, manual = true)
        assertEquals(ListenerState.FAILED, state)
        assertEquals(listOf(false), calls)
    }
}
