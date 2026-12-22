package com.vladimirradev.potlight.core

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class BundledRecipesTest {
    // Gradle runs unit tests with the module folder (app/) as working directory.
    private val dir = File("src/main/assets/recipes")

    @Test
    fun everyBundledRecipeParsesAndHasTimers() {
        val files = dir.listFiles { f -> f.extension == "txt" }.orEmpty()
        assertTrue("expected at least 3 recipes in $dir", files.size >= 3)
        for (f in files) {
            val r = RecipeParser.parse(f.readText())
            assertTrue("${f.name}: no ingredients", r.ingredients.isNotEmpty())
            assertTrue("${f.name}: fewer than 2 timed steps", r.steps.count { it.timer != null } >= 2)
        }
    }
}
