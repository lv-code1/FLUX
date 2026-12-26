package app.flux.ai

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AiDesignTest {
    private fun valid() = JSONObject()
        .put("name", "Soft Neon")
        .put("description", "A soft neon edge glow.")
        .put("category", "color")
        .put("params", org.json.JSONArray().put(JSONObject()
            .put("id", "intensity")
            .put("label", "Intensity")
            .put("min", 0)
            .put("max", 2)
            .put("default", 0.8)
            .put("step", 0.01)))
        .put("sksl", """
            uniform shader image;
            uniform float2 size;
            uniform float time;
            uniform float intensity;
            half4 main(float2 coord) {
                half4 source = image.eval(coord);
                if (source.a <= 0.0) return half4(0.0);
                return source;
            }
        """.trimIndent())

    @Test fun validDesignGetsSafeUniqueIdAndAuthor() {
        val effect = AiDesignClient.validate(valid().toString())
        assertEquals("FLUX AI", effect.getString("author"))
        assertEquals("color", effect.getString("category"))
        assertEquals(1, effect.getJSONArray("params").length())
        assertEquals("float", effect.getJSONArray("params").getJSONObject(0).getString("type"))
        assert(effect.getString("id").matches(Regex("ai-[0-9a-f]{8}")))
    }

    @Test fun rejectsShaderWithoutImageInput() {
        val effect = valid().put("sksl", "half4 main(float2 coord) { return half4(0.0); }")
        assertThrows(IllegalArgumentException::class.java) { AiDesignClient.validate(effect.toString()) }
    }

    @Test fun rejectsShaderLoops() {
        val effect = valid().put("sksl", valid().getString("sksl").replace(
            "half4 main(float2 coord) {",
            "half4 main(float2 coord) { for (int i = 0; i < 2; ++i) { }",
        ))
        assertThrows(IllegalArgumentException::class.java) { AiDesignClient.validate(effect.toString()) }
    }

    @Test fun rejectsMismatchedParametersAndUniforms() {
        val effect = valid().put("sksl", valid().getString("sksl").replace("uniform float intensity;", ""))
        assertThrows(IllegalArgumentException::class.java) { AiDesignClient.validate(effect.toString()) }
    }

    @Test fun rejectsUnsafeParameterRanges() {
        val effect = valid()
        effect.getJSONArray("params").getJSONObject(0).put("default", 8)
        assertThrows(IllegalArgumentException::class.java) { AiDesignClient.validate(effect.toString()) }
    }

    @Test fun rejectsVeryLargeControlRanges() {
        val effect = valid()
        effect.getJSONArray("params").getJSONObject(0).put("max", 1000000000)
        assertThrows(IllegalArgumentException::class.java) { AiDesignClient.validate(effect.toString()) }
    }

    @Test fun rejectsShaderThatDoesNotSampleTheImage() {
        val effect = valid().put("sksl", valid().getString("sksl").replace("image.eval(coord)", "half4(0.0)"))
        assertThrows(IllegalArgumentException::class.java) { AiDesignClient.validate(effect.toString()) }
    }

    @Test fun rejectsUnknownCategories() {
        val effect = valid().put("category", "web")
        assertThrows(IllegalArgumentException::class.java) { AiDesignClient.validate(effect.toString()) }
    }
}
