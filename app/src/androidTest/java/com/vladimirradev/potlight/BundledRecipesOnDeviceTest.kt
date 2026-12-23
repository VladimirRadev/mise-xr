package com.vladimirradev.potlight

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vladimirradev.potlight.core.RecipeParser
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Android compiles regexes with ICU, which is stricter than the desktop JVM the unit tests run on. */
@RunWith(AndroidJUnit4::class)
class BundledRecipesOnDeviceTest {
    @Test
    fun everyBundledRecipeParsesOnTheDevice() {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val names = assets.list("recipes").orEmpty()
        assertTrue("expected bundled recipes", names.size >= 3)
        for (name in names) {
            val recipe = assets.open("recipes/$name").bufferedReader().use { RecipeParser.parse(it.readText()) }
            assertTrue("$name: no timed step", recipe.steps.any { it.timer != null })
        }
    }
}
