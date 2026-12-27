package com.example.blue.feature.sleep

import com.example.blue.feature.sleep.NightEvent.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NightRestTrackerTest {
    // Elapsed milliseconds from the chosen date's midnight; the window crosses midnight.
    private fun at(hour: Int, minute: Int = 0) =
        ((if (hour < 12) hour + 24 else hour) * 60 + minute) * 60_000L

    private fun night(end: Long = at(6), block: NightRestTracker.() -> Unit) =
        NightRestTracker(at(18), end).apply(block).bedtimeMillis()

    @Test fun fiveMinuteCheckAfterMidnightKeepsOriginalBedtime() {
        assertEquals(at(23, 40), night {
            accept(SCREEN_OFF, at(22, 30))
            accept(SCREEN_ON, at(22, 45))
            accept(UNLOCKED, at(22, 45))
            accept(SCREEN_OFF, at(23, 40))
            accept(LOCKED, at(23, 40))
            accept(SCREEN_ON, at(3, 20))
            accept(UNLOCKED, at(3, 20))
            accept(SCREEN_OFF, at(3, 25))
        })
    }

    @Test fun notificationAndChargerWakesDoNotSplitOrShortenRest() {
        assertEquals(at(0), night(end = at(2)) {
            accept(SCREEN_OFF, at(0))
            accept(LOCKED, at(0))
            accept(SCREEN_ON, at(0, 30))
            accept(SCREEN_OFF, at(0, 31))
            accept(SCREEN_ON, at(1))
            accept(LOCKED, at(1))
            accept(SCREEN_OFF, at(1, 20))
            accept(SCREEN_ON, at(1, 50))
        })
    }

    @Test fun pureLockScreenWakeCannotInventBedtime() {
        assertNull(night {
            accept(SCREEN_ON, at(22))
            accept(LOCKED, at(22))
            accept(SCREEN_OFF, at(22, 1))
        })
    }

    @Test fun lockedMinutesBeforeUnlockAreNotPhoneUse() {
        assertEquals(at(23), night {
            accept(SCREEN_OFF, at(23))
            accept(LOCKED, at(23))
            accept(SCREEN_ON, at(0, 30))
            accept(UNLOCKED, at(1))
            accept(SCREEN_OFF, at(1, 10))
        })
    }

    @Test fun tenMinuteBreakMergesButOneMillisecondLongerSplits() {
        fun withBreak(duration: Long) = night {
            accept(SCREEN_OFF, at(23))
            accept(SCREEN_ON, at(1))
            accept(UNLOCKED, at(1))
            accept(SCREEN_OFF, at(1) + duration)
        }
        assertEquals(at(23), withBreak(600_000))
        assertEquals(at(1, 10) + 1, withBreak(600_001))
    }

    @Test fun severalShortChecksMergeAndDoNotCountAsRest() {
        fun checked(end: Long) = night(end) {
            accept(SCREEN_OFF, at(23))
            accept(UNLOCKED, at(23, 30))
            accept(SCREEN_OFF, at(23, 35))
            accept(UNLOCKED, at(0, 30))
            accept(SCREEN_OFF, at(0, 36))
        }
        assertNull(checked(at(1, 10)))
        assertEquals(at(23), checked(at(1, 11)))
    }

    @Test fun pickLongestRestNotLastScreenOff() {
        assertEquals(at(22), night {
            accept(SCREEN_OFF, at(22))
            accept(UNLOCKED, at(2))
            accept(SCREEN_OFF, at(2, 20))
        })
    }

    @Test fun rankUsingRestTimeRatherThanWallTime() {
        assertEquals(at(3), night {
            accept(SCREEN_OFF, at(23))
            accept(UNLOCKED, at(0))
            accept(SCREEN_OFF, at(0, 10))
            accept(UNLOCKED, at(2, 5))
            accept(SCREEN_OFF, at(3))
        })
    }

    @Test fun devicesWithoutKeyguardEventsStillHandleShortAndLongChecks() {
        assertEquals(at(23, 15), night {
            accept(SCREEN_OFF, at(20))
            accept(SCREEN_ON, at(21))
            accept(SCREEN_OFF, at(23, 15))
            accept(SCREEN_ON, at(0, 30))
            accept(SCREEN_OFF, at(0, 34))
        })
    }

    @Test fun aStillOpenSessionStopsTheClockAtUnlock() {
        assertNull(night {
            accept(SCREEN_OFF, at(23))
            accept(LOCKED, at(23))
            accept(SCREEN_ON, at(0))
            accept(UNLOCKED, at(0, 20))
        })
    }

    @Test fun noGuessWithoutEnoughEvidence() {
        assertNull(night {})
        assertNull(night { accept(SCREEN_OFF, at(4, 1)) })
        assertNull(night(end = at(23, 30)) { accept(SCREEN_OFF, at(22)) })
        assertNull(night { accept(SCREEN_OFF, at(17, 59)); accept(SCREEN_OFF, at(6)) })
        assertEquals(at(18), night(end = at(20)) { accept(SCREEN_OFF, at(18)) })
    }

    @Test fun duplicateEventsDoNotChangeTheStartOfAnInterval() {
        assertEquals(at(0, 20), night {
            accept(SCREEN_OFF, at(22, 30))
            accept(SCREEN_ON, at(0))
            accept(UNLOCKED, at(0))
            accept(SCREEN_ON, at(0, 15))
            accept(UNLOCKED, at(0, 15))
            accept(SCREEN_OFF, at(0, 20))
            accept(SCREEN_OFF, at(1))
        })
    }

    @Test fun poweredOffTimeIsNotRest() {
        assertNull(night {
            accept(SCREEN_OFF, at(23))
            accept(SHUTDOWN, at(0))
            accept(STARTUP, at(4, 30))
            accept(SCREEN_OFF, at(5))
        })
        assertNull(night {
            accept(SCREEN_OFF, at(23))
            accept(STARTUP, at(5))
        })
    }
}
