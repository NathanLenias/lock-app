package com.nathanb.lock.util

import com.nathanb.lock.util.InAppPrompts.MIN_GAP_MS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InAppPromptsTest {

    private val start = 1_800_000_000_000L

    private fun PromptState.at(sessions: Int, nowMs: Long = start) = InAppPrompts.current(this, sessions, nowMs)

    @Test
    fun `first request is the support sheet after three sessions`() {
        assertNull(PromptState().at(2))
        assertEquals(InAppPrompt.SUPPORT_SHEET, PromptState().at(3))
    }

    @Test
    fun `later support requests are cards`() {
        val state = InAppPrompts.supportDeclined(PromptState(), sessions = 3, nowMs = start)
            .copy(reviewThreshold = PromptState.NEVER)
        assertNull(state.at(9, start + MIN_GAP_MS))
        assertEquals(InAppPrompt.SUPPORT_CARD, state.at(10, start + MIN_GAP_MS))
    }

    @Test
    fun `at most one request a week`() {
        val state = InAppPrompts.supportDeclined(PromptState(), sessions = 3, nowMs = start)
        assertNull(state.at(30, start + MIN_GAP_MS - 1))
        assertEquals(InAppPrompt.REVIEW, state.at(30, start + MIN_GAP_MS))
    }

    @Test
    fun `both due, the kinds take turns`() {
        assertEquals(InAppPrompt.REVIEW, PromptState(lastKind = PromptKind.SUPPORT).at(50))
        assertEquals(InAppPrompt.SUPPORT_SHEET, PromptState(lastKind = PromptKind.REVIEW).at(50))
    }

    @Test
    fun `a request stays until the next completed session`() {
        val state = InAppPrompts.shown(PromptState(), PromptKind.SUPPORT, sessions = 3, nowMs = start)
        assertEquals(InAppPrompt.SUPPORT_SHEET, state.at(3, start + 1000))
        assertNull(state.at(4, start + 1000))
        // Nobody answered: the same request is due again once the week is over.
        assertEquals(PromptState().supportThreshold, state.supportThreshold)
    }

    @Test
    fun `an ignored review comes back twenty sessions later, without counting as a swipe`() {
        val state = InAppPrompts.shown(PromptState(supportThreshold = PromptState.NEVER), PromptKind.REVIEW, 5, start)
        assertNull(state.at(24, start + MIN_GAP_MS))
        assertEquals(InAppPrompt.REVIEW, state.at(25, start + MIN_GAP_MS))
        assertEquals(0, state.reviewSwipes)
    }

    @Test
    fun `second swipe asks whether to stop`() {
        val noSupport = PromptState(supportThreshold = PromptState.NEVER)
        val once = InAppPrompts.reviewSwiped(InAppPrompts.shown(noSupport, PromptKind.REVIEW, 5, start), start)
        assertNull(once.at(5))

        val later = start + MIN_GAP_MS
        val twice = InAppPrompts.reviewSwiped(InAppPrompts.shown(once, PromptKind.REVIEW, 25, later), later)
        assertEquals(InAppPrompt.REVIEW_STOP, twice.at(25, later))

        val kept = InAppPrompts.reviewKept(twice, later)
        assertNull(kept.at(25, later))
        assertEquals(InAppPrompt.REVIEW, kept.at(45, later + MIN_GAP_MS))

        assertNull(InAppPrompts.reviewEnded(twice, later).at(1000, later + MIN_GAP_MS))
    }

    @Test
    fun `an ignored stop question starts again from the review card`() {
        val state = PromptState(supportThreshold = PromptState.NEVER, reviewSwipes = 2, reviewThreshold = 45)
        assertEquals(InAppPrompt.REVIEW, state.at(45))
        assertEquals(InAppPrompt.REVIEW, InAppPrompts.shown(state, PromptKind.REVIEW, 45, start).at(45))
    }

    @Test
    fun `supporting gives twenty quiet sessions`() {
        val state = InAppPrompts.supportGiven(PromptState(reviewThreshold = PromptState.NEVER), 3, start)
        assertNull(state.at(22, start + MIN_GAP_MS))
        assertEquals(InAppPrompt.SUPPORT_CARD, state.at(23, start + MIN_GAP_MS))
    }

    @Test
    fun `nothing after an emergency unlock`() {
        assertNull(PromptState(afterEmergency = true).at(10))
    }

    @Test
    fun `a clock set back does not silence the requests`() {
        assertEquals(InAppPrompt.SUPPORT_SHEET, PromptState(lastAtMs = start + MIN_GAP_MS * 100).at(3))
    }
}
