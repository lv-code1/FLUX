package app.flux.ui.editor

import androidx.annotation.StringRes
import app.flux.R

internal enum class AiEditStyle(
    @StringRes val titleRes: Int,
    @StringRes val guidanceRes: Int,
    val defaultDurationMs: Long,
    val keywords: Set<String>,
) {
    Gaming(R.string.ai_edit_style_gaming, R.string.ai_edit_guide_gaming, 480L,
        setOf("gaming", "gameplay", "cs2", "counter strike", "valorant", "fortnite", "гейминг", "геймплей", "игров", "кс2")),
    AMV(R.string.ai_edit_style_amv, R.string.ai_edit_guide_amv, 650L,
        setOf("amv", "anime", "velocity", "аниме", "амв", "велосити")),
    MusicVideo(R.string.ai_edit_style_music, R.string.ai_edit_guide_music, 550L,
        setOf("music video", "music edit", "beat edit", "музыкальн", "клип под музыку", "под бит", "битовый монтаж")),
    Cinematic(R.string.ai_edit_style_cinematic, R.string.ai_edit_guide_cinematic, 2600L,
        setOf("cinematic", "film look", "movie", "кинош", "кинематограф", "как в кино", "фильм")),
    Vlog(R.string.ai_edit_style_vlog, R.string.ai_edit_guide_vlog, 1500L,
        setOf("vlog", "travel vlog", "youtube vlog", "влог", "блог")),
    ShortForm(R.string.ai_edit_style_short, R.string.ai_edit_guide_short, 500L,
        setOf("shorts", "short form", "reels", "tiktok", "short video", "рилс", "шортс", "тикток", "короткое видео")),
    Tutorial(R.string.ai_edit_style_tutorial, R.string.ai_edit_guide_tutorial, 2800L,
        setOf("tutorial", "how to", "explainer", "гайд", "обучающ", "урок", "инструкц")),
    Podcast(R.string.ai_edit_style_podcast, R.string.ai_edit_guide_podcast, 2300L,
        setOf("podcast", "interview", "talking head", "подкаст", "интервью", "разговор")),
    Documentary(R.string.ai_edit_style_documentary, R.string.ai_edit_guide_documentary, 2400L,
        setOf("documentary", "docu", "эссе", "документаль", "разбор", "история")),
    Travel(R.string.ai_edit_style_travel, R.string.ai_edit_guide_travel, 1800L,
        setOf("travel", "trip", "путешеств", "поездк", "туризм")),
    Product(R.string.ai_edit_style_product, R.string.ai_edit_guide_product, 1300L,
        setOf("product", "commercial", "advert", "обзор продукта", "реклам", "продукт")),
    Sports(R.string.ai_edit_style_sports, R.string.ai_edit_guide_sports, 500L,
        setOf("sports", "football", "basketball", "sport edit", "спорт", "футбол", "баскетбол")),
    Meme(R.string.ai_edit_style_meme, R.string.ai_edit_guide_meme, 550L,
        setOf("meme", "shitpost", "мем", "шитпост", "юмор")),
    Aesthetic(R.string.ai_edit_style_aesthetic, R.string.ai_edit_guide_aesthetic, 1700L,
        setOf("aesthetic", "ambient edit", "lofi", "эстетич", "атмосферн", "лоуфай")),
    Dynamic(R.string.ai_edit_style_dynamic, R.string.ai_edit_guide_dynamic, 420L,
        setOf("fast edit", "dynamic edit", "динамичный монтаж", "быстрый эдит", "энергичный монтаж")),
    Mixed(R.string.ai_edit_style_mixed, R.string.ai_edit_guide_mixed, 1100L,
        setOf("mix styles", "mixed style", "mixed styles", "blend styles", "combine styles", "blend", "combine", "mix", "смешай", "смешать", "объедини", "объединить", "сочетай", "сочетать", "микс", "смешанный монтаж")),
    Balanced(R.string.ai_edit_style_balanced, R.string.ai_edit_guide_balanced, 1200L, emptySet()),
}

internal enum class AiEditReplyKind { Help, Plan }

internal data class AiEditReply(
    val kind: AiEditReplyKind,
    val style: AiEditStyle? = null,
    val durationMs: Long? = null,
)

internal object AiEditPlanner {
    fun durationMs(prompt: String): Long? {
        SmartTimelinePlanner.durationMs(prompt)?.let { return it }
        return styleFor(prompt.trim().lowercase())?.defaultDurationMs
    }

    fun reply(
        command: String,
        previousStyle: AiEditStyle? = null,
        previousDurationMs: Long? = null,
    ): AiEditReply {
        val text = command.trim().lowercase()
        if (text.isEmpty() || isHelpRequest(text)) return AiEditReply(AiEditReplyKind.Help)

        val detectedStyle = styleFor(text)
        val style = detectedStyle ?: previousStyle ?: AiEditStyle.Balanced
        val explicitDuration = SmartTimelinePlanner.durationMs(text)
        val duration = when {
            explicitDuration != null -> explicitDuration
            isFaster(text) -> ((previousDurationMs ?: style.defaultDurationMs) * 0.75)
                .toLong().coerceIn(150L, 10_000L)
            isSlower(text) -> ((previousDurationMs ?: style.defaultDurationMs) * 1.35)
                .toLong().coerceIn(150L, 10_000L)
            detectedStyle != null || previousDurationMs == null -> style.defaultDurationMs
            else -> previousDurationMs
        }
        return AiEditReply(AiEditReplyKind.Plan, style, duration)
    }

    private fun styleFor(text: String): AiEditStyle? {
        if (AiEditStyle.Mixed.keywords.any(text::contains)) return AiEditStyle.Mixed
        return AiEditStyle.values().firstOrNull { style -> style.keywords.any(text::contains) }
    }

    private fun isHelpRequest(text: String): Boolean =
        listOf("help", "what can you do", "what styles", "show styles", "что ты умеешь", "что умеешь",
            "какие стили", "помощь", "как работает", "как пользоваться").any(text::contains)

    private fun isFaster(text: String): Boolean =
        listOf("faster", "quicker", "speed up", "быстрее", "ускорь", "ускорить", "динамичнее").any(text::contains)

    private fun isSlower(text: String): Boolean =
        listOf("slower", "slow down", "more slowly", "медленнее", "помедленнее", "плавнее", "спокойнее").any(text::contains)
}
