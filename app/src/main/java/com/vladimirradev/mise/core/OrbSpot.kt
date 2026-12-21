package com.vladimirradev.mise.core

/** Where a new orb window opens: [anchorOrb] is the index of an open orb, null means the recipe window. */
data class OrbSpot(val anchorOrb: Int?, val right: Boolean)

/** Orbs flank the recipe window, then grow outward, alternating right and left, so none opens far out of view. */
fun nextOrbSpot(openOrbs: Int) = OrbSpot(anchorOrb = if (openOrbs < 2) null else openOrbs - 2, right = openOrbs % 2 == 0)
