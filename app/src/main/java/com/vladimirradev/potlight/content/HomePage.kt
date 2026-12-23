package com.vladimirradev.potlight.content

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Checkbox
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.vladimirradev.potlight.core.CookSession
import com.vladimirradev.potlight.core.TimerState
import com.vladimirradev.potlight.core.clockText
import kotlinx.coroutines.launch

/** The recipe window: pick a recipe, then cook it one big step at a time. */
@Composable
fun HomePage() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Kitchen.loadRecipes(context) }
    KitchenTicker()
    Kitchen.version // recompose when a session starts or ends
    val session = Kitchen.session
    Column(Modifier.fillMaxSize().background(INK).padding(40.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (session == null) RecipeLibrary() else CookView(session)
    }
}

@Composable
private fun RecipeLibrary() {
    Text("Potlight", fontSize = 60.sp, fontWeight = FontWeight.Bold, color = FLAME)
    Text("Every pot gets its own timer. You hear which one is ready.", fontSize = 30.sp, color = CREAM)
    TimerStrip()
    // Scrolls, because rows of timers above push the last recipes out of the window.
    FlowRow(Modifier.verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Kitchen.recipes.forEachIndexed { i, recipe ->
            val timed = recipe.steps.count { it.timer != null }
            BigButton("${recipe.title}  ·  $timed timers", main = i == 0) { Kitchen.cook(recipe) }
        }
    }
}

@Composable
private fun ColumnScope.CookView(session: CookSession) {
    // Read here and in each part below: the session object never changes, so strong skipping would skip them.
    Kitchen.version
    val recipe = session.recipe
    Text("${recipe.title}  ·  step ${session.index + 1} of ${recipe.steps.size}", fontSize = 28.sp, color = FLAME)
    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Text(session.step.text, fontSize = 44.sp, lineHeight = 54.sp, fontWeight = FontWeight.Medium, color = CREAM)
            StartButton(session)
        }
        // The list is for before the heat goes on; after the first step the whole card belongs to the step.
        if (session.index == 0) Ingredients(session)
    }
    TimerStrip()
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        BigButton("Back", enabled = session.index > 0) { Kitchen.change { session.back() } }
        BigButton("Next", enabled = !session.isLastStep) { Kitchen.change { session.next() } }
        Spacer(Modifier.weight(1f))
        BigButton("Recipes") { Kitchen.cook(null) }
    }
}

@Composable
private fun StartButton(session: CookSession) {
    Kitchen.version
    val spec = session.step.timer ?: return
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    val live = session.stepTimer()?.let { id -> Kitchen.timers.firstOrNull { it.id == id } }
    val text = when {
        live == null -> "Start ${clockText(spec.seconds * 1000L)}  ${spec.label}"
        live.state == TimerState.DONE -> "${spec.label} is done: start again"
        else -> "${spec.label}  ${clockText(live.remainingMs)}: bring it here"
    }
    BigButton(text, main = live == null) {
        var id: Int? = null
        Kitchen.change { id = session.startStepTimer() }
        // A finished timer that starts again stays at its pot while the room is open; any other one opens in front of the cook.
        id?.let { if (live?.state != TimerState.DONE || !Kitchen.roomOpen) scope.launch { Kitchen.bringTimer(navigator, it) } }
    }
}

@Composable
private fun Ingredients(session: CookSession) {
    Kitchen.version
    val items = session.recipe.ingredients
    Column(Modifier.width(360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Get ready  ${items.indices.count { session.isReady(it) }}/${items.size}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = CREAM)
        items.forEachIndexed { i, item ->
            // The whole row toggles: a bigger target for a hand ray, and one accessible node named by the item.
            Row(
                Modifier.heightIn(min = 52.dp).toggleable(value = session.isReady(i), role = Role.Checkbox) { Kitchen.change { session.toggleIngredient(i) } },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(checked = session.isReady(i), onCheckedChange = null)
                Text(item, fontSize = 24.sp, color = CREAM)
            }
        }
    }
}
