package com.vladimirradev.potlight

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.world.WorldTrackingManager
import com.pico.spatial.sense.world.WorldTrackingResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.containers.closeStage
import com.pico.spatial.ui.platform.containers.openStage
import com.vladimirradev.potlight.content.Kitchen
import com.vladimirradev.potlight.content.ROOM_STAGE_ID
import com.vladimirradev.potlight.core.distance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The room as the system opens and closes it. Everything runs on the main thread, like the app itself. */
@RunWith(AndroidJUnit4::class)
class RoomOnDeviceTest {
    private val device = InstrumentationRegistry.getInstrumentation()
    private val app = device.targetContext

    @Test
    fun everyOpeningOfTheRoomPlacesTheTimersAnew() = inTheApp {
        val ids = List(3) { start("timer $it", 40) }
        openRoom()
        assertSideBySide(ids)
        val old = WorldTrackingManager.createAnchor(Vector3(0f, 1f, -1f), EulerAngles(0f, 0f, 0f), "from an earlier room")
        assertTrue("$old", old is WorldTrackingResult.Success)
        assertEquals(1, anchorsOnDisk())

        closeStage()
        waitFor("the room closes") { !Kitchen.roomOpen && Kitchen.places.isEmpty() }
        openRoom()
        assertSideBySide(ids)
        waitFor("the anchors of the earlier room go") { anchorsOnDisk() == 0 }
    }

    @Test
    fun aTimerStartedRightAfterTheLastOneIsCancelledStaysInTheRoom() = inTheApp {
        val first = start("first", 40)
        openRoom()
        waitFor("a glass for the first timer") { first in Kitchen.chimes && first in Kitchen.places }
        Kitchen.change { Kitchen.board.cancel(first) }
        delay(500)
        val second = start("second", 40)
        delay(4_000)
        assertTrue("the room stays open", Kitchen.roomOpen)
        assertTrue("the second timer has its glass", second in Kitchen.chimes && second in Kitchen.places)
    }

    /** The SDK answers with an error, not with an empty list, when there is none. */
    private suspend fun anchorsOnDisk() = (WorldTrackingManager.loadAnchor() as? WorldTrackingResult.Success)?.data?.size ?: 0

    private fun inTheApp(steps: suspend () -> Unit) {
        device.uiAutomation.grantRuntimePermission(app.packageName, "com.picovr.permission.SPATIAL_DATA")
        app.startActivity(app.packageManager.getLaunchIntentForPackage(app.packageName)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        Thread.sleep(5000)
        runBlocking {
            withContext(Dispatchers.Main) {
                try {
                    steps()
                } finally {
                    Kitchen.change { Kitchen.timers.forEach { Kitchen.board.cancel(it.id) } }
                    waitFor("the empty room closes") { !Kitchen.roomOpen }
                }
            }
        }
    }

    private fun start(label: String, seconds: Int): Int {
        var id = 0
        Kitchen.change { id = Kitchen.board.start(label, seconds) }
        return id
    }

    private suspend fun openRoom() {
        app.openStage(ROOM_STAGE_ID, StageStyle.Mixed)
        waitFor("the room opens") { Kitchen.roomOpen }
    }

    private suspend fun assertSideBySide(ids: List<Int>) {
        waitFor("a place for every timer") { Kitchen.places.keys.containsAll(ids) }
        val places = ids.map { Kitchen.places.getValue(it) }
        for (a in places) assertEquals("$places overlap", 1, places.count { distance(a, it) <= 0.2f })
    }

    private suspend fun waitFor(what: String, condition: suspend () -> Boolean) =
        assertTrue(what, withTimeoutOrNull(10_000) { while (!condition()) delay(100); true } == true)
}
