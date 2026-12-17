package com.nathanb.lock.ui.screens.onboarding

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Moves the parts of a page at their own pace while the pager scrolls. The illustrated pages
 * share one background: without this, nothing shows where a page ends and the next one starts.
 */
internal class PageMotion(
    private val pagerState: PagerState,
    private val page: Int,
) {
    /** 0 when the page is in place, 1 once it has left to the left, -1 while it waits on the right. */
    private val offset: Float
        get() = (pagerState.currentPage - page + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)

    val isInPlace by derivedStateOf { abs(offset) < IN_PLACE_OFFSET }

    /** The illustration recedes and fades: the furthest layer. */
    fun scene() = Modifier.graphicsLayer {
        val distance = abs(offset)
        scaleX = 1f - distance * 0.25f
        scaleY = scaleX
        alpha = 1f - distance
        translationX = offset * size.width * 0.2f
    }

    /** The text runs ahead of the page: the closest layer. */
    fun text() = Modifier.graphicsLayer {
        alpha = (1f - abs(offset) * 1.4f).coerceAtLeast(0f)
        translationX = -offset * size.width * 0.4f
    }

    private companion object {
        const val IN_PLACE_OFFSET = 0.3f
    }
}

@Composable
internal fun rememberPageMotion(pagerState: PagerState, page: Int): PageMotion =
    remember(pagerState, page) { PageMotion(pagerState, page) }

/** Pops the content in with a light bounce when [visible] turns true. */
@Composable
internal fun Modifier.popIn(visible: Boolean): Modifier {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "popIn",
    )
    return graphicsLayer {
        scaleX = 0.5f + 0.5f * progress
        scaleY = scaleX
        alpha = progress.coerceIn(0f, 1f)
    }
}

private val DOT_SIZE = 8.dp
private val DOT_ACTIVE_WIDTH = 24.dp
private val DOT_GAP = 8.dp

/** Page dots: the active one is a pill that stretches from dot to dot along with the finger. */
@Composable
internal fun PagerDots(
    pagerState: PagerState,
    count: Int,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.width((DOT_SIZE + DOT_GAP) * (count - 1) + DOT_ACTIVE_WIDTH).height(DOT_SIZE)) {
        val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
        var x = 0f
        repeat(count) { index ->
            val proximity = (1f - abs(position - index)).coerceIn(0f, 1f)
            val width = DOT_SIZE.toPx() + (DOT_ACTIVE_WIDTH - DOT_SIZE).toPx() * proximity
            drawRoundRect(
                color = lerp(inactiveColor, activeColor, proximity),
                topLeft = Offset(x, 0f),
                size = Size(width, size.height),
                cornerRadius = CornerRadius(size.height / 2),
            )
            x += width + DOT_GAP.toPx()
        }
    }
}
