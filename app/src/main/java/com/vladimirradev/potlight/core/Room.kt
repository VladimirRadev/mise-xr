package com.vladimirradev.potlight.core

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** A place in the room in metres: x to the right, y up from the floor, z towards the cook. */
data class Point(val x: Float, val y: Float, val z: Float)

/** A worktop or table top the headset found: its height and its outline seen from above. */
data class Surface(val y: Float, val outline: List<Point>)

fun distance(a: Point, b: Point): Float {
    val (x, y, z) = Point(a.x - b.x, a.y - b.y, a.z - b.z)
    return sqrt(x * x + y * y + z * z)
}

/** How far a timer may fall, rise or slide when it is let go; a timer held higher, over a pot, stays in the air. */
private const val SETTLE_DROP_M = 0.25f
private const val SETTLE_RISE_M = 0.35f // a timer that opens for a seated cook is under the desk top
private const val SETTLE_SLIDE_M = 0.2f

/** Where a timer let go at [p] (the bottom of its glass) comes to rest: on the nearest of [surfaces] in reach, else [p]. */
fun settle(p: Point, surfaces: List<Surface>): Point =
    surfaces.map { nearestOn(it, p) }
        .filter { it.y - p.y in -SETTLE_DROP_M..SETTLE_RISE_M && distance(it, p.copy(y = it.y)) <= SETTLE_SLIDE_M }
        .minByOrNull { distance(it, p) } ?: p

private fun nearestOn(s: Surface, p: Point): Point {
    var inside = false
    var best = Point(p.x, s.y, p.z)
    var bestD = Float.MAX_VALUE
    for (i in s.outline.indices) {
        val a = s.outline[i]
        val b = s.outline[(i + 1) % s.outline.size]
        // Even-odd rule: count the edges crossed by a ray from p.
        if ((a.z > p.z) != (b.z > p.z) && p.x < a.x + (b.x - a.x) * (p.z - a.z) / (b.z - a.z)) inside = !inside
        val (dx, dz) = (b.x - a.x) to (b.z - a.z)
        val len = dx * dx + dz * dz
        val t = if (len == 0f) 0f else (((p.x - a.x) * dx + (p.z - a.z) * dz) / len).coerceIn(0f, 1f)
        val q = Point(a.x + t * dx, s.y, a.z + t * dz)
        distance(q, p).let { if (it < bestD) { bestD = it; best = q } }
    }
    return if (inside) Point(p.x, s.y, p.z) else best
}

/** New timers open within reach in a row under the recipe window: ahead, then right, left and outward, each on its worktop. */
fun freeSpot(eye: Point, forward: Point, taken: Collection<Point>, surfaces: List<Surface> = emptyList()): Point {
    val ahead = atan2(forward.x, -forward.z)
    val row = listOf(0, 20, -20, 40, -40, 60, -60).map { deg ->
        val a = ahead + deg * PI.toFloat() / 180
        settle(Point(eye.x + ROW_DISTANCE_M * sin(a), eye.y - ROW_DROP_M, eye.z - ROW_DISTANCE_M * cos(a)), surfaces)
    }
    // Seen from above: a timer in the air above a spot takes it too.
    return row.firstOrNull { spot -> taken.all { distance(it.copy(y = spot.y), spot) > 0.2f } } ?: row.first()
}

private const val ROW_DISTANCE_M = 0.85f
private const val ROW_DROP_M = 0.70f // any higher, and the recipe window covers the buttons above the glass and takes their presses

/**
 * The timer the cook looks at, by the angle between the head's [forward] and the top of each timer, halfway between its foot
 * and its buttons; null when none is near.
 * [current] keeps its place until another one is clearly nearer, so the controls do not flicker between two pots.
 */
fun lookedAt(eye: Point, forward: Point, timers: Map<Int, Point>, current: Int?): Int? =
    timers.mapValues { (id, p) ->
        angleDeg(forward, Point(p.x - eye.x, p.y + LOOK_ABOVE_FOOT_M - eye.y, p.z - eye.z)) - if (id == current) 4f else 0f
    }.minByOrNull { it.value }?.takeIf { it.value <= LOOK_DEG }?.key

private const val LOOK_DEG = 14f
private const val LOOK_ABOVE_FOOT_M = 0.2f

private fun angleDeg(a: Point, b: Point): Float {
    val o = Point(0f, 0f, 0f)
    val dot = (a.x * b.x + a.y * b.y + a.z * b.z) / (distance(a, o) * distance(b, o))
    return acos(dot.coerceIn(-1f, 1f)) * 180 / PI.toFloat()
}

/** Turn around the vertical axis, in degrees, that makes a timer at [p] face the cook's [eye]. */
fun yawTo(p: Point, eye: Point): Float = atan2(eye.x - p.x, eye.z - p.z) * 180 / PI.toFloat()
