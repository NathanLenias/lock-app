package com.nathanb.lock.ui.screens.onboarding

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathanb.lock.R
import com.nathanb.lock.ui.theme.LightLockColors
import com.nathanb.lock.ui.theme.LocalIsDark
import com.nathanb.lock.ui.theme.LocalLockColors
import com.nathanb.lock.ui.theme.LockTheme

/** The illustrations are drawn for this background: same in the light and dark themes. */
private val SceneBackground = Color(0xFFDDEFE3)
private val SceneGreen = Color(0xFF1B7A43)

/** A two-line title and a four-line text: titles start at the same height on the three pages. */
private val STEP_TEXT_MIN_HEIGHT = 170.dp

@Composable
internal fun ScanStepPage(motion: PageMotion, onNext: () -> Unit) {
    IllustratedPage(
        title = stringResource(R.string.onboarding_scan_title),
        description = stringResource(R.string.onboarding_scan_desc),
        motion = motion,
        onNext = onNext,
    ) {
        BubbleScene(R.drawable.onboarding_scan) {
            StatusBubble(
                icon = Icons.Outlined.Lock,
                text = stringResource(R.string.onboarding_scan_bubble),
                background = LockTheme.colors.lockedPrimary,
                iconTint = Color.White,
                textColor = Color.White,
                modifier = Modifier.startAtFraction(0.5f).popIn(motion.isInPlace),
            )
        }
    }
}

@Composable
internal fun MomentStepPage(motion: PageMotion, onNext: () -> Unit) {
    IllustratedPage(
        title = stringResource(R.string.onboarding_moment_title),
        description = stringResource(R.string.onboarding_moment_desc),
        motion = motion,
        onNext = onNext,
    ) {
        BubbleScene(R.drawable.onboarding_moment) {
            StatusBubble(
                icon = Icons.Outlined.Timer,
                text = stringResource(R.string.onboarding_moment_bubble),
                background = Color.White,
                iconTint = SceneGreen,
                textColor = LockTheme.colors.onSurface,
                modifier = Modifier.startAtFraction(0.72f).popIn(motion.isInPlace),
            )
        }
    }
}

@Composable
internal fun StepsStepPage(motion: PageMotion, onNext: () -> Unit) {
    IllustratedPage(
        title = stringResource(R.string.onboarding_steps_title),
        description = stringResource(R.string.onboarding_steps_desc),
        motion = motion,
        onNext = onNext,
    ) {
        Box(Modifier.aspectRatio(STEPS_IMAGE_WIDTH / STEPS_IMAGE_HEIGHT)) {
            Image(
                painter = painterResource(R.drawable.onboarding_steps),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
            FootstepsToTag(walking = motion.isInPlace, Modifier.fillMaxSize())
        }
    }
}

/**
 * Illustration on top, text and CTA below. The text keeps its size and scrolls past a share
 * of the height, the illustration takes what is left: the CTA stays reachable at any font
 * scale. In landscape the illustration sits on the left.
 */
@Composable
private fun IllustratedPage(
    title: String,
    description: String,
    motion: PageMotion,
    onNext: () -> Unit,
    scene: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalLockColors provides LightLockColors,
        LocalIsDark provides false,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(SceneBackground)
                .statusBarsPadding(),
        ) {
            if (maxWidth > maxHeight) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 64.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f).fillMaxHeight().then(motion.scene()), contentAlignment = Alignment.Center) { scene() }
                    Column(Modifier.weight(1f)) {
                        StepText(title, description, Modifier.weight(1f, fill = false).then(motion.text()))
                        Spacer(Modifier.height(20.dp))
                        OnboardingButton(text = stringResource(R.string.onboarding_continue), onClick = onNext)
                    }
                }
            } else {
                val maxTextHeight = maxHeight * 0.45f
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .then(motion.scene())
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { scene() }
                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .padding(horizontal = 32.dp),
                    ) {
                        StepText(
                            title,
                            description,
                            Modifier
                                .heightIn(min = minOf(STEP_TEXT_MIN_HEIGHT, maxTextHeight), max = maxTextHeight)
                                .then(motion.text()),
                        )
                        Spacer(Modifier.height(28.dp))
                        OnboardingButton(text = stringResource(R.string.onboarding_continue), onClick = onNext)
                        Spacer(Modifier.height(72.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun StepText(title: String, description: String, modifier: Modifier = Modifier) {
    val colors = LockTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            fontSize = 29.sp,
            lineHeight = 33.sp,
            letterSpacing = (-0.5).sp,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
        )
        Text(
            text = description,
            fontSize = 16.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurfaceVariant,
        )
    }
}

/** The illustration with room above it for a [bubble] that overlaps its top edge. */
@Composable
private fun BubbleScene(@DrawableRes image: Int, bubble: @Composable BoxScope.() -> Unit) {
    Box(Modifier.aspectRatio(365f / 422f)) {
        Image(
            painter = painterResource(image),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .aspectRatio(365f / 368f),
            contentScale = ContentScale.Fit,
        )
        bubble()
    }
}

@Composable
private fun StatusBubble(
    icon: ImageVector,
    text: String,
    background: Color,
    iconTint: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .shadow(8.dp, shape)
            .background(background, shape)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = iconTint)
        Text(text = text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = textColor, maxLines = 1)
    }
}

/**
 * Starts at [fraction] of the parent's width, pulled back when a longer translation would
 * overflow. The bubble is decorative: too wide for the scene (huge font on a small screen),
 * it is left out rather than cut.
 */
private fun Modifier.startAtFraction(fraction: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val room = constraints.maxWidth - placeable.width
    layout(constraints.maxWidth, placeable.height) {
        if (room >= 0) placeable.place((constraints.maxWidth * fraction).toInt().coerceAtMost(room), 0)
    }
}

// Mockup coordinates of the path from the sofa to the tag, in a 389 x 353.3 illustration.
private const val STEPS_IMAGE_WIDTH = 389f
private const val STEPS_IMAGE_HEIGHT = 353.3f
private val FOOTSTEPS = listOf(
    Offset(170.7f, 229.6f) to 10f,
    Offset(187.1f, 226.1f) to 9.7f,
    Offset(202.7f, 222.5f) to 9.4f,
    Offset(217.5f, 216.7f) to 9.1f,
    Offset(230.2f, 207.9f) to 8.8f,
    Offset(239.9f, 197.4f) to 8.5f,
    Offset(245.2f, 185.7f) to 8.2f,
)
private const val FOOTSTEP_FLATTENING = 0.62f

private const val WALK_DURATION_MS = 900

/** Draws the path step by step once [walking], then the waves of the tag it leads to. */
@Composable
private fun FootstepsToTag(walking: Boolean, modifier: Modifier = Modifier) {
    // One unit per footstep, one more for the waves.
    val walked by animateFloatAsState(
        targetValue = if (walking) FOOTSTEPS.size + 1f else 0f,
        animationSpec = if (walking) tween(WALK_DURATION_MS, delayMillis = 150, easing = LinearEasing) else snap(),
        label = "footsteps",
    )
    Canvas(modifier) {
        val unit = size.width / STEPS_IMAGE_WIDTH
        FOOTSTEPS.forEachIndexed { index, (position, width) ->
            drawOval(
                color = SceneGreen,
                alpha = (walked - index).coerceIn(0f, 1f),
                topLeft = position * unit,
                size = Size(width, width * FOOTSTEP_FLATTENING) * unit,
            )
        }
        val waves = (walked - FOOTSTEPS.size).coerceIn(0f, 1f)
        val wave = Stroke(width = 1.6f * unit)
        drawOval(Color.White.copy(alpha = 0.9f * waves), Offset(230.4f, 82.7f) * unit, Size(17.2f, 20f) * unit, style = wave)
        drawOval(Color.White.copy(alpha = 0.5f * waves), Offset(226.1f, 77.7f) * unit, Size(25.8f, 30f) * unit, style = wave)
    }
}
