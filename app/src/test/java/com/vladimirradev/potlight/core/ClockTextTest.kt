package com.vladimirradev.potlight.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockTextTest {
    @Test
    fun roundsUpToWholeSeconds() {
        assertEquals("9:00", clockText(540_000))
        assertEquals("0:01", clockText(1))
        assertEquals("0:59", clockText(58_001))
    }

    @Test
    fun showsHoursWhenNeeded() {
        assertEquals("1:02:05", clockText(3_725_000))
    }

    @Test
    fun overdueTimeHasPlusSign() {
        assertEquals("0:00", clockText(0))
        assertEquals("+0:30", clockText(-30_000))
    }
}
