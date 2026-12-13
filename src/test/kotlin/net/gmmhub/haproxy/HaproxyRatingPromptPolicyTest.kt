package net.gmmhub.haproxy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

class HaproxyRatingPromptPolicyTest {
    private val start = Instant.parse("2026-01-01T10:00:00Z")
    private val startDay = LocalDate.parse("2026-01-01")
    private val settled = Duration.ofMinutes(30)

    @Test
    fun `counts each day once`() {
        var state = RatingPromptPolicy.recordUse(RatingState(), start, startDay)
        state = RatingPromptPolicy.recordUse(state, start.plusSeconds(60), startDay)

        assertEquals(1, state.useDays)
        assertEquals(start, state.firstUseAt)
    }

    @Test
    fun `waits for five days of use and two weeks`() {
        assertFalse(prompt(usedOn(5), start.plus(Duration.ofDays(13))))
        assertTrue(prompt(usedOn(5), start.plus(Duration.ofDays(14))))
        assertFalse(prompt(usedOn(4), start.plus(Duration.ofDays(30))))
    }

    @Test
    fun `never in the first session, twice in one, or while the IDE starts`() {
        val now = start.plus(Duration.ofDays(20))

        assertFalse(RatingPromptPolicy.shouldPrompt(usedOn(5), isFirstSession = true, promptedThisSession = false, sessionAge = settled, now = now))
        assertFalse(RatingPromptPolicy.shouldPrompt(usedOn(5), isFirstSession = false, promptedThisSession = true, sessionAge = settled, now = now))
        assertFalse(RatingPromptPolicy.shouldPrompt(usedOn(5), isFirstSession = false, promptedThisSession = false, sessionAge = Duration.ofMinutes(9), now = now))
    }

    @Test
    fun `later snoozes and the second prompt is the last`() {
        var now = start.plus(Duration.ofDays(20))
        var state = RatingPromptPolicy.applyAnswer(usedOn(5), RatingAnswer.LATER, now)

        assertFalse(prompt(state, now.plus(Duration.ofDays(29))))
        now = now.plus(Duration.ofDays(30))
        assertTrue(prompt(state, now))

        state = RatingPromptPolicy.applyAnswer(state, RatingAnswer.DISMISSED, now)
        assertFalse(prompt(state, now.plus(Duration.ofDays(365))))
    }

    @Test
    fun `rate, star and never stop for good`() {
        val now = start.plus(Duration.ofDays(20))
        for (answer in listOf(RatingAnswer.RATE, RatingAnswer.STAR, RatingAnswer.NEVER)) {
            val state = RatingPromptPolicy.applyAnswer(usedOn(5), answer, now)
            assertTrue(state.done)
            assertFalse(prompt(state, now.plus(Duration.ofDays(365))))
        }
    }

    private fun prompt(state: RatingState, now: Instant) =
        RatingPromptPolicy.shouldPrompt(state, isFirstSession = false, promptedThisSession = false, sessionAge = settled, now = now)

    private fun usedOn(days: Int): RatingState = (0 until days).fold(RatingState()) { state, day ->
        RatingPromptPolicy.recordUse(state, start.plus(Duration.ofDays(day.toLong())), startDay.plusDays(day.toLong()))
    }
}
