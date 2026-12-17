package com.nathanb.lock.util

/** What the home screen can ask for. One request at a time. */
enum class PromptKind { SUPPORT, REVIEW }

/** How a request is presented. */
enum class InAppPrompt(val kind: PromptKind) {
    /** The very first support request: a bottom sheet. */
    SUPPORT_SHEET(PromptKind.SUPPORT),

    /** The following ones: a card on the home screen. */
    SUPPORT_CARD(PromptKind.SUPPORT),
    REVIEW(PromptKind.REVIEW),

    /** The review card was swiped away twice: offer to stop asking. */
    REVIEW_STOP(PromptKind.REVIEW),
}

/** Persisted state of the requests. Session counts leave cancelled sessions out. */
data class PromptState(
    /** Session count from which the next request of each kind is due. [NEVER] for none. */
    val supportThreshold: Int = SupportPrompt.FIRST_THRESHOLD,
    val reviewThreshold: Int = InAppPrompts.FIRST_REVIEW,
    val reviewSwipes: Int = 0,
    /** Last request shown, when, and at which session count. */
    val lastKind: PromptKind? = null,
    val lastAtMs: Long = 0L,
    val lastCount: Int = 0,
    /** The last request shown has not been answered yet. */
    val isOpen: Boolean = false,
    /** The last session used an emergency unlock: not the moment to ask for anything. */
    val afterEmergency: Boolean = false,
) {
    companion object {
        const val NEVER = Int.MAX_VALUE
    }
}

/**
 * When to ask for support and for a review: at most one request a week, each kind in turn when
 * both are due. An unanswered request stays until the next completed session.
 * Support milestones live in [SupportPrompt].
 *
 * Google never tells an app whether the user left a review: tapping the button is the only
 * signal, and it ends the requests for good.
 */
object InAppPrompts {
    const val FIRST_REVIEW = 5
    const val REVIEW_INTERVAL = 20
    const val MIN_GAP_MS = 7 * 24 * 60 * 60 * 1000L

    private const val SWIPES_BEFORE_STOP = 2

    fun current(state: PromptState, sessions: Int, nowMs: Long): InAppPrompt? {
        if (state.isOpen && state.lastKind != null && state.lastCount == sessions) {
            return state.presentation(state.lastKind)
        }
        if (state.afterEmergency) return null
        // A negative gap means the clock was set back: never wait on a date in the future.
        if (nowMs - state.lastAtMs in 0 until MIN_GAP_MS) return null
        val supportDue = sessions >= state.supportThreshold
        val reviewDue = sessions >= state.reviewThreshold
        val kind = when {
            supportDue && reviewDue ->
                if (state.lastKind == PromptKind.SUPPORT) PromptKind.REVIEW else PromptKind.SUPPORT
            supportDue -> PromptKind.SUPPORT
            reviewDue -> PromptKind.REVIEW
            else -> return null
        }
        // Two swipes only lead to the question right away, not on a later visit.
        return if (kind == PromptKind.REVIEW) InAppPrompt.REVIEW else state.presentation(kind)
    }

    /** To call once the request is on screen. An ignored review counts as asked, not as swiped. */
    fun shown(state: PromptState, kind: PromptKind, sessions: Int, nowMs: Long): PromptState {
        if (state.isOpen && state.lastKind == kind && state.lastCount == sessions) return state
        val opened = state.copy(lastKind = kind, lastAtMs = nowMs, lastCount = sessions, isOpen = true)
        return if (kind == PromptKind.REVIEW) {
            opened.copy(
                reviewThreshold = sessions + REVIEW_INTERVAL,
                reviewSwipes = state.reviewSwipes.coerceAtMost(SWIPES_BEFORE_STOP - 1),
            )
        } else {
            opened
        }
    }

    fun supportDeclined(state: PromptState, sessions: Int, nowMs: Long): PromptState =
        state.copy(supportThreshold = SupportPrompt.nextAfterDecline(sessions)).answered(PromptKind.SUPPORT, nowMs)

    /** The support page was opened, from a request or from the Support button. */
    fun supportGiven(state: PromptState, sessions: Int, nowMs: Long): PromptState =
        state.copy(supportThreshold = SupportPrompt.nextAfterSupport(sessions)).answered(PromptKind.SUPPORT, nowMs)

    /** First swipe: later. Second one: the request stays open as [InAppPrompt.REVIEW_STOP]. */
    fun reviewSwiped(state: PromptState, nowMs: Long): PromptState {
        val swiped = state.copy(reviewSwipes = state.reviewSwipes + 1)
        return if (swiped.reviewSwipes >= SWIPES_BEFORE_STOP) swiped else swiped.answered(PromptKind.REVIEW, nowMs)
    }

    /** "Later" to the question: the next swipe asks it again. */
    fun reviewKept(state: PromptState, nowMs: Long): PromptState =
        state.copy(reviewSwipes = SWIPES_BEFORE_STOP - 1).answered(PromptKind.REVIEW, nowMs)

    /** Store page opened, or no more requests wanted. */
    fun reviewEnded(state: PromptState, nowMs: Long): PromptState =
        state.copy(reviewThreshold = PromptState.NEVER).answered(PromptKind.REVIEW, nowMs)

    private fun PromptState.answered(kind: PromptKind, nowMs: Long): PromptState =
        copy(lastKind = kind, lastAtMs = nowMs, isOpen = false)

    private fun PromptState.presentation(kind: PromptKind): InAppPrompt = when (kind) {
        PromptKind.SUPPORT ->
            if (supportThreshold <= SupportPrompt.FIRST_THRESHOLD) InAppPrompt.SUPPORT_SHEET else InAppPrompt.SUPPORT_CARD
        PromptKind.REVIEW ->
            if (reviewSwipes >= SWIPES_BEFORE_STOP) InAppPrompt.REVIEW_STOP else InAppPrompt.REVIEW
    }
}
