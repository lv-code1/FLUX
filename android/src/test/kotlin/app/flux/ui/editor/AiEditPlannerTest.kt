package app.flux.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiEditPlannerTest {
    @Test fun recognizesDifferentEditingGenres() {
        assertEquals(AiEditStyle.Gaming, AiEditPlanner.reply("сделай игровой монтаж CS2").style)
        assertEquals(AiEditStyle.AMV, AiEditPlanner.reply("anime velocity AMV").style)
        assertEquals(AiEditStyle.Cinematic, AiEditPlanner.reply("cinematic film look").style)
        assertEquals(AiEditStyle.Tutorial, AiEditPlanner.reply("сделай обучающий ролик").style)
        assertEquals(AiEditStyle.Documentary, AiEditPlanner.reply("документальный разбор").style)
    }

    @Test fun mixedStylesAreDetectedBeforeIndividualGenres() {
        assertEquals(AiEditStyle.Mixed, AiEditPlanner.reply("смешай кинематографичный стиль и игровой монтаж").style)
        assertEquals(AiEditStyle.Mixed, AiEditPlanner.reply("объедини атмосферное вступление и динамичный финал").style)
        assertEquals(AiEditStyle.Mixed, AiEditPlanner.reply("combine an aesthetic intro with a fast finale").style)
    }

    @Test fun acceptsExplicitDurationAndDecimalComma() {
        val reply = AiEditPlanner.reply("делай каждый слой по 1,25 секунды")
        assertEquals(1250L, reply.durationMs)
    }

    @Test fun followUpCanMakeCurrentStyleFasterOrSlower() {
        val faster = AiEditPlanner.reply("быстрее", AiEditStyle.Gaming, 480L)
        val slower = AiEditPlanner.reply("медленнее", AiEditStyle.Gaming, 480L)
        assertEquals(AiEditStyle.Gaming, faster.style)
        assertEquals(360L, faster.durationMs)
        assertEquals(648L, slower.durationMs)
    }

    @Test fun helpRequestDoesNotCreateATimelinePlan() {
        val reply = AiEditPlanner.reply("Какие стили ты умеешь?")
        assertEquals(AiEditReplyKind.Help, reply.kind)
        assertNull(reply.durationMs)
        assertNull(reply.style)
    }

    @Test fun emptyOrUnrecognizedRequestsStayOnSafeBalancedDefault() {
        assertEquals(AiEditReplyKind.Help, AiEditPlanner.reply(" ").kind)
        assertEquals(AiEditStyle.Balanced, AiEditPlanner.reply("сделай монтаж").style)
        assertEquals(1200L, AiEditPlanner.reply("сделай монтаж").durationMs)
    }
}
