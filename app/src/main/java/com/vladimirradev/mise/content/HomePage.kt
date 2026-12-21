package com.vladimirradev.mise.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Checkbox
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.vladimirradev.mise.core.CookSession
import com.vladimirradev.mise.core.TimerState
import com.vladimirradev.mise.core.clockText

/** The planar recipe window: pick a recipe, then cook it step by step. */
@Composable
fun HomePage() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Kitchen.loadRecipes(context) }
    KitchenTicker()
    Kitchen.version // recompose when a session starts or ends
    val session = Kitchen.session
    if (session == null) RecipeLibrary() else CookView(session)
}

@Composable
private fun RecipeLibrary() {
    Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Potlight", fontSize = 40.sp, fontWeight = FontWeight.Bold)
        Text("Pick a recipe. Every timer becomes a glowing orb you set next to its pot.", fontSize = 20.sp)
        for (recipe in Kitchen.recipes) {
            val timed = recipe.steps.count { it.timer != null }
            Button(onClick = { Kitchen.cook(recipe) }, modifier = Modifier.fillMaxWidth()) {
                Text("${recipe.title}  ·  ${recipe.steps.size} steps, $timed timers", fontSize = 20.sp)
            }
        }
        TimerStrip()
    }
}

@Composable
private fun CookView(session: CookSession) {
    // Read here, not only in the caller: the session object never changes, so strong skipping would skip this view.
    Kitchen.version
    val navigator = LocalSpatialNavigator.current
    val recipe = session.recipe
    Row(Modifier.fillMaxSize().padding(32.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        // Mise en place: tick off each ingredient before the heat goes on.
        Column(Modifier.width(320.dp).verticalScroll(rememberScrollState())) {
            val ready = recipe.ingredients.indices.count { session.isReady(it) }
            Text("Mise en place  $ready/${recipe.ingredients.size}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            recipe.ingredients.forEachIndexed { i, item ->
                // The whole row toggles: a bigger target for a hand ray, and one accessible node named by the item.
                Row(
                    Modifier.toggleable(value = session.isReady(i), role = Role.Checkbox) { Kitchen.change { session.toggleIngredient(i) } },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = session.isReady(i), onCheckedChange = null)
                    Text(item, fontSize = 18.sp)
                }
            }
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text(recipe.title, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Step ${session.index + 1} of ${recipe.steps.size}", fontSize = 18.sp)
            Text(session.step.text, fontSize = 30.sp)
            session.step.timer?.let { spec ->
                val live = session.stepTimer()?.let { id -> Kitchen.timers.firstOrNull { it.id == id } }
                Button(onClick = {
                    var id: Int? = null
                    Kitchen.change { id = session.startStepTimer() }
                    id?.let { openOrb(navigator, it) }
                }) {
                    val text = when {
                        live == null -> "Start ${clockText(spec.seconds * 1000L)}  ${spec.label}"
                        live.state == TimerState.DONE -> "${spec.label} is done: restart"
                        else -> "${spec.label}  ${clockText(live.remainingMs)} left: show orb"
                    }
                    Text(text, fontSize = 22.sp)
                }
            }
            if (!session.allIngredientsReady && session.index == 0) {
                Text("Still missing: ${session.missingIngredients.joinToString()}", fontSize = 16.sp)
            }
            Spacer(Modifier.weight(1f))
            TimerStrip()
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(onClick = { Kitchen.change { session.back() } }, enabled = session.index > 0) { Text("Back") }
                Button(onClick = { Kitchen.change { session.next() } }, enabled = !session.isLastStep) { Text("Next") }
                Button(onClick = { Kitchen.cook(null) }) { Text("Recipes") }
            }
        }
    }
}
