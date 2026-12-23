package com.vladimirradev.potlight.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.vladimirradev.potlight.core.TimerState
import com.vladimirradev.potlight.core.clockText
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val STATE_MARK = mapOf(
    TimerState.RUNNING to "●",
    TimerState.WARNING to "◐",
    TimerState.PAUSED to "Ⅱ",
    TimerState.DONE to "✓",
)

/** Every running timer at a glance in the recipe window; a tap quiets it and brings it back in front of the cook. */
@Composable
fun TimerStrip() {
    val timers = Kitchen.timers
    if (timers.isEmpty()) return
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (t in timers) key(t.id) {
            val time = if (t.state == TimerState.DONE) "done" else clockText(t.remainingMs)
            // The mark is a symbol; screen readers get the state as a word.
            BigButton("${STATE_MARK.getValue(t.state)} ${t.label}  $time", "${t.label}, ${t.state.name.lowercase()}, $time") {
                Kitchen.change { Kitchen.board.silence(t.id) }
                scope.launch { Kitchen.bringTimer(navigator, t.id) }
            }
        }
    }
    if (Kitchen.roomRefused) Text("The room did not open. Your timers run on here.", fontSize = 24.sp, color = CREAM)
}
