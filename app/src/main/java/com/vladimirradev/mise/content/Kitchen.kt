package com.vladimirradev.mise.content

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vladimirradev.mise.core.CookSession
import com.vladimirradev.mise.core.Recipe
import com.vladimirradev.mise.core.RecipeParser
import com.vladimirradev.mise.core.TimerBoard
import com.vladimirradev.mise.core.TimerView
import kotlinx.coroutines.delay

const val TIMER_SHELF_ID = "mise-timer-shelf"

/** App-wide kitchen state shared by the recipe window and the volumetric timer shelf. */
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

    /** Refreshes the timer list and rings when one or more timers reached zero since the last tick. */
    fun tick() {
        if (board.poll().isNotEmpty()) alarm?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500)
        timers = board.timers()
    }

    private fun changed() {
        version++
        tick()
    }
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
