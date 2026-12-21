package com.vladimirradev.mise.core

import org.junit.Assert.assertEquals
import org.junit.Test

class OrbSpotTest {
    @Test
    fun orbsOpenBesideTheRecipeThenOutwardOnAlternatingSides() {
        assertEquals(OrbSpot(anchorOrb = null, right = true), nextOrbSpot(openOrbs = 0))
        assertEquals(OrbSpot(anchorOrb = null, right = false), nextOrbSpot(openOrbs = 1))
        assertEquals(OrbSpot(anchorOrb = 0, right = true), nextOrbSpot(openOrbs = 2))
        assertEquals(OrbSpot(anchorOrb = 1, right = false), nextOrbSpot(openOrbs = 3))
        assertEquals(OrbSpot(anchorOrb = 2, right = true), nextOrbSpot(openOrbs = 4))
    }
}
