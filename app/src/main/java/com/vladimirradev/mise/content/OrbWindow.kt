package com.vladimirradev.mise.content

import android.os.Bundle
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.PointLightComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.SpatialNavigator
import com.vladimirradev.mise.core.TimerState
import com.vladimirradev.mise.core.TimerView
import com.vladimirradev.mise.core.clockText
import com.vladimirradev.mise.core.orbTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val ORB_WINDOW_ID = "mise-orb"
const val ORB_TIMER_KEY = "timer"
private const val ORB_RADIUS_M = 0.06f

/** Opens (or brings back) the small volumetric window of one timer, so the cook can set it next to its pot. */
fun openOrb(navigator: SpatialNavigator, timerId: Int) =
    navigator.openWindowContainer(ORB_WINDOW_ID, orbTag(timerId), Bundle().apply { putInt(ORB_TIMER_KEY, timerId) })

/** One timer as a glowing orb: it shrinks as time runs out, pulses red when done and chimes from where it stands. */
@Composable
fun OrbWindow(timerId: Int) {
    KitchenTicker()
    val navigator = LocalSpatialNavigator.current
    val t = Kitchen.timers.firstOrNull { it.id == timerId }
    if (t == null) {
        // Dismissed here, on another window, or replaced by a restart of its step: the orb goes with it.
        LaunchedEffect(Unit) { navigator.closeWindowContainer() }
        return
    }
    val context = LocalContext.current
    val orb = remember { Orb() }
    DisposableEffect(timerId) {
        Kitchen.chimes[timerId] = orb::chime
        onDispose {
            Kitchen.chimes.remove(timerId)
            orb.release()
        }
    }
    val scale = if (t.ringing) ringPulse() else 0.4f + 0.6f * t.progress
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // The window has no glass card, so the orb floats free; only its label keeps a chip to stay readable.
        Column(
            Modifier.background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(t.label, fontSize = 26.sp)
            Text(if (t.ringing) "Done!" else clockText(t.remainingMs), fontSize = 48.sp, fontWeight = FontWeight.Bold)
        }
        SpatialView(
            modifier = Modifier.fillMaxWidth().height(180.dp).pointerInput(timerId) {
                detectSpatialTapGesture(context, TargetEntity.any()) { Kitchen.change { Kitchen.board.tap(timerId) } }
            },
            update = { _, _ -> orb.show(t.state, scale) },
        ) { content, _ ->
            content.addEntity(orb.entity)
            content.addEntity(orb.light)
            orb.sound = withContext(Dispatchers.IO) {
                runCatching { AudioResource.load("chime", "asset://audio/chime.wav", LoadType.FROM_ASSETS) }.getOrNull()
            }
        }
        Row(
            Modifier.background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(28.dp)).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OrbButtons(t)
        }
    }
}

@Composable
private fun OrbButtons(t: TimerView) {
    Button(onClick = { Kitchen.change { Kitchen.board.addTime(t.id, 60) } }) { Text("+1m", fontSize = 20.sp) }
    when {
        t.ringing -> Button(onClick = { Kitchen.change { Kitchen.board.silence(t.id) } }) { Text("Quiet", fontSize = 20.sp) }
        t.state == TimerState.PAUSED -> Button(onClick = { Kitchen.change { Kitchen.board.resume(t.id) } }) { Text("Go", fontSize = 20.sp) }
        t.state != TimerState.DONE -> Button(onClick = { Kitchen.change { Kitchen.board.pause(t.id) } }) { Text("Pause", fontSize = 20.sp) }
    }
    Button(onClick = { Kitchen.showStepOf(t.id) }) { Text("Step", fontSize = 20.sp) }
    Button(
        onClick = { Kitchen.change { Kitchen.board.cancel(t.id) } },
        modifier = Modifier.semantics { contentDescription = "Cancel ${t.label} timer" },
    ) { Text("X", fontSize = 20.sp) }
}

/** The ringing pulse; only composed while ringing, so a quiet orb runs no per-frame animation. */
@Composable
private fun ringPulse(): Float {
    val pulse by rememberInfiniteTransition(label = "ring")
        .animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "ring")
    return pulse
}

/** The orb entity: tappable, an audio source, and recoloured per timer state. */
private class Orb {
    val entity = Entity().apply {
        // An entity takes taps only with both components.
        components.set(InteractableComponent())
        components.set(
            CollisionComponent(
                collisionShape = listOf(ShapeResource.createSphere(ORB_RADIUS_M)),
                physicsMaterial = PhysicsMaterialResource(),
            )
        )
        components.set(ObjectAudioComponent())
    }
    var sound: AudioResource? = null
    private var playing: AudioPlayerController? = null

    // A key light above and in front, so the lit material shades the sphere instead of drawing a flat disc.
    val light = Entity().apply {
        components.set(PointLightComponent(Color4(1f, 1f, 1f, 1f), 300f, 1.6f))
        components.set(TransformComponent().apply { position = Vector3(-0.15f, 0.2f, 0.3f) })
    }

    // toGlobal(): swapped-out materials must outlive their last user, or switching back to them would crash.
    private val mesh = MeshResource.createSphere(ORB_RADIUS_M).also { it.toGlobal() }
    private val materials = mapOf(
        TimerState.RUNNING to Color4(0.05f, 0.55f, 0.2f, 1f),
        TimerState.WARNING to Color4(0.95f, 0.45f, 0f, 1f),
        TimerState.PAUSED to Color4(0.55f, 0.6f, 0.7f, 1f),
        TimerState.DONE to Color4(0.8f, 0.03f, 0.03f, 1f),
    ).mapValues { (_, c) ->
        // Lit and glossy so it reads as a ball, with a little self-glow in the state colour.
        PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
            setBaseColor(c)
            setMetallic(0f)
            setRoughness(0.3f)
            setEmissiveColor(Color4(c.red * 0.25f, c.green * 0.25f, c.blue * 0.25f, 1f))
            toGlobal()
        }
    }
    private var shown: TimerState? = null

    fun show(state: TimerState, scale: Float) {
        if (shown != state) {
            entity.components.set(ModelComponent(mesh, materials.getValue(state)))
            shown = state
        }
        entity.components.set(TransformComponent().apply { scaleVector = Vector3(scale, scale, scale) })
    }

    /** Plays the chime from the orb itself, so the sound comes from the pot it stands next to. */
    fun chime() {
        // Each play returns a controller that must be closed; a failed load returns an invalid resource, not null.
        playing?.close()
        playing = sound?.takeIf { it.valid }?.let { entity.playAudio(it) }?.takeIf { it.valid }
        if (playing == null) Kitchen.beep()
    }

    fun release() {
        playing?.close()
        sound?.takeIf { it.valid }?.close()
        entity.destroy()
        light.destroy()
        mesh.close()
        materials.values.forEach { it.close() }
    }
}
