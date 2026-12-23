package com.vladimirradev.potlight.core

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomTest {
    // A worktop 0.9 m high, from x = -1 to 1 and z = -1.4 to -0.8 (the cook stands at the origin and looks along -z).
    private val worktop = Surface(0.9f, listOf(Point(-1f, 0.9f, -0.8f), Point(1f, 0.9f, -0.8f), Point(1f, 0.9f, -1.4f), Point(-1f, 0.9f, -1.4f)))
    private val eye = Point(0f, 1.6f, 0f)
    private val ahead = Point(0f, 0f, -1f)

    @Test
    fun aTimerLetGoJustAboveTheWorktopSitsDownOnIt() {
        assertEquals(Point(0.3f, 0.9f, -1f), settle(Point(0.3f, 1.05f, -1f), listOf(worktop)))
        // Pushed a little into the worktop: it comes back up.
        assertEquals(Point(0.3f, 0.9f, -1f), settle(Point(0.3f, 0.8f, -1f), listOf(worktop)))
    }

    @Test
    fun aTimerLetGoHighOverAPotStaysInTheAir() {
        val overPot = Point(0.3f, 1.3f, -1f)
        assertEquals(overPot, settle(overPot, listOf(worktop)))
    }

    @Test
    fun aTimerLetGoJustPastTheEdgeMovesOntoTheWorktop() {
        val p = settle(Point(1.1f, 1f, -1f), listOf(worktop))
        assertEquals(Point(1f, 0.9f, -1f), p)
    }

    @Test
    fun aTimerFarFromEverySurfaceStaysWhereItIs() {
        val p = Point(2f, 1f, -1f)
        assertEquals(p, settle(p, listOf(worktop)))
        assertEquals(p, settle(p, emptyList()))
    }

    @Test
    fun theNearestOfTwoSurfacesWins() {
        val table = Surface(0.75f, worktop.outline.map { it.copy(y = 0.75f) })
        assertEquals(0.9f, settle(Point(0f, 1f, -1f), listOf(table, worktop)).y)
        assertEquals(0.75f, settle(Point(0f, 0.78f, -1f), listOf(table, worktop)).y)
    }

    @Test
    fun newTimersOpenInARowBelowTheRecipeAndSkipTakenPlaces() {
        val first = freeSpot(eye, ahead, emptyList())
        assertEquals(0f, first.x, 1e-4f)
        assertTrue("in front of the cook and below the eyes", first.z < -0.5f && first.y < 1.4f)
        val taken = mutableListOf(first)
        repeat(4) { taken += freeSpot(eye, ahead, taken) }
        for (a in taken) for (b in taken) if (a !== b) assertTrue("$a and $b overlap", distance(a, b) > 0.2f)
        assertTrue("first to the right, then to the left", taken[1].x > 0 && taken[2].x < 0)
    }

    @Test
    fun newTimersOnAWorktopFarBelowTheRowStandSideBySide() {
        val desk = Surface(0.75f, worktop.outline.map { it.copy(y = 0.75f) })
        // Standing at a worktop 0.2 m below the row; sitting at a desk 0.3 m above it.
        for ((height, surface) in listOf(1.80f to worktop, 1.15f to desk)) {
            val taken = mutableListOf<Point>()
            repeat(3) { taken += freeSpot(Point(0f, height, 0f), ahead, taken, listOf(surface)) }
            for (p in taken) assertEquals("on the surface", surface.y, p.y)
            for (a in taken) for (b in taken) if (a !== b) assertTrue("eyes at $height: $a and $b overlap", distance(a, b) > 0.2f)
        }
    }

    @Test
    fun aNewTimerOnTheWorktopDoesNotOpenUnderOneInTheAir() {
        val tall = Point(0f, 1.82f, 0f)
        val inTheAir = freeSpot(tall, ahead, emptyList())
        val onTheWorktop = freeSpot(tall, ahead, listOf(inTheAir), listOf(worktop))
        assertTrue("$onTheWorktop is under $inTheAir", abs(onTheWorktop.x - inTheAir.x) > 0.2f)
    }

    @Test
    fun theRowFollowsWhereTheCookLooks() {
        val p = freeSpot(eye, Point(1f, -0.9f, 0f), emptyList())
        assertTrue(p.x > 0.5f)
        assertEquals(0f, p.z, 1e-4f)
    }

    @Test
    fun theTimerNearestToTheLookIsTheOneLookedAt() {
        val timers = mapOf(1 to Point(-0.5f, 1.3f, -1f), 2 to Point(0f, 1.3f, -1f), 3 to Point(0.5f, 1.3f, -1f))
        assertEquals(1, lookedAt(eye, Point(-0.5f, -0.3f, -1f), timers, null))
        assertEquals(3, lookedAt(eye, Point(0.45f, -0.3f, -1f), timers, null))
        assertNull(lookedAt(eye, Point(0f, 1f, 0f), timers, null))
        assertNull(lookedAt(eye, ahead, emptyMap(), null))
    }

    @Test
    fun theLookedAtTimerKeepsItsControlsThroughSmallHeadMovements() {
        // Standing 0.2 m below the eyes, so that the look goes to the top of the glass.
        val timers = mapOf(1 to Point(-0.2f, 1.4f, -1f), 2 to Point(0.2f, 1.4f, -1f))
        val slightlyRight = Point(0.02f, 0f, -1f)
        assertEquals(2, lookedAt(eye, slightlyRight, timers, null))
        assertEquals(1, lookedAt(eye, slightlyRight, timers, 1))
    }

    @Test
    fun theControlsStayOpenWhenTheCookFacesThem() {
        // The buttons hang about 0.37 m above the foot of the glass; the second timer stands closer, so the angle to them is wider.
        for (foot in listOf(freeSpot(eye, ahead, emptyList()), Point(0f, 1f, -0.55f))) for (up in listOf(0f, 0.2f, 0.37f)) {
            val look = Point(foot.x - eye.x, foot.y + up - eye.y, foot.z - eye.z)
            assertEquals("$up m above $foot", 1, lookedAt(eye, look, mapOf(1 to foot), null))
        }
        assertNull("the recipe straight ahead opens no controls", lookedAt(eye, ahead, mapOf(1 to freeSpot(eye, ahead, emptyList())), 1))
    }

    @Test
    fun timersFaceTheCook() {
        assertEquals(0f, yawTo(Point(0f, 1f, -1f), eye), 1e-4f)
        assertEquals(45f, yawTo(Point(-1f, 1f, -1f), eye), 1e-3f)
    }
}
