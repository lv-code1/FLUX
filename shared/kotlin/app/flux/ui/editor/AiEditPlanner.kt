package app.flux.ui.editor

// Offline rule-based baseline; no network or model inference.
internal object AiEditPlanner {
    fun durationMs(prompt: String): Long? {
        SmartTimelinePlanner.durationMs(prompt)?.let { return it }
        val text = prompt.trim().lowercase()
        return when {
            listOf("fast", "dynamic", "быстр", "динамич", "эдит").any { it in text } -> 350L
            listOf("cinematic", "кино", "плавн").any { it in text } -> 2500L
            listOf("vlog", "youtube", "влог", "ютуб").any { it in text } -> 1500L
            else -> null
        }
    }
}
