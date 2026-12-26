package app.flux.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.net.ssl.HttpsURLConnection

internal object AiDesignKeyStore {
    private const val Preferences = "ai_design_secret"
    private const val Alias = "flux_ai_design_api_v1"

    fun hasKey(context: Context): Boolean = read(context) != null

    fun save(context: Context, value: String) {
        val secret = value.trim()
        require(secret.length in 20..512) { "Invalid API key length." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(secret.toByteArray(Charsets.UTF_8))
        context.getSharedPreferences(Preferences, Context.MODE_PRIVATE).edit()
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("value", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .apply()
    }

    fun read(context: Context): String? {
        return try {
            val prefs = context.getSharedPreferences(Preferences, Context.MODE_PRIVATE)
            val iv = prefs.getString("iv", null) ?: return null
            val value = prefs.getString("value", null) ?: return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), javax.crypto.spec.GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(value, Base64.NO_WRAP)), Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            clear(context)
            null
        }
    }

    fun clear(context: Context) {
        context.getSharedPreferences(Preferences, Context.MODE_PRIVATE).edit().clear().apply()
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(Alias)
        }
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(Alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(
                    Alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
            generateKey()
        }
    }
}

internal object AiDesignClient {
    private const val Endpoint = "https://api.openai.com/v1/responses"
    private const val Model = "gpt-6.3-astra"
    private const val MaxResponseBytes = 512 * 1024
    private const val MaxShaderBytes = 12 * 1024

    private val categories = listOf(
        "color", "drawing", "blur", "distort", "procedural", "3d",
        "move", "repeat", "key", "opacity", "text", "other",
    )

    suspend fun generate(apiKey: String, prompt: String): JSONObject = withContext(Dispatchers.IO) {
        require(prompt.isNotBlank() && prompt.length <= 1200) { "Describe the effect in 1–1,200 characters." }
        val connection = URL(Endpoint).openConnection() as HttpsURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20_000
            connection.readTimeout = 90_000
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setRequestProperty("Authorization", "Bearer " + apiKey)
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.outputStream.use { it.write(request(prompt).toString().toByteArray(Charsets.UTF_8)) }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.use { readBounded(it) }.orEmpty()
            if (status !in 200..299) {
                val detail = runCatching {
                    JSONObject(response).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrNull().orEmpty().take(240)
                throw IOException(if (detail.isBlank()) "OpenAI request failed (HTTP " + status + ")." else detail)
            }
            validate(extractOutput(JSONObject(response)))
        } finally {
            connection.disconnect()
        }
    }

    private fun request(prompt: String): JSONObject {
        val parameter = JSONObject()
            .put("type", "object")
            .put("additionalProperties", false)
            .put("properties", JSONObject()
                .put("id", JSONObject().put("type", "string").put("description", "A short lowercase slug"))
                .put("label", JSONObject().put("type", "string"))
                .put("min", JSONObject().put("type", "number"))
                .put("max", JSONObject().put("type", "number"))
                .put("default", JSONObject().put("type", "number"))
                .put("step", JSONObject().put("type", "number")))
            .put("required", JSONArray(listOf("id", "label", "min", "max", "default", "step")))
        val schema = JSONObject()
            .put("type", "object")
            .put("additionalProperties", false)
            .put("properties", JSONObject()
                .put("name", JSONObject().put("type", "string"))
                .put("description", JSONObject().put("type", "string"))
                .put("category", JSONObject().put("type", "string").put("enum", JSONArray(categories)))
                .put("params", JSONObject().put("type", "array").put("items", parameter))
                .put("sksl", JSONObject().put("type", "string")))
            .put("required", JSONArray(listOf("name", "description", "category", "params", "sksl")))
        val instructions = """
            You are the FLUX visual-effect designer. Return one original, safe FLUX effect as JSON matching the provided schema.
            The user describes a visual effect. Design a useful, visually distinctive shader for a video/image layer.
            SKSL rules:
            - Declare uniform shader image;, uniform float2 size;, and uniform float time;.
            - Declare one uniform float for every parameter, using the parameter id as its name.
            - Implement half4 main(float2 coord) and sample the source using image.eval(coord).
            - Preserve source alpha and premultiplied-alpha correctness; transparent pixels must remain transparent.
            - Use only bounded arithmetic and built-in SKSL math. Do not use loops, recursion, additional textures, child shaders, external resources, or preprocessor directives.
            - Keep the shader concise (under 12 KB). Avoid division by values that can reach zero.
            - Parameters must be 0–8 numeric sliders with unique lowercase ids, finite defaults within min/max, and positive steps.
            - Use one of the supplied FLUX effect categories. Do not output XML, Markdown, HTML, external links, or explanations.
            - The effect will be parsed, shader-compiled and previewed by FLUX before the user can install it.
            Write the shader itself; do not copy code from third-party component marketplaces.
        """.trimIndent()
        return JSONObject()
            .put("model", Model)
            .put("instructions", instructions)
            .put("input", prompt)
            .put("store", false)
            .put("max_output_tokens", 6000)
            .put("text", JSONObject().put("format", JSONObject()
                .put("type", "json_schema")
                .put("name", "flux_effect")
                .put("strict", true)
                .put("schema", schema)))
    }

    private fun extractOutput(response: JSONObject): String {
        response.optString("output_text").takeIf { it.isNotBlank() }?.let { return it }
        val output = response.optJSONArray("output") ?: throw IOException("The AI returned no effect.")
        val chunks = ArrayList<String>()
        for (i in 0 until output.length()) {
            val item = output.optJSONObject(i) ?: continue
            val content = item.optJSONArray("content") ?: continue
            for (j in 0 until content.length()) {
                val part = content.optJSONObject(j) ?: continue
                if (part.optString("type") == "output_text") {
                    part.optString("text").takeIf { it.isNotBlank() }?.let(chunks::add)
                }
                if (part.optString("type") == "refusal") throw IOException("The AI could not create this effect request.")
            }
        }
        return chunks.joinToString("\n").takeIf { it.isNotBlank() }
            ?: throw IOException("The AI returned no effect.")
    }

    internal fun validate(output: String): JSONObject {
        val source = JSONObject(output)
        val name = source.getString("name").trim()
        require(name.length in 2..48) { "The generated effect name is invalid." }
        val category = source.getString("category")
        require(category in categories) { "The generated effect category is invalid." }
        val description = source.optString("description").take(180)
        val shader = source.getString("sksl").trim()
        require(shader.toByteArray(Charsets.UTF_8).size in 1..MaxShaderBytes) { "The generated shader is too large." }
        require("image.eval(" in shader) { "The shader does not sample the source image." }
        require(Regex("(?s).*\\buniform\\s+shader\\s+image\\s*;.*").matches(shader)) { "The shader has no image input." }
        require(Regex("(?s).*\\buniform\\s+float2\\s+size\\s*;.*").matches(shader)) { "The shader has no size uniform." }
        require(Regex("(?s).*\\buniform\\s+float\\s+time\\s*;.*").matches(shader)) { "The shader has no time uniform." }
        require(Regex("(?s).*\\bhalf4\\s+main\\s*\\(\\s*float2\\s+coord\\s*\\).*").matches(shader)) { "The shader entry point is invalid." }
        require(!Regex("\\b(for|while|do)\\s*\\(").containsMatchIn(shader)) { "Generated shaders may not contain loops." }
        require(shader.count { it == '{' } == shader.count { it == '}' }) { "The shader braces do not match." }

        val input = source.optJSONArray("params") ?: JSONArray()
        require(input.length() <= 8) { "The effect has too many controls." }
        val params = JSONArray()
        val ids = HashSet<String>()
        for (i in 0 until input.length()) {
            val item = input.getJSONObject(i)
            val id = item.getString("id")
            require(Regex("[a-z][a-z0-9_]{0,20}").matches(id) && ids.add(id)) { "A shader control has an invalid or repeated id." }
            val label = item.getString("label").trim()
            require(label.length in 1..32) { "A shader control label is invalid." }
            val min = item.getDouble("min").toFloat()
            val max = item.getDouble("max").toFloat()
            val default = item.getDouble("default").toFloat()
            val step = item.getDouble("step").toFloat()
            require(listOf(min, max, default, step).all { it.isFinite() }) { "A shader control contains a non-finite number." }
            require(min >= -1000f && max <= 1000f && min < max && default in min..max && step > 0f && step <= max - min) { "A shader control range is invalid." }
            require(Regex("(?s).*\\buniform\\s+float\\s+" + Regex.escape(id) + "\\s*;.*").matches(shader)) {
                "The shader is missing the " + id + " control."
            }
            params.put(JSONObject()
                .put("id", id)
                .put("label", label)
                .put("type", "float")
                .put("default", default.toDouble())
                .put("min", min.toDouble())
                .put("max", max.toDouble())
                .put("step", step.toDouble()))
        }
        return JSONObject()
            .put("id", "ai-" + UUID.randomUUID().toString().take(8))
            .put("name", name)
            .put("description", description)
            .put("category", category)
            .put("author", "FLUX AI")
            .put("params", params)
            .put("sksl", shader)
    }

    private fun readBounded(stream: java.io.InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (output.size() <= MaxResponseBytes) {
            val count = stream.read(buffer, 0, minOf(buffer.size, MaxResponseBytes + 1 - output.size()))
            if (count < 0) break
            output.write(buffer, 0, count)
        }
        if (output.size() > MaxResponseBytes) throw IOException("The AI response is too large.")
        return output.toString(Charsets.UTF_8.name())
    }
}
