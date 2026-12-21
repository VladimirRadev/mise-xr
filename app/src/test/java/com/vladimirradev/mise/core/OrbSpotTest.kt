package com.vladimirradev.mise.core

import org.junit.Assert.assertEquals
import org.junit.Test

class OrbSpotTest {
    @Test
    fun orbsOpenBesideTheRecipeThenOutwardOnAlternatingSides() {
        assertEquals(OrbSpot(anchorTag = null, right = true), nextOrbSpot(emptyList()))
        assertEquals(OrbSpot(anchorTag = null, right = false), nextOrbSpot(listOf(orbTag(1))))
        assertEquals(OrbSpot(anchorTag = orbTag(1), right = true), nextOrbSpot(listOf(orbTag(1), orbTag(2))))
        assertEquals(OrbSpot(anchorTag = orbTag(2), right = false), nextOrbSpot(listOf(orbTag(1), orbTag(2), orbTag(3))))
    }

    @Test
    fun anchorFollowsTimerOrderNotWindowListOrder() {
        // The system lists windows newest first: the third orb must still sit beyond the first, not on the recipe.
        assertEquals(OrbSpot(anchorTag = orbTag(5), right = true), nextOrbSpot(listOf(orbTag(6), orbTag(5))))
        assertEquals(OrbSpot(anchorTag = orbTag(9), right = true), nextOrbSpot(listOf(orbTag(10), orbTag(9))))
    }
}
