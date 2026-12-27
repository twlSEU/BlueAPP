package com.example.blue.feature.payment

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal enum class ListenerState { DISCONNECTED, CONNECTING, CONNECTED, FAILED }

internal interface ListenerBinding {
    fun allowed(): Boolean
    fun request(reset: Boolean)
    val supportsReset: Boolean
}

// All events, including the service callbacks, are serialized on the main thread.
internal class ListenerRecovery(
    private val scope: CoroutineScope,
    private val now: () -> Long,
    private val pause: suspend (Long) -> Unit = { delay(it) },
) {
    private val current = MutableStateFlow(ListenerState.DISCONNECTED)
    val state = current.asStateFlow()
    private var owner: Any? = null
    private var job: Job? = null
    private var nextAutomaticAttempt = 0L
    private var nextDisconnectAttempt = 0L

    fun connected(token: Any) {
        owner = token
        current.value = ListenerState.CONNECTED
        job?.cancel()
    }

    fun isConnected(token: Any) = owner === token

    fun disconnected(token: Any, binding: ListenerBinding) {
        // An old instance's onDestroy can arrive after its replacement has connected.
        if (owner !== token) return
        owner = null
        current.value = ListenerState.DISCONNECTED
        // A real disconnect can happen right after a resume. Give it its own retry budget.
        if (now() >= nextDisconnectAttempt) {
            nextDisconnectAttempt = now() + 15_000
            nextAutomaticAttempt = 0L
            recover(binding)
        }
    }

    fun stop() {
        owner = null
        current.value = ListenerState.DISCONNECTED
        job?.cancel()
        nextAutomaticAttempt = 0
        nextDisconnectAttempt = 0
    }

    fun recover(binding: ListenerBinding, manual: Boolean = false) {
        if (owner != null || current.value == ListenerState.CONNECTING) return
        if (!manual && now() < nextAutomaticAttempt) return
        if (!binding.allowed()) {
            current.value = ListenerState.DISCONNECTED
            return
        }
        nextAutomaticAttempt = now() + 15_000
        current.value = ListenerState.CONNECTING
        job = scope.launch {
            try {
                // Allow a pending system bind to finish first. A button press needs no delay.
                if (!manual) pause(500)
                if (!binding.allowed()) return@launch
                binding.request(reset = false)
                pause(2_000)
                if (!binding.allowed()) return@launch
                if (binding.supportsReset) {
                    binding.request(reset = true)
                }
                pause(3_000)
                // A successful binder call is not a connection. Only connected() can confirm that.
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RuntimeException) {
                // The system can reject requests if access changed or the listener was stopped.
            } finally {
                if (isActive && current.value == ListenerState.CONNECTING) {
                    current.value = if (binding.allowed()) ListenerState.FAILED else ListenerState.DISCONNECTED
                }
            }
        }
    }
}
