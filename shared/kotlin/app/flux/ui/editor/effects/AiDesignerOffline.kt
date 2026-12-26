package app.flux.ui.editor.effects

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flux.ai.AiAction
import app.flux.effects.readAddedEffectEntries
import app.flux.platform.LocalContext
import app.flux.ui.AppDialog
import app.flux.ui.home.DialogPill
import app.flux.ui.theme.Am
import app.flux.ui.theme.TilePress
import app.flux.ui.theme.pressScale
import java.io.ByteArrayInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

@Composable
internal fun AiDesignerOfflineTile(importer: AddedEffectImport) {
    var open by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Column(Modifier.width(100.dp).padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(93.dp).pressScale(interaction, TilePress).clip(RoundedCornerShape(6.dp))
                .clickable(interaction, LocalIndication.current) { open = true },
        ) {
            AiBackdrop(Modifier.matchParentSize(), AiAction.Enhance)
            Text("AI", Modifier.align(Alignment.Center), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
        }
        Text(stringResource(app.flux.R.string.ai_offline_designer_title), Modifier.fillMaxWidth().padding(top = 4.dp),
            color = Am.OnDark, fontSize = 9.sp, textAlign = TextAlign.Center, maxLines = 1)
        Text(stringResource(app.flux.R.string.ai_offline_designer_hint), Modifier.fillMaxWidth(),
            color = Am.OnDark.copy(alpha = 0.7f), fontSize = 8.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
    if (open) AiDesignerOfflineDialog(importer) { open = false }
}

@Composable
private fun AiDesignerOfflineDialog(importer: AddedEffectImport, dismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AppDialog(
        onDismissRequest = { if (!busy) dismiss() },
        title = { Text(stringResource(app.flux.R.string.ai_offline_designer_title), color = Am.OnDark) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(app.flux.R.string.ai_offline_designer_description), color = Am.OnDark, fontSize = 13.sp, lineHeight = 18.sp)
                BasicTextField(
                    value = prompt,
                    onValueChange = { prompt = it.take(500); error = null },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Am.PanelInset).padding(11.dp),
                    minLines = 4,
                    maxLines = 6,
                    textStyle = TextStyle(color = Am.OnDark, fontSize = 14.sp, lineHeight = 19.sp),
                    cursorBrush = SolidColor(Am.Accent),
                    decorationBox = { field ->
                        Box {
                            if (prompt.isBlank()) Text(stringResource(app.flux.R.string.ai_offline_designer_prompt),
                                color = Am.OnDark.copy(alpha = 0.42f), fontSize = 13.sp, lineHeight = 18.sp)
                            field()
                        }
                    },
                )
                Text(stringResource(app.flux.R.string.ai_offline_designer_examples), color = Am.Caption, fontSize = 11.sp, lineHeight = 15.sp)
                Text(stringResource(app.flux.R.string.ai_offline_designer_privacy), color = Am.Accent, fontSize = 11.sp, lineHeight = 15.sp)
                if (busy) {
                    Text(stringResource(app.flux.R.string.ai_offline_designer_generating), color = Am.Accent, fontSize = 12.sp)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Am.Accent)
                }
                error?.let { Text(it, color = Am.Warning, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            DialogPill(stringResource(app.flux.R.string.ai_offline_designer_generate), enabled = prompt.isNotBlank() && !busy) {
                scope.launch {
                    busy = true
                    error = null
                    try {
                        val entries = withContext(Dispatchers.Default) {
                            val json = OfflineEffectDesigner.create(prompt)
                            readAddedEffectEntries(
                                "flux-ai.json",
                                ByteArrayInputStream(json.toString().toByteArray(Charsets.UTF_8)),
                                context.cacheDir,
                            )
                        }
                        val results = entries.map { (_, parsed) -> parsed.map { listOf(it) } }
                        require(results.isNotEmpty()) { "No effect was generated." }
                        importer.present(results)
                        dismiss()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.localizedMessage?.take(220) ?: context.getString(app.flux.R.string.ai_offline_designer_failed)
                    } finally {
                        busy = false
                    }
                }
            }
        },
        dismissButton = {
            DialogPill(stringResource(app.flux.R.string.cancel), primary = false, editor = true, enabled = !busy, onClick = dismiss)
        },
        containerColor = Am.Field,
    )
}

/**
 * Offline-first baseline: natural-language keywords select one of several reviewed
 * SKSL recipes. No prompt leaves the device. This is deterministic composition,
 * not a trained neural network.
 */
internal object OfflineEffectDesigner {
    private data class Param(val id: String, val label: String, val value: Double, val min: Double, val max: Double, val step: Double = 0.01)
    private data class Recipe(val name: String, val category: String, val params: List<Param>, val shader: String)
    private fun p(id: String, label: String, value: Double, min: Double, max: Double, step: Double = 0.01) =
        Param(id, label, value, min, max, step)

    fun create(prompt: String): JSONObject {
        val raw = prompt.trim()
        require(raw.length in 3..500) { "Опиши эффект (от 3 до 500 символов)." }
        val text = raw.lowercase()
        val strong = listOf("strong", "intense", "сильн", "мощн", "жестк").any(text::contains)
        val soft = listOf("soft", "subtle", "мягк", "слаб", "нежн").any(text::contains)
        val amount = when { strong -> 0.82; soft -> 0.28; else -> 0.55 }
        val recipe = when {
            listOf("shake", "шейк", "тряск", "вибрац", "камера", "wiggle", "тряс").any(text::contains) -> shake(amount)
            listOf("glitch", "глитч", "сбой", "digital", "цифров", "разрыв").any(text::contains) -> glitch(amount)
            listOf("rgb", "chromatic", "хромат", "аберрац", "разделение цветов").any(text::contains) -> rgb(amount)
            listOf("glow", "свечен", "неон", "bloom", "ореол").any(text::contains) -> glow(amount)
            listOf("vhs", "кассет", "scanline", "сканлайн", "ретро", "плёнк", "пленк").any(text::contains) -> vhs(amount)
            else -> grade(amount)
        }
        val params = JSONArray()
        recipe.params.forEach { param ->
            params.put(JSONObject().put("id", param.id).put("label", param.label).put("type", "float")
                .put("default", param.value).put("min", param.min).put("max", param.max).put("step", param.step))
        }
        val id = "ai-" + Random.nextInt(0, Int.MAX_VALUE).toString(36)
        return JSONObject()
            .put("id", id).put("name", recipe.name).put("category", recipe.category)
            .put("description", "FLUX AI offline recipe. Prompt: " + raw.take(160))
            .put("author", "FLUX AI").put("licence", "Original FLUX offline shader")
            .put("version", 1).put("params", params).put("sksl", recipe.shader)
    }

    private fun shake(level: Double) = Recipe(
        "AI Camera Shake", "distort",
        listOf(p("strength", "Strength", level, 0.0, 1.0), p("frequency", "Frequency", 14.0, 1.0, 40.0), p("seed", "Seed", 7.0, 0.0, 999.0, 1.0)),
        """
        uniform shader image;
        uniform float2 size;
        uniform float time;
        uniform float strength;
        uniform float frequency;
        uniform float seed;
        float hash(float n) { return fract(sin(n * 12.9898 + seed * 78.233) * 43758.5453); }
        half4 main(float2 coord) {
            float tick = floor(time * max(frequency, 0.1));
            float angle = hash(tick) * 6.2831853;
            float amplitude = (0.25 + 0.75 * hash(tick + 19.17)) * strength * min(size.x, size.y) * 0.055;
            float2 offset = float2(cos(angle), sin(angle)) * amplitude;
            float2 safeCoord = clamp(coord + offset, float2(0.0), max(size - float2(1.0), float2(0.0)));
            return image.eval(safeCoord);
        }
        """.trimIndent(),
    )

    private fun glitch(level: Double) = Recipe(
        "AI Digital Glitch", "distort",
        listOf(p("strength", "Strength", level, 0.0, 1.0), p("slices", "Slices", 16.0, 2.0, 80.0, 1.0), p("frequency", "Frequency", 8.0, 1.0, 30.0)),
        """
        uniform shader image;
        uniform float2 size;
        uniform float time;
        uniform float strength;
        uniform float slices;
        uniform float frequency;
        float hash(float n) { return fract(sin(n * 91.3458 + 47.123) * 43758.5453); }
        half4 main(float2 coord) {
            float row = floor(coord.y / max(size.y / max(slices, 1.0), 1.0));
            float tick = floor(time * max(frequency, 0.1));
            float shift = (hash(row * 7.31 + tick * 13.7) - 0.5) * strength * size.x * 0.24;
            float split = strength * size.x * 0.012;
            float2 limit = max(size - float2(1.0), float2(0.0));
            float2 q = clamp(coord + float2(shift, 0.0), float2(0.0), limit);
            half4 r = image.eval(clamp(q + float2(split, 0.0), float2(0.0), limit));
            half4 g = image.eval(q);
            half4 b = image.eval(clamp(q - float2(split, 0.0), float2(0.0), limit));
            half alpha = max(max(r.a, g.a), b.a);
            if (alpha < 0.001) return half4(0.0);
            return half4(unpremul(r).r * alpha, unpremul(g).g * alpha, unpremul(b).b * alpha, alpha);
        }
        """.trimIndent(),
    )

    private fun rgb(level: Double) = Recipe(
        "AI Chromatic Split", "distort",
        listOf(p("strength", "Strength", level, 0.0, 1.0), p("offset", "Offset", 0.012, 0.0, 0.05, 0.001)),
        """
        uniform shader image;
        uniform float2 size;
        uniform float strength;
        uniform float offset;
        half4 main(float2 coord) {
            float2 limit = max(size - float2(1.0), float2(0.0));
            float shift = strength * offset * min(size.x, size.y) * 2.0;
            half4 r = image.eval(clamp(coord + float2(shift, 0.0), float2(0.0), limit));
            half4 g = image.eval(coord);
            half4 b = image.eval(clamp(coord - float2(shift, 0.0), float2(0.0), limit));
            half alpha = max(max(r.a, g.a), b.a);
            if (alpha < 0.001) return half4(0.0);
            return half4(unpremul(r).r * alpha, unpremul(g).g * alpha, unpremul(b).b * alpha, alpha);
        }
        """.trimIndent(),
    )

    private fun glow(level: Double) = Recipe(
        "AI Neon Glow", "color",
        listOf(p("strength", "Strength", level, 0.0, 2.0), p("radius", "Radius", 5.0, 1.0, 24.0), p("threshold", "Threshold", 0.58, 0.05, 0.95)),
        """
        uniform shader image;
        uniform float2 size;
        uniform float strength;
        uniform float radius;
        uniform float threshold;
        half4 main(float2 coord) {
            float2 limit = max(size - float2(1.0), float2(0.0));
            float2 d = float2(max(radius, 1.0), 0.0);
            half4 base = image.eval(coord);
            half4 a = image.eval(clamp(coord + d, float2(0.0), limit));
            half4 b = image.eval(clamp(coord - d, float2(0.0), limit));
            half4 c = image.eval(clamp(coord + d.yx, float2(0.0), limit));
            half4 e = image.eval(clamp(coord - d.yx, float2(0.0), limit));
            float3 bright = max((unpremul(a).rgb + unpremul(b).rgb + unpremul(c).rgb + unpremul(e).rgb) * 0.25 - threshold, 0.0);
            float3 color = unpremul(base).rgb + bright * strength;
            return half4(clamp(color, 0.0, 1.0) * base.a, base.a);
        }
        """.trimIndent(),
    )

    private fun vhs(level: Double) = Recipe(
        "AI VHS Scanlines", "color",
        listOf(p("strength", "Strength", level * 0.25, 0.0, 0.8), p("density", "Line Density", 0.08, 0.01, 0.3, 0.005), p("flicker", "Flicker", 0.12, 0.0, 0.5)),
        """
        uniform shader image;
        uniform float2 size;
        uniform float time;
        uniform float strength;
        uniform float density;
        uniform float flicker;
        half4 main(float2 coord) {
            half4 source = image.eval(coord);
            half4 straight = unpremul(source);
            float scan = 0.88 + 0.12 * sin(coord.y * density * 6.2831853);
            float pulse = 1.0 - flicker * (0.5 + 0.5 * sin(time * 17.0));
            float shade = mix(1.0, scan * pulse, strength);
            return half4(clamp(straight.rgb * shade, 0.0, 1.0) * source.a, source.a);
        }
        """.trimIndent(),
    )

    private fun grade(level: Double) = Recipe(
        "AI Cinematic Grade", "color",
        listOf(p("contrast", "Contrast", 1.0 + level * 0.35, 0.5, 1.8), p("saturation", "Saturation", 1.0 + level * 0.25, 0.0, 2.0), p("warmth", "Warmth", 0.12, -1.0, 1.0)),
        """
        uniform shader image;
        uniform float2 size;
        uniform float contrast;
        uniform float saturation;
        uniform float warmth;
        half4 main(float2 coord) {
            half4 source = image.eval(coord);
            half4 straight = unpremul(source);
            float3 color = straight.rgb;
            float luminance = dot(color, float3(0.2126, 0.7152, 0.0722));
            color = mix(float3(luminance), color, saturation);
            color = (color - 0.5) * contrast + 0.5;
            color += float3(warmth * 0.08, warmth * 0.025, -warmth * 0.06);
            return half4(clamp(color, 0.0, 1.0) * source.a, source.a);
        }
        """.trimIndent(),
    )
}
