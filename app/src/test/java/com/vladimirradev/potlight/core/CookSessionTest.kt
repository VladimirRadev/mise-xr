package com.vladimirradev.potlight.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CookSessionTest {
    private val recipe = RecipeParser.parse(
        """
        # Tea and toast
        ## Ingredients
        - tea
        - bread
        ## Steps
        1. Boil water. {4m kettle}
        2. Toast the bread. {2m toast}
        3. Serve.
        """.trimIndent()
    )
    private var now = 0L
    private val board = TimerBoard { now }
    private val session = CookSession(recipe, board)

    @Test
    fun startsAtFirstStepAndNavigatesWithinBounds() {
        assertEquals(0, session.index)
        session.back()
        assertEquals(0, session.index)
        session.next(); session.next(); session.next()
        assertEquals(2, session.index)
        assertTrue(session.isLastStep)
    }

    @Test
    fun startTimerUsesTheCurrentStepAndIsIdempotent() {
        val id = session.startStepTimer()!!
        assertEquals("kettle", board.timers().single().label)
        assertEquals(id, session.startStepTimer())
        assertEquals(1, board.timers().size)
    }

    @Test
    fun stepWithoutTimerStartsNothing() {
        session.next(); session.next()
        assertNull(session.startStepTimer())
        assertTrue(board.timers().isEmpty())
    }

    @Test
    fun timersKeepRunningAcrossSteps() {
        session.startStepTimer()
        session.next()
        session.startStepTimer()
        now = 60_000
        assertEquals(listOf("kettle", "toast"), board.timers().map { it.label })
    }

    @Test
    fun ingredientChecklistTracksMissingItems() {
        assertFalse(session.allIngredientsReady)
        session.toggleIngredient(0)
        assertEquals(listOf("bread"), session.missingIngredients)
        session.toggleIngredient(1)
        assertTrue(session.allIngredientsReady)
        session.toggleIngredient(1)
        assertEquals(listOf("bread"), session.missingIngredients)
    }

    @Test
    fun startOnAFinishedStepTimerRestartsIt() {
        val first = session.startStepTimer()!!
        now = 4 * 60_000
        board.poll()
        // Same id, so the orb the cook set beside the pot stays there.
        assertEquals(first, session.startStepTimer())
        assertEquals(listOf(first), board.timers().map { it.id })
        assertEquals(TimerState.RUNNING, board.state(first))
    }

    @Test
    fun theStepKnowsItsLiveTimerUntilItIsCancelled() {
        assertNull(session.stepTimer())
        val id = session.startStepTimer()!!
        assertEquals(id, session.stepTimer())
        session.next()
        assertNull(session.stepTimer())
        session.back()
        board.cancel(id)
        assertNull(session.stepTimer())
    }

    @Test
    fun anOrbJumpsTheRecipeBackToTheStepThatStartedIt() {
        val kettle = session.startStepTimer()!!
        session.next()
        session.next()
        assertTrue(session.showStepOf(kettle))
        assertEquals(0, session.index)
        assertFalse(session.showStepOf(kettle + 99))
        assertEquals(0, session.index)
    }
}
