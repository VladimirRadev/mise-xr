package com.vladimirradev.potlight.content

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.SpatialNavigator
import com.pico.spatial.ui.platform.containers.StageStyle
import com.vladimirradev.potlight.core.CookSession
import com.vladimirradev.potlight.core.Point
import com.vladimirradev.potlight.core.Recipe
import com.vladimirradev.potlight.core.RecipeParser
import com.vladimirradev.potlight.core.TimerBoard
import com.vladimirradev.potlight.core.TimerView
import kotlinx.coroutines.delay

/** App-wide kitchen state shared by the recipe window and the timers in the room. */
object Kitchen {
    val board = TimerBoard { SystemClock.elapsedRealtime() }
    var recipes by mutableStateOf<List<Recipe>>(emptyList())
        private set
    var session by mutableStateOf<CookSession?>(null)
        private set
    var timers by mutableStateOf<List<TimerView>>(emptyList())
        private set
    /** Bumped after every change to [session]; composables read it so they recompose. */
    var version by mutableIntStateOf(0)
        private set

    // Re-picking a recipe resumes its session, so a running step timer is never started twice.
    private val sessions = mutableMapOf<Recipe, CookSession>()

    // ToneGenerator throws when the audio system refuses it; a missing beep must not crash the ticker.
    private val alarm by lazy { runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 90) }.getOrNull() }

    /** Where each timer stands in the open room. Every opening has its own origin, so a closed room leaves no places behind. */
    val places = mutableStateMapOf<Int, Point>()

    /** The room is in sight; false also while the home screen hides it. */
    var roomOpen = false
        set(open) {
            field = open
            if (open) roomRefused = false // a second tap can be refused while the first one opens the room
        }

    /** The system did not open the room: the timers run on in the recipe window. */
    var roomRefused by mutableStateOf(false)
        private set

    /** The timer the cook looks at: its controls are open. */
    var lookedAt by mutableStateOf<Int?>(null)
        private set

    fun look(id: Int?) {
        if (id != lookedAt) lookedAt = id
    }

    fun placeNewTimers(freeSpot: (Collection<Point>) -> Point) {
        for (t in timers) if (t.id !in places) places[t.id] = freeSpot(places.values)
    }

    /** Shows timer [id] in the room; one that already stands somewhere comes back in front of the cook. */
    suspend fun bringTimer(navigator: SpatialNavigator, id: Int) {
        places.remove(id)
        if (!roomOpen) roomRefused = navigator.openStage(ROOM_STAGE_ID, StageStyle.Mixed) != OpenStageResult.Allowed && !roomOpen
    }

    /** Chime of each timer in the room; it plays from the glass, where the pot is. */
    val chimes = mutableMapOf<Int, () -> Unit>()

    fun beep() {
        alarm?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500)
    }

    fun loadRecipes(context: Context) {
        if (recipes.isNotEmpty()) return
        val assets = context.assets
        recipes = assets.list("recipes").orEmpty().sorted()
            .map { name -> assets.open("recipes/$name").bufferedReader().use { RecipeParser.parse(it.readText()) } }
    }

    fun cook(recipe: Recipe?) {
        session = recipe?.let { sessions.getOrPut(it) { CookSession(it, board) } }
        changed()
    }

    fun change(action: () -> Unit) {
        action()
        changed()
    }

    /** Jumps the recipe window to the step that started this timer, switching recipe if needed. */
    fun showStepOf(timerId: Int) = change {
        sessions.values.firstOrNull { it.showStepOf(timerId) }?.let { session = it }
    }

    private var lastTick = 0L

    /**
     * Refreshes the timer list and rings every timer that is due: from its glass, or as a system beep while the room is out of sight.
     * Every open window ticks; ticks closer than [TICK_MS] are skipped unless [force]d, so N windows cost one refresh.
     */
    fun tick(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastTick < TICK_MS) return
        lastTick = now
        val (inSight, outOfSight) = board.poll().partition { roomOpen && it in chimes }
        inSight.forEach { chimes.getValue(it)() }
        if (outOfSight.isNotEmpty()) beep()
        timers = board.timers()
        places.keys.retainAll(timers.mapTo(mutableSetOf()) { it.id })
    }

    private fun changed() {
        version++
        tick(force = true)
    }

    private const val TICK_MS = 200L
}

/** Ticks the shared kitchen clock four times a second while the calling window is shown. */
@Composable
fun KitchenTicker() {
    LaunchedEffect(Unit) {
        while (true) {
            Kitchen.tick()
            delay(250)
        }
    }
}
