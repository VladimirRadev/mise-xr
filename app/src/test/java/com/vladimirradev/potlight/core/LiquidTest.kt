package com.vladimirradev.potlight.core

import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidTest {
    @Test
    fun theLiquidStandsAsHighAsTheTimeLeft() {
        for (level in listOf(0.05f, 0.25f, 0.5f, 0.9f, 1f)) {
            val top = liquid(1f, level).points.maxOf { it.y }
            assertEquals(-1f + 2f * level, top, 0.02f)
        }
    }

    @Test
    fun theLiquidStaysInsideTheGlass() {
        val mesh = liquid(0.05f, 0.7f)
        assertTrue(mesh.points.all { sqrt(it.x * it.x + it.y * it.y + it.z * it.z) <= 0.05f + 1e-5f })
        assertEquals(mesh.points.size, mesh.normals.size)
        assertTrue(mesh.triangles.all { it in mesh.points.indices } && mesh.triangles.size % 3 == 0)
    }

    @Test
    fun everyTriangleFacesOutward() {
        val mesh = liquid(1f, 0.6f)
        mesh.triangles.chunked(3).forEach { (i, j, k) ->
            val (a, b, c) = Triple(mesh.points[i], mesh.points[j], mesh.points[k])
            val u = Point(b.x - a.x, b.y - a.y, b.z - a.z)
            val v = Point(c.x - a.x, c.y - a.y, c.z - a.z)
            val n = Point(u.y * v.z - u.z * v.y, u.z * v.x - u.x * v.z, u.x * v.y - u.y * v.x)
            val m = mesh.normals[i]
            assertTrue(n.x * m.x + n.y * m.y + n.z * m.z >= -1e-6f)
        }
    }

    @Test
    fun anEmptyGlassStillGivesAValidMesh() {
        assertTrue(liquid(1f, 0f).triangles.isNotEmpty())
    }
}
