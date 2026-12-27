package com.example.blue.feature.sleep

/** Feed chronological screen and keyguard changes, without app names or notification content. */
internal enum class NightEvent { SCREEN_ON, SCREEN_OFF, LOCKED, UNLOCKED, SHUTDOWN, STARTUP }

internal class NightRestTracker(private val startMs: Long, private val endMs: Long) {
    private var screenOnAt: Long? = null
    private var unlockedAt: Long? = null
    private var locked = false
    private var restStart: Long? = null
    private var interruptedMs = 0L
    private var longestMs = 0L
    private var bestStart: Long? = null

    // Prefer the actual unlock over a preceding lock-screen wake. On devices that omit
    // keyguard events, a screen-on interval is the only available sign of use.
    private val useStart: Long?
        get() = unlockedAt ?: screenOnAt?.takeUnless { locked }

    fun accept(event: NightEvent, timeMs: Long) {
        if (timeMs < startMs || timeMs >= endMs) return
        when (event) {
            NightEvent.SCREEN_ON -> if (screenOnAt == null) screenOnAt = timeMs
            NightEvent.LOCKED -> locked = true
            NightEvent.UNLOCKED -> {
                locked = false
                if (unlockedAt == null) unlockedAt = timeMs
            }
            NightEvent.SCREEN_OFF -> {
                val activeSince = useStart
                if (activeSince != null) {
                    val duration = timeMs - activeSince
                    if (restStart == null || duration > MAX_BREAK_MS) {
                        consider(activeSince)
                        restStart = timeMs
                        interruptedMs = 0
                    } else {
                        interruptedMs += duration
                    }
                } else if (screenOnAt == null && restStart == null) {
                    // The screen was already on when the query window began.
                    restStart = timeMs
                }
                // A locked wake followed by screen-off neither starts nor splits rest.
                screenOnAt = null
                unlockedAt = null
            }
            NightEvent.SHUTDOWN, NightEvent.STARTUP -> {
                // Never count time across a reboot. Startup alone gives no known shutdown time.
                if (event == NightEvent.SHUTDOWN) consider(useStart ?: timeMs)
                restStart = null
                interruptedMs = 0
                screenOnAt = null
                unlockedAt = null
                locked = false
            }
        }
    }

    fun bedtimeMillis(): Long? {
        // The phone may still be in use when the user opens the editor.
        consider(useStart ?: endMs)
        return bestStart
    }

    private fun consider(until: Long) {
        val start = restStart ?: return
        val restingMs = until - start - interruptedMs
        if (restingMs >= MIN_REST_MS && restingMs > longestMs) {
            longestMs = restingMs
            bestStart = start
        }
    }

    private companion object {
        const val MIN_REST_MS = 2 * 60 * 60 * 1000L
        const val MAX_BREAK_MS = 10 * 60 * 1000L
    }
}
