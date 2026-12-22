package com.vladimirradev.potlight.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class RecipeParserTest {
    private val text = """
        # Spaghetti al pomodoro
        serves: 2

        ## Ingredients
        - 200 g spaghetti
        - 400 g canned tomatoes
        - 2 cloves garlic

        ## Steps
        1. Bring a large pot of salted water to the boil. {12m water}
        2. Slice the garlic.
        3. Simmer the tomatoes with the garlic. {15m sauce}
        4. Cook the spaghetti. {9m pasta}
        5. Rest before serving. {1h2m30s}
    """.trimIndent()

    @Test
    fun parsesTitleServesIngredientsAndSteps() {
        val r = RecipeParser.parse(text)
        assertEquals("Spaghetti al pomodoro", r.title)
        assertEquals(2, r.serves)
        assertEquals(listOf("200 g spaghetti", "400 g canned tomatoes", "2 cloves garlic"), r.ingredients)
        assertEquals(5, r.steps.size)
        assertEquals("Slice the garlic.", r.steps[1].text)
        assertNull(r.steps[1].timer)
    }

    @Test
    fun parsesTimerDurationAndLabel() {
        val r = RecipeParser.parse(text)
        assertEquals(TimerSpec(12 * 60, "water"), r.steps[0].timer)
        assertEquals("Bring a large pot of salted water to the boil.", r.steps[0].text)
        assertEquals(TimerSpec(9 * 60, "pasta"), r.steps[3].timer)
    }

    @Test
    fun timerWithoutLabelUsesStepNumber() {
        val r = RecipeParser.parse(text)
        assertEquals(TimerSpec(3600 + 120 + 30, "Step 5"), r.steps[4].timer)
    }

    @Test
    fun servesIsOptional() {
        val r = RecipeParser.parse("# Tea\n## Steps\n1. Steep. {3m}")
        assertNull(r.serves)
        assertEquals(emptyList<String>(), r.ingredients)
        assertEquals(TimerSpec(180, "Step 1"), r.steps[0].timer)
    }

    @Test
    fun rejectsRecipeWithoutTitleOrSteps() {
        assertThrows(IllegalArgumentException::class.java) { RecipeParser.parse("## Steps\n1. Boil.") }
        assertThrows(IllegalArgumentException::class.java) { RecipeParser.parse("# Empty") }
    }

    @Test
    fun rejectsZeroOrMalformedDuration() {
        assertThrows(IllegalArgumentException::class.java) { RecipeParser.parse("# X\n## Steps\n1. Wait. {0m}") }
        assertThrows(IllegalArgumentException::class.java) { RecipeParser.parse("# X\n## Steps\n1. Wait. {5x}") }
    }

    @Test
    fun servesRangeIsIgnoredInsteadOfCrashing() {
        assertNull(RecipeParser.parse("# Tea\nserves: 2-3\n## Steps\n1. Steep.").serves)
    }

    @Test
    fun rejectsDurationsLongerThanADay() {
        assertThrows(IllegalArgumentException::class.java) { RecipeParser.parse("# X\n## Steps\n1. Wait. {1200000h}") }
        assertThrows(IllegalArgumentException::class.java) { RecipeParser.parse("# X\n## Steps\n1. Wait. {25h}") }
    }
}
