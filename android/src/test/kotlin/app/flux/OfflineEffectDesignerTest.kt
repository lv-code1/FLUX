package app.flux.ui.editor.effects

import app.flux.effects.EffectDefinition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineEffectDesignerTest {
    @Test
    fun naturalLanguageRecipesProduceParsableEffectJson() {
        val prompts = listOf(
            "strong camera shake like an After Effects edit" to "distort",
            "digital glitch with broken horizontal slices" to "distort",
            "chromatic RGB split" to "distort",
            "soft neon glow" to "color",
            "retro VHS scanlines" to "color",
            "warm cinematic color grade" to "color",
        )
        for ((prompt, category) in prompts) {
            val json = OfflineEffectDesigner.create(prompt)
            val parsed = EffectDefinition.parse(json)
            assertEquals(category, parsed.category)
            assertNotNull(parsed.sksl)
            assertTrue(parsed.params.isNotEmpty())
            for (param in parsed.params) {
                assertTrue("Missing shader uniform: ${param.id}", parsed.sksl!!.contains("uniform float ${param.id};"))
            }
        }
    }

    @Test
    fun promptLengthIsBounded() {
        var rejected = false
        try {
            OfflineEffectDesigner.create("x")
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }
}
