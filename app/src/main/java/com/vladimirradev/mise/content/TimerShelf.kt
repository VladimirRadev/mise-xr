package com.vladimirradev.mise.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.vladimirradev.mise.core.TimerState
import com.vladimirradev.mise.core.TimerView
import com.vladimirradev.mise.core.clockText

private const val MAX_ORBS = 5
private const val ORB_RADIUS_M = 0.045f
private const val ORB_SPACING_M = 0.11f

/** Volumetric timer shelf: one glowing orb per running timer; it shrinks as time runs out and turns red when done. */
@Composable
fun TimerShelf() {
    KitchenTicker()
    val timers = Kitchen.timers.take(MAX_ORBS)
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Timers", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        if (timers.isEmpty()) Text("Start a timer from a recipe step.", fontSize = 18.sp)
        TimerOrbs()
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (t in timers) key(t.id) { TimerCard(t) }
        }
    }
}

@Composable
private fun TimerOrbs() {
    val orbs = remember { OrbSet() }
    DisposableEffect(orbs) { onDispose { orbs.release() } }
    SpatialView(
        modifier = Modifier.fillMaxWidth().height(160.dp),
        update = { _, _ -> orbs.show(Kitchen.timers.take(MAX_ORBS)) },
    ) { content, _ -> content.addEntity(orbs.root) }
}

/** Keeps one sphere entity per timer slot and recolours/rescales it from the timer state. */
private class OrbSet {
    val root = Entity()
    // toGlobal(): swapped-out materials must outlive their last user, or switching back to them would crash.
    private val mesh = MeshResource.createSphere(ORB_RADIUS_M).also { it.toGlobal() }
    private val materials = mapOf(
        TimerState.RUNNING to Color4(0.25f, 0.8f, 0.45f, 1f),
        TimerState.WARNING to Color4(1f, 0.7f, 0.15f, 1f),
        TimerState.PAUSED to Color4(0.55f, 0.6f, 0.7f, 1f),
        TimerState.DONE to Color4(0.95f, 0.2f, 0.2f, 1f),
    ).mapValues { (_, color) -> UnlitMaterial.create(BlendingMode.OPAQUE).apply { setBaseColor(color); toGlobal() } }
    private val slots = List(MAX_ORBS) { Entity().also { root.addChild(it) } }
    private val slotState = arrayOfNulls<TimerState>(MAX_ORBS)

    fun release() {
        root.destroy()
        mesh.close()
        materials.values.forEach { it.close() }
    }

    fun show(timers: List<TimerView>) {
        slots.forEachIndexed { i, slot ->
            val t = timers.getOrNull(i)
            slot.enabled = t != null
            if (t == null) return@forEachIndexed
            if (slotState[i] != t.state) {
                slot.components.set(ModelComponent(mesh, materials.getValue(t.state)))
                slotState[i] = t.state
            }
            // Done timers stay full size so the red orb is easy to spot across the kitchen.
            val s = if (t.state == TimerState.DONE) 1f else 0.35f + 0.65f * t.progress
            val x = (i - (timers.size - 1) / 2f) * ORB_SPACING_M
            slot.components.set(TransformComponent().apply {
                position = Vector3(x, 0f, 0f)
                scaleVector = Vector3(s, s, s)
            })
        }
    }
}

@Composable
private fun TimerCard(t: TimerView) {
    Column(Modifier.width(170.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(t.label, fontSize = 18.sp)
        Text(clockText(t.remainingMs), fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = { Kitchen.change { Kitchen.board.addTime(t.id, 60) } }) { Text("+1m") }
            when (t.state) {
                TimerState.PAUSED -> Button(onClick = { Kitchen.change { Kitchen.board.resume(t.id) } }) { Text("Go") }
                TimerState.DONE -> {}
                else -> Button(onClick = { Kitchen.change { Kitchen.board.pause(t.id) } }) { Text("Pause") }
            }
            Button(onClick = { Kitchen.change { Kitchen.board.cancel(t.id) } }) { Text("X") }
        }
    }
}
