package com.vladimirradev.potlight

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vladimirradev.potlight.content.GlassTimer
import org.junit.Test
import org.junit.runner.RunWith

/** The SDK releases a sound with the last entity that played it, unless the app keeps it; the next play then throws. */
@RunWith(AndroidJUnit4::class)
class ChimeOnDeviceTest {
    @Test
    fun aTimerStillChimesAfterAnEarlierOneIsGone() {
        val device = InstrumentationRegistry.getInstrumentation()
        val app = device.targetContext
        // The open window starts the spatial runtime.
        app.startActivity(app.packageManager.getLaunchIntentForPackage(app.packageName)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        Thread.sleep(5000)
        var failure: Throwable? = null
        repeat(2) {
            // Caught on the main thread: thrown there, it would kill the test run instead of failing the test.
            device.runOnMainSync { runCatching { GlassTimer(labelHeight = 0.1f).run { root.enabled = true; chime(); release() } }.onFailure { failure = it } }
            Thread.sleep(1000) // the SDK releases on a later frame
        }
        failure?.let { throw it }
    }
}
