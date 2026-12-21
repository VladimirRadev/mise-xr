package com.vladimirradev.mise.core

/** Window tag of the orb that shows timer [timerId]. */
fun orbTag(timerId: Int) = "timer-$timerId"

/** Where a new orb window opens: beside the open orb tagged [anchorTag], or beside the recipe window when null. */
data class OrbSpot(val anchorTag: String?, val right: Boolean)

/**
 * Orbs flank the recipe window, then grow outward, alternating right and left, so none opens far out of view.
 * [openTags] are the open orb windows in any order (the system lists them newest first); timer ids give the age.
 * shortcut: after an orb is closed the alternation can stack two orbs on one side; the user drags it, fine for now.
 */
fun nextOrbSpot(openTags: List<String?>): OrbSpot {
    val byAge = openTags.sortedBy { it?.removePrefix("timer-")?.toIntOrNull() ?: 0 }
    return OrbSpot(anchorTag = byAge.getOrNull(byAge.size - 2), right = byAge.size % 2 == 0)
}
