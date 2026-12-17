package com.nathanb.lock.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified

private const val SHRINK_STEP = 0.04f
private const val MIN_SCALE = 0.4f

/**
 * Large centered title whose lines are the ones written in the string: the font shrinks until
 * each of them fits the width, instead of breaking in the middle of a word.
 */
@Composable
fun FitLinesText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val fullStyle = LocalTextStyle.current.merge(style).copy(textAlign = TextAlign.Center)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val maxWidth = constraints.maxWidth
        val fitted = remember(text, fullStyle, maxWidth, measurer) {
            val lines = text.lines()
            val scale = largestFittingScale { scale ->
                val candidate = fullStyle.scaledBy(scale)
                lines.all { measurer.measure(it, candidate, softWrap = false, maxLines = 1).size.width <= maxWidth }
            }
            fullStyle.scaledBy(scale)
        }
        Text(text = text, style = fitted, color = color)
    }
}

/** The first scale that [fits], from full size down to [MIN_SCALE], where wrapping is accepted. */
internal fun largestFittingScale(fits: (Float) -> Boolean): Float =
    generateSequence(0) { it + 1 }
        .map { 1f - it * SHRINK_STEP }
        .takeWhile { it > MIN_SCALE }
        .firstOrNull(fits)
        ?: MIN_SCALE

private fun TextStyle.scaledBy(scale: Float): TextStyle = copy(
    fontSize = fontSize.scaledBy(scale),
    lineHeight = lineHeight.scaledBy(scale),
    letterSpacing = letterSpacing.scaledBy(scale),
)

/** Multiplying an unspecified unit throws. */
private fun TextUnit.scaledBy(scale: Float): TextUnit = if (isSpecified) this * scale else this
