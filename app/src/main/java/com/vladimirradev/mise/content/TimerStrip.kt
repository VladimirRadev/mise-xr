package com.vladimirradev.mise.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.vladimirradev.mise.core.TimerState
import com.vladimirradev.mise.core.clockText
import androidx.compose.ui.unit.dp

private val STATE_MARK = mapOf(
    TimerState.RUNNING to "●",
    TimerState.WARNING to "◐",
    TimerState.PAUSED to "Ⅱ",
    TimerState.DONE to "✓",
)

/** Every running timer at a glance in the recipe window; a tap brings its orb window back to the front. */
@Composable
fun TimerStrip() {
    val timers = Kitchen.timers
    if (timers.isEmpty()) return
    val navigator = LocalSpatialNavigator.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (t in timers) key(t.id) {
            Button(onClick = { openOrb(navigator, t.id) }) {
                val time = if (t.state == TimerState.DONE) "done" else clockText(t.remainingMs)
                Text("${STATE_MARK.getValue(t.state)} ${t.label}  $time", fontSize = 18.sp)
            }
        }
    }
}
