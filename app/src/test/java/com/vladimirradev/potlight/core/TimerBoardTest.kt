package com.vladimirradev.potlight.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerBoardTest {
    private var now = 0L
    private val board = TimerBoard { now }

    @Test
    fun runningTimerCountsDown() {
        val id = board.start("pasta", 9 * 60)
        now = 60_000
        assertEquals(8 * 60_000L, board.remainingMs(id))
        assertEquals(TimerState.RUNNING, board.state(id))
    }

    @Test
    fun warningInLastMinuteThenDoneAndOverdue() {
        val id = board.start("eggs", 120)
        now = 61_000
        assertEquals(TimerState.WARNING, board.state(id))
        now = 120_000
        assertEquals(TimerState.DONE, board.state(id))
        now = 150_000
        assertEquals(-30_000L, board.remainingMs(id))
        assertEquals(TimerState.DONE, board.state(id))
    }

    @Test
    fun shortTimerWarnsOnlyInItsSecondHalf() {
        val id = board.start("tea", 30)
        now = 14_000
        assertEquals(TimerState.RUNNING, board.state(id))
        now = 15_000
        assertEquals(TimerState.WARNING, board.state(id))
    }

    @Test
    fun pauseFreezesRemainingAndResumeContinues() {
        val id = board.start("sauce", 600)
        now = 100_000
        board.pause(id)
        now = 400_000
        assertEquals(500_000L, board.remainingMs(id))
        assertEquals(TimerState.PAUSED, board.state(id))
        board.resume(id)
        now = 500_000
        assertEquals(400_000L, board.remainingMs(id))
    }

    @Test
    fun pollReportsEachTimerOnceWhenItFires() {
        val a = board.start("a", 60)
        val b = board.start("b", 120)
        now = 59_999
        assertEquals(emptyList<Int>(), board.poll())
        now = 60_000
        assertEquals(listOf(a), board.poll())
        assertEquals(emptyList<Int>(), board.poll())
        board.silence(a) // a keeps ringing until silenced; this test is about b firing on its own
        now = 200_000
        assertEquals(listOf(b), board.poll())
    }

    @Test
    fun addTimeRearmsAFiredTimer() {
        val id = board.start("rice", 60)
        now = 60_000
        assertEquals(listOf(id), board.poll())
        board.addTime(id, 60)
        assertEquals(TimerState.RUNNING, board.state(id))
        now = 120_000
        assertEquals(listOf(id), board.poll())
    }

    @Test
    fun pausedTimerNeverFires() {
        val id = board.start("x", 60)
        board.pause(id)
        now = 1_000_000
        assertEquals(emptyList<Int>(), board.poll())
    }

    @Test
    fun timersKeepStartOrderSoCardsDoNotJumpAndCancelRemoves() {
        val long = board.start("long", 600)
        val short = board.start("short", 60)
        assertEquals(listOf(long, short), board.timers().map { it.id })
        board.cancel(short)
        assertEquals(listOf(long), board.timers().map { it.id })
        assertThrows(IllegalArgumentException::class.java) { board.state(short) }
    }

    @Test
    fun rejectsNonPositiveDurations() {
        assertThrows(IllegalArgumentException::class.java) { board.start("bad", 0) }
        val id = board.start("ok", 60)
        assertThrows(IllegalArgumentException::class.java) { board.addTime(id, -5) }
    }

    @Test
    fun progressShrinksFromOneToZero() {
        val id = board.start("rice", 100)
        assertEquals(1f, board.timers().single { it.id == id }.progress, 0.001f)
        now = 25_000
        assertEquals(0.75f, board.timers().single().progress, 0.001f)
        now = 200_000
        assertEquals(0f, board.timers().single().progress, 0.001f)
    }

    @Test
    fun pauseAtZeroDoesNotSwallowTheAlarm() {
        val id = board.start("x", 1)
        now = 1_000
        board.pause(id)
        assertEquals(listOf(id), board.poll())
        assertEquals(TimerState.DONE, board.state(id))
    }

    @Test
    fun aDoneTimerRingsAgainUntilSilenced() {
        val id = board.start("pasta", 60)
        now = 60_000
        assertEquals(listOf(id), board.poll())
        now = 60_000 + TimerBoard.RING_REPEAT_MS - 1
        assertEquals(emptyList<Int>(), board.poll())
        now = 60_000 + TimerBoard.RING_REPEAT_MS
        assertEquals(listOf(id), board.poll())
        assertEquals(true, board.timers().single().ringing)
        board.silence(id)
        now += 10 * TimerBoard.RING_REPEAT_MS
        assertEquals(emptyList<Int>(), board.poll())
        assertEquals(TimerState.DONE, board.state(id))
        assertEquals(false, board.timers().single().ringing)
    }

    @Test
    fun silencingARunningTimerDoesNotMuteItsAlarm() {
        val id = board.start("eggs", 60)
        board.silence(id)
        assertEquals(false, board.timers().single().ringing)
        now = 60_000
        assertEquals(listOf(id), board.poll())
    }

    @Test
    fun addTimeAfterSilenceRingsAgainAtTheNewEnd() {
        val id = board.start("rice", 60)
        now = 60_000
        board.poll()
        board.silence(id)
        board.addTime(id, 60)
        now = 120_000
        assertEquals(listOf(id), board.poll())
    }

    @Test
    fun tappingAnOrbPausesResumesAndSilences() {
        val id = board.start("pasta", 120)
        board.tap(id)
        assertEquals(TimerState.PAUSED, board.state(id))
        board.tap(id)
        assertEquals(TimerState.RUNNING, board.state(id))
        now = 120_000
        board.poll()
        board.tap(id)
        assertEquals(TimerState.DONE, board.state(id))
        assertEquals(false, board.timers().single().ringing)
    }

    @Test
    fun restartKeepsTheIdAndRunsTheFullLengthAgain() {
        val id = board.start("kettle", 60)
        now = 70_000
        board.poll()
        board.silence(id)
        board.restart(id)
        assertEquals(listOf(id), board.timers().map { it.id })
        assertEquals(TimerState.RUNNING, board.state(id))
        assertEquals(60_000L, board.remainingMs(id))
        now = 130_000
        assertEquals(listOf(id), board.poll())
    }

    @Test
    fun controlsOfARemovedTimerAreIgnoredInsteadOfCrashing() {
        val id = board.start("tea", 60)
        board.cancel(id)
        board.pause(id)
        board.resume(id)
        board.tap(id)
        board.addTime(id, 60)
        board.silence(id)
        board.restart(id)
        assertEquals(emptyList<TimerView>(), board.timers())
    }

    @Test
    fun addedTimeSinksInTheGlassFromTheFirstSecond() {
        val id = board.start("kettle", 30)
        now = 10_000
        board.addTime(id, 60)
        assertEquals("80 s left fill the glass", 1f, board.timers().single().progress, 0.001f)
        now = 30_000
        assertEquals("60 of 80 s", 0.75f, board.timers().single().progress, 0.001f)
        board.addTime(id, 10)
        assertEquals("70 of 80 s: the glass only rises", 0.875f, board.timers().single().progress, 0.001f)
    }

    @Test
    fun restartAfterAddedTimeRunsTheRecipesLength() {
        val id = board.start("kettle", 30)
        board.addTime(id, 60)
        now = 90_000
        board.restart(id)
        assertEquals(30_000L, board.remainingMs(id))
        assertEquals(1f, board.timers().single().progress, 0.001f)
    }

    @Test
    fun theLastTenSecondsBoil() {
        var now = 0L
        val board = TimerBoard { now }
        val id = board.start("garlic", 60)
        now = 49_000
        assertFalse(board.timers().single().boiling)
        now = 50_000
        assertTrue(board.timers().single().boiling)
        board.pause(id)
        assertFalse("a paused timer does not boil", board.timers().single().boiling)
        board.resume(id)
        now = 60_000
        assertFalse("a done timer steams instead", board.timers().single().boiling)
    }
}
