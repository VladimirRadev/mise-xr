package com.vladimirradev.potlight.content

import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.base.SemanticLabelType
import com.pico.spatial.sense.plane.PlaneAnchor
import com.pico.spatial.sense.plane.PlaneOrientation
import com.pico.spatial.sense.plane.PlaneTrackingManager
import com.pico.spatial.sense.world.WorldTrackingManager
import com.pico.spatial.sense.world.WorldTrackingResult
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.attachmentPanelComponent
import com.pico.spatial.ui.foundation.gesture.SpatialDragValue
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.vladimirradev.potlight.core.Point
import com.vladimirradev.potlight.core.Surface
import com.vladimirradev.potlight.core.TimerState
import com.vladimirradev.potlight.core.TimerView
import com.vladimirradev.potlight.core.clockText
import com.vladimirradev.potlight.core.freeSpot
import com.vladimirradev.potlight.core.lookedAt
import com.vladimirradev.potlight.core.settle
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

const val ROOM_STAGE_ID = "potlight-room"
private const val ROOM_PERMISSION = "com.picovr.permission.SPATIAL_DATA"

/** What a timer can stand on; everything else flat, like the floor or a chair, is not a worktop. */
private val WORKTOPS = setOf(SemanticLabelType.TABLE, SemanticLabelType.CABINET, SemanticLabelType.UNKNOWN)

/** The cook's own room with one glass timer per pot: drag it to the pot, let go, and it stays there. */
@Composable
fun RoomStage() {
    KitchenTicker()
    val navigator = LocalSpatialNavigator.current
    val root = remember { Entity() }
    val glasses = remember { mutableMapOf<Int, GlassTimer>() }
    val ids by remember { derivedStateOf { Kitchen.timers.map { it.id } } }
    val head = remember { HMDTrackingProvider() }
    val room = rememberRoom(root)
    DisposableEffect(Unit) {
        head.start()
        onDispose {
            head.stop()
            root.destroy(true)
            Kitchen.places.clear()
        }
    }
    LifecycleStartEffect(Unit) {
        Kitchen.roomOpen = true
        onStopOrDispose { Kitchen.roomOpen = false }
    }
    // The last timer is gone: give the space back to the other apps, unless the cook starts the next one right away.
    LaunchedEffect(ids.isEmpty()) {
        if (ids.isEmpty()) {
            delay(2_000)
            navigator.closeStage()
        }
    }
    LaunchedEffect(Unit) {
        var frames = 0
        while (true) withFrameNanos { nanos ->
            // Until the first tracking data the provider answers with a head on the floor; wait, but not for ever.
            val pose = head.latestData?.hmdPose?.takeIf { it.position != Vector3(0f, 0f, 0f) }
            if (pose == null && frames++ < 90) return@withFrameNanos
            // Without tracking: the stage's own origin is right below the cook, who looks along -z.
            val eye = pose?.let { root.convertPositionFrom(it.position, null).toPoint() } ?: Point(0f, 1.5f, 0f)
            val ahead = pose?.let { root.convertRotationFrom(it.rotation, null).rotateVector(Vector3(0f, 0f, -1f)).toPoint() } ?: Point(0f, 0f, -1f)
            room.dropAnchors() // before a called timer gets its new place
            // A new timer opens on the worktop when there is one within reach.
            Kitchen.placeNewTimers { taken -> freeSpot(eye, ahead, taken, room.surfaces.values.toList()) }
            Kitchen.look(lookedAt(eye, ahead, Kitchen.places, Kitchen.lookedAt))
            for (t in Kitchen.timers) glasses[t.id]?.frame(t, Kitchen.places.getValue(t.id), eye, nanos / 1_000_000 % 3_600_000 / 1000f)
        }
    }

    val context = LocalContext.current
    val density = LocalDensity.current
    val metres = LocalPhysicalLengthConverter.current
    fun SpatialDragValue.moved() = with(density) {
        fun m(px: Float) = metres.dpToLength(px.toDp(), LengthUnit.Meters)
        Point(m(dragAmount.x), -m(dragAmount.y), m(dragAmount.z)) // the view's y points down
    }
    SpatialView(
        modifier = Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectSpatialTapGesture(context, TargetEntity.any()) { tap ->
                    glasses.idOf(tap.targetEntity)?.let {
                        glasses[it]?.touched()
                        Kitchen.change { Kitchen.board.tap(it) }
                    }
                }
            }
            .pointerInput(Unit) {
                detectSpatialDragGesture(
                    context,
                    TargetEntity.any(),
                    onDragStart = { _, drag -> room.held = glasses.idOf(drag.targetEntity) },
                    onDragEnd = { room.letGo() },
                    onDragCancel = { room.letGo() },
                ) { drag -> room.held?.let { id -> Kitchen.places[id]?.let { Kitchen.places[id] = it + drag.moved() } } }
            },
    ) { content, _ -> content.addEntity(root) }

    for (id in ids) key(id) {
        // As large as its content: the empty part of a wide panel would take the presses meant for the timer beside it.
        val label = attachmentPanelComponent(alignment = AttachmentPanelComponent.Alignment.BOTTOM_CENTER) { PicoTheme { TimerLabel(id) } }
        DisposableEffect(Unit) {
            val glass = GlassTimer()
            glass.label.components.set(label)
            root.addChild(glass.root)
            glasses[id] = glass
            Kitchen.chimes[id] = glass::chime
            onDispose {
                Kitchen.chimes.remove(id)
                glasses.remove(id)
                glass.release()
            }
        }
    }
}

private fun Map<Int, GlassTimer>.idOf(entity: Entity?) = entries.firstOrNull { it.value.ball == entity }?.key

private fun Vector3.toPoint() = Point(x, y, z)

private operator fun Point.plus(o: Point) = Point(x + o.x, y + o.y, z + o.z)

/** Name and time above the glass; the large controls open when the cook looks at the timer or when it rings. */
@Composable
private fun TimerLabel(id: Int) {
    val t = Kitchen.timers.firstOrNull { it.id == id } ?: return
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (t.ringing || Kitchen.lookedAt == id) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { TimerControls(t) }
        Column(
            Modifier.background(INK, RoundedCornerShape(28.dp)).padding(horizontal = 28.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (t.state == TimerState.PAUSED) "Ⅱ  ${t.label}" else t.label, fontSize = 32.sp, color = CREAM)
            Text(if (t.ringing) "Done!" else clockText(t.remainingMs), fontSize = 76.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
private fun TimerControls(t: TimerView) {
    val board = Kitchen.board
    if (t.ringing) return BigButton("Quiet", main = true) { Kitchen.change { board.silence(t.id) } }
    BigButton("+1 min") { Kitchen.change { board.addTime(t.id, 60) } }
    when (t.state) {
        TimerState.PAUSED -> BigButton("Go on") { Kitchen.change { board.resume(t.id) } }
        TimerState.DONE -> Unit
        else -> BigButton("Pause") { Kitchen.change { board.pause(t.id) } }
    }
    BigButton("Step") { Kitchen.showStepOf(t.id) }
    BigButton("✕", "Cancel ${t.label} timer") { Kitchen.change { board.cancel(t.id) } }
}

/** The room permission is asked for once per app run; after a no, timers stay where they are let go. */
private var asked = false

/** The surfaces and anchors of the cook's room; [ask]s for the room permission the first time a timer is let go. */
private class Room(private val scope: CoroutineScope, private val ask: () -> Unit) {
    var allowed by mutableStateOf(false)
    val surfaces = mutableMapOf<UUID, Surface>()
    private val anchors = mutableMapOf<Int, UUID>()

    /** Timers let go before the cook allowed the room data. */
    private val waiting = mutableSetOf<Int>()

    /** The timer in the cook's hand: no anchor moves it. */
    var held: Int? = null

    fun letGo() {
        val id = held ?: return
        held = null
        if (allowed) return rest(id)
        waiting += id
        if (!asked) ask()
        asked = true
    }

    /** Timer [id] sits down on the worktop below it; an anchor keeps it there when the headset corrects its own idea of the room. */
    private fun rest(id: Int) {
        val p = settle(Kitchen.places[id] ?: return, surfaces.values.toList())
        Kitchen.places[id] = p
        val old = anchors.remove(id)
        scope.launch {
            old?.let { WorldTrackingManager.removeAnchor(it) }
            val made = (WorldTrackingManager.createAnchor(vec(p), EulerAngles(0f, 0f, 0f), "timer-$id") as? WorldTrackingResult.Success)?.data?.anchorUUID
            Log.i("Potlight", "anchor for timer $id at $p: ${if (made != null) "set" else "refused, the timer stays by its position"}")
            // Moved, called back or cancelled in the meantime: this anchor would pull it back.
            val extra = if (made != null && Kitchen.places[id] == p) anchors.put(id, made) else made
            extra?.let { WorldTrackingManager.removeAnchor(it) }
        }
    }

    /** Deletes the anchors of timers that lost their place: called back to the cook, or cancelled. */
    fun dropAnchors() {
        for (id in anchors.keys.filter { it !in Kitchen.places }) anchors.remove(id)?.let {
            Log.i("Potlight", "timer $id left its anchor")
            scope.launch { WorldTrackingManager.removeAnchor(it) }
        }
    }

    /** The headset moved an anchor: its timer goes with it. */
    fun moved(anchor: UUID, to: Point) {
        val id = anchors.entries.firstOrNull { it.value == anchor }?.key ?: return
        if (id != held && id in Kitchen.places) Kitchen.places[id] = to
    }

    /** Once the room data is allowed: clears the anchors of earlier rooms, then the timers that waited sit down too. */
    suspend fun start() {
        (WorldTrackingManager.loadAnchor() as? WorldTrackingResult.Success)?.data?.forEach {
            if (it.anchorUUID !in anchors.values) WorldTrackingManager.removeAnchor(it.anchorUUID)
        }
        for (id in waiting) {
            // The worktops arrive one by one; a timer in the air over its pot has none to wait for.
            withTimeoutOrNull(3_000) { while (Kitchen.places[id].let { it != null && settle(it, surfaces.values.toList()) == it }) delay(100) }
            if (id != held) rest(id)
        }
        waiting.clear()
    }
}

@Composable
private fun rememberRoom(root: Entity): Room {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    lateinit var room: Room
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { room.allowed = it }
    room = remember {
        Room(scope) { launcher.launch(ROOM_PERMISSION) }
            .apply { allowed = ContextCompat.checkSelfPermission(context, ROOM_PERMISSION) == PackageManager.PERMISSION_GRANTED }
    }
    DisposableEffect(room.allowed) {
        if (!room.allowed) return@DisposableEffect onDispose { }
        val planes = PlaneTrackingManager.subscribeAnchorUpdate { update ->
            val surface = update.anchor.toSurface(root).takeIf { update.event != AnchorUpdate.Event.REMOVED }
            if (surface == null) room.surfaces.remove(update.anchor.anchorUUID) else room.surfaces[update.anchor.anchorUUID] = surface
        }
        val moved = WorldTrackingManager.subscribeAnchorUpdate { update ->
            if (update.event == AnchorUpdate.Event.UPDATED) room.moved(update.anchor.anchorUUID, root.convertPositionFrom(update.anchor.transform.position, null).toPoint())
        }
        PlaneTrackingManager.start()
        onDispose {
            PlaneTrackingManager.stop()
            planes.cancel()
            moved.cancel()
        }
    }
    LaunchedEffect(room.allowed) { if (room.allowed) room.start() }
    return room
}

/** The top of a table or worktop in the stage's coordinates; null for walls, floors and seats. */
private fun PlaneAnchor.toSurface(root: Entity): Surface? {
    if (planeOrientation != PlaneOrientation.HORIZONTAL_UPWARD || semantics !in WORKTOPS || vertices.size < 3) return null
    val turn = transform.quaternion
    val outline = vertices.map { root.convertPositionFrom(turn.rotateVector(it) + transform.position, null).toPoint() }
    return Surface(outline.map { it.y }.average().toFloat(), outline)
}
