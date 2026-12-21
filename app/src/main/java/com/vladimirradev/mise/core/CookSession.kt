package com.vladimirradev.mise.core

/** Where the cook is in a recipe, which ingredients are ready, and which step timers run. */
class CookSession(val recipe: Recipe, private val board: TimerBoard) {
    var index = 0
        private set
    private val ready = BooleanArray(recipe.ingredients.size)
    private val stepTimers = mutableMapOf<Int, Int>()

    val step get() = recipe.steps[index]
    val isLastStep get() = index == recipe.steps.lastIndex
    val missingIngredients get() = recipe.ingredients.filterIndexed { i, _ -> !ready[i] }
    val allIngredientsReady get() = ready.all { it }

    fun next() { if (!isLastStep) index++ }

    fun back() { if (index > 0) index-- }

    fun toggleIngredient(i: Int) { ready[i] = !ready[i] }

    fun isReady(i: Int) = ready[i]

    /** The current step's timer while it is still on the board. */
    fun stepTimer(): Int? = stepTimers[index]?.takeIf { id -> board.timers().any { it.id == id } }

    /** Moves to the step that started [timerId]; false when this recipe never started it. */
    fun showStepOf(timerId: Int): Boolean {
        index = stepTimers.entries.firstOrNull { it.value == timerId }?.key ?: return false
        return true
    }

    /** Starts the current step's timer once (a finished one restarts); returns its id, or null when the step has no timer. */
    fun startStepTimer(): Int? {
        val spec = step.timer ?: return null
        val existing = stepTimer()
        if (existing != null) {
            if (board.state(existing) != TimerState.DONE) return existing
            board.cancel(existing)
        }
        return board.start(spec.label, spec.seconds).also { stepTimers[index] = it }
    }
}
