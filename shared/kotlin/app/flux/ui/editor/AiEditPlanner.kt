package app.flux.ui.editor

/**
 * Offline AI Edit baseline. Explicit durations win; style words map to conservative
 * per-clip timings while the regular timeline remains fully editable.
 */
internal object AiEditPlanner {
    fun durationMs(prompt: String): Long? {
        SmartTimelinePlanner.durationMs(prompt)?.let { return it }
        val text = prompt.trim().lowercase()
        return when {
            listOf("fast", "dynamic", "beat edit", "velocity", "быстр", "динамич", "эдит", "бит").any { it in text } -> 350L
            listOf("reel", "shorts", "tiktok", "рилс", "шортс").any { it in text } -> 500L
            listOf("cinematic", "film", "кино", "плавн", "фильм").any { it in text } -> 2500L
            listOf("vlog", "youtube", "влог", "ютуб", "блог").any { it in text } -> 1500L
            else -> null
        }
    }
}
