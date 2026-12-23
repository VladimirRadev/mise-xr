package com.vladimirradev.potlight.core

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

/** Triangles with one normal per point, ready for the renderer. */
class Shape(val points: List<Point>, val normals: List<Point>, val triangles: List<Int>)

private const val AROUND = 32
private const val RINGS = 12

/**
 * The liquid in a glass ball of [radius]: a ball cut flat at [level] (1 = full, 0 = empty) of its height.
 * The height, not the volume, follows the time left, so a glance at the marks on the glass reads as "half gone".
 */
fun liquid(radius: Float, level: Float): Shape {
    // Never quite flat: an empty mesh is not valid.
    val top = -1f + 2f * level.coerceIn(0.01f, 1f)
    val end = acos(top)
    val points = mutableListOf<Point>()
    val normals = mutableListOf<Point>()
    for (ring in 0..RINGS) for (i in 0 until AROUND) {
        val polar = PI.toFloat() + (end - PI.toFloat()) * ring / RINGS
        val turn = 2 * PI.toFloat() * i / AROUND
        val n = Point(sin(polar) * cos(turn), cos(polar), sin(polar) * sin(turn))
        normals += n
        points += Point(n.x * radius, n.y * radius, n.z * radius)
    }
    val triangles = mutableListOf<Int>()
    for (ring in 0 until RINGS) for (i in 0 until AROUND) {
        val a = ring * AROUND + i
        val b = ring * AROUND + (i + 1) % AROUND
        triangles += listOf(a, a + AROUND, b, b, a + AROUND, b + AROUND)
    }
    // The surface: its own points, because its normal is straight up.
    val rim = points.takeLast(AROUND)
    val first = points.size
    points += rim
    points += Point(0f, top * radius, 0f)
    repeat(AROUND + 1) { normals += Point(0f, 1f, 0f) }
    for (i in 0 until AROUND) triangles += listOf(first + i, first + AROUND, first + (i + 1) % AROUND)
    return Shape(points, normals, triangles)
}
