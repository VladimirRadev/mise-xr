package com.vladimirradev.potlight.core

data class TimerSpec(val seconds: Int, val label: String)

data class Step(val text: String, val timer: TimerSpec?)

data class Recipe(val title: String, val serves: Int?, val ingredients: List<String>, val steps: List<Step>)

/**
 * Parses the bundled recipe format:
 * `# Title`, optional `serves: N`, `## Ingredients` with `- item` lines, `## Steps` with `1. text {9m label}` lines.
 */
object RecipeParser {
    private val timerRe = Regex("""\s*\{([^\}\s]+)(?:\s+([^\}]+))?\}\s*$""")  // every literal } escaped: Android's ICU regex rejects a bare one
    private val durationRe = Regex("""(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?""")
    private const val MAX_SECONDS = 24 * 3600L
    private val stepRe = Regex("""^\d+\.\s+(.+)$""")

    fun parse(text: String): Recipe {
        var title: String? = null
        var serves: Int? = null
        var section = ""
        val ingredients = mutableListOf<String>()
        val steps = mutableListOf<Step>()
        for (raw in text.lines()) {
            val line = raw.trim()
            when {
                line.startsWith("## ") -> section = line.removePrefix("## ").trim().lowercase()
                line.startsWith("# ") -> title = line.removePrefix("# ").trim()
                line.startsWith("serves:", ignoreCase = true) -> serves = line.substringAfter(':').trim().toIntOrNull()
                section == "ingredients" && line.startsWith("- ") -> ingredients += line.removePrefix("- ").trim()
                section == "steps" -> stepRe.matchEntire(line)?.let { steps += step(it.groupValues[1], steps.size + 1) }
            }
        }
        require(!title.isNullOrBlank()) { "recipe has no '# Title' line" }
        require(steps.isNotEmpty()) { "recipe '$title' has no steps" }
        return Recipe(title, serves, ingredients, steps)
    }

    private fun step(body: String, number: Int): Step {
        val m = timerRe.find(body) ?: return Step(body.trim(), null)
        val seconds = seconds(m.groupValues[1])
        val label = m.groupValues[2].trim().ifEmpty { "Step $number" }
        return Step(body.substring(0, m.range.first).trim(), TimerSpec(seconds, label))
    }

    private fun seconds(token: String): Int {
        val m = durationRe.matchEntire(token)
        require(m != null && token.isNotEmpty()) { "bad duration '$token', use e.g. 9m, 1h30m, 45s" }
        val (h, min, s) = m.destructured
        val total = (h.toLongOrNull() ?: 0) * 3600 + (min.toLongOrNull() ?: 0) * 60 + (s.toLongOrNull() ?: 0)
        require(total in 1..MAX_SECONDS) { "duration '$token' must be between 1s and 24h" }
        return total.toInt()
    }
}
