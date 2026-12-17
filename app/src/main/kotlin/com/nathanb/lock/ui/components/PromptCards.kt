package com.nathanb.lock.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathanb.lock.R
import com.nathanb.lock.ui.theme.IllustrationGreen
import com.nathanb.lock.ui.theme.LockTheme
import com.nathanb.lock.util.InAppPrompt

private const val HEART = "heart"
private val StarYellow = Color(0xFFF5B301)

private val bubbleColor: Color
    @Composable get() = if (LockTheme.isDark) Color(0xFF1F3427) else Color(0xFFE3F3E8)
private val bubbleButtonColor: Color
    @Composable get() = if (LockTheme.isDark) Color(0xFF2E4A38) else Color.White
private val bubbleButtonTextColor: Color
    @Composable get() = if (LockTheme.isDark) LockTheme.colors.primary else IllustrationGreen
private val laterButtonColor: Color
    @Composable get() = if (LockTheme.isDark) Color(0xFF3A3429) else Color(0xFFF0F0F0)

class PromptActions(
    val onSupport: () -> Unit,
    val onSupportLater: () -> Unit,
    val onReview: () -> Unit,
    val onReviewSwiped: () -> Unit,
    val onReviewLater: () -> Unit,
    val onReviewStop: () -> Unit,
)

/** The request shown as a card on the home screen, if any. Swiping it sideways means "later". */
@Composable
fun PromptCard(prompt: InAppPrompt?, actions: PromptActions, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = prompt,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(tween(300)) + slideInVertically(tween(400)) { -it / 4 })
                .togetherWith(fadeOut(tween(200)))
                .using(SizeTransform(clip = false))
        },
        contentAlignment = Alignment.TopCenter,
        label = "promptCard",
    ) { shown ->
        when (shown) {
            InAppPrompt.SUPPORT_CARD -> Swipeable(actions.onSupportLater) { SupportCard(actions) }
            InAppPrompt.REVIEW -> Swipeable(actions.onReviewSwiped) { ReviewCard(actions.onReview) }
            InAppPrompt.REVIEW_STOP -> Swipeable(actions.onReviewLater) { ReviewStopCard(actions) }
            InAppPrompt.SUPPORT_SHEET, null -> Spacer(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Swipeable(onSwipe: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    val state = rememberSwipeToDismissBoxState()
    LaunchedEffect(state.currentValue) {
        if (state.currentValue != SwipeToDismissBoxValue.Settled) currentOnSwipe()
    }
    SwipeToDismissBox(
        state = state,
        backgroundContent = {},
        // A swipe is out of reach with a screen reader: same thing as an action.
        modifier = Modifier.semantics { dismiss { currentOnSwipe(); true } },
        content = content,
    )
}

@Composable
private fun SupportCard(actions: PromptActions) {
    val colors = LockTheme.colors
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (LockTheme.isDark) Modifier else Modifier.shadow(8.dp, shape, spotColor = Color.Black.copy(alpha = 0.4f)))
            .background(colors.cardContainer, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.support_cup),
                contentDescription = null,
                modifier = Modifier.size(64.dp).clip(CircleShape),
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                // The heart is part of the text: it follows the last word when the title wraps.
                Text(
                    text = buildAnnotatedString {
                        append(stringResource(R.string.support_card_title))
                        append("\u00A0")
                        appendInlineContent(HEART, " ")
                    },
                    inlineContent = mapOf(
                        HEART to InlineTextContent(Placeholder(18.sp, 18.sp, PlaceholderVerticalAlign.TextCenter)) {
                            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = colors.primary)
                        },
                    ),
                    fontSize = 16.sp,
                    lineHeight = 21.sp,
                    letterSpacing = (-0.2).sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
                Text(
                    text = stringResource(R.string.support_card_body),
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    letterSpacing = 0.sp,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CardButton(
                text = stringResource(R.string.prompt_later),
                background = laterButtonColor,
                textColor = colors.onSurface,
                fontWeight = FontWeight.SemiBold,
                onClick = actions.onSupportLater,
            )
            CardButton(
                text = stringResource(R.string.support_card_cta),
                background = colors.primary,
                textColor = onPrimaryButton(),
                fontWeight = FontWeight.Bold,
                onClick = actions.onSupport,
            )
        }
    }
}

@Composable
private fun RowScope.CardButton(
    text: String,
    background: Color,
    textColor: Color,
    fontWeight: FontWeight,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, fontSize = 15.sp, fontWeight = fontWeight, color = textColor, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ReviewCard(onReview: () -> Unit) {
    // The whole block is the button: the one inside is only drawn.
    ReviewBubble(Modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onReview)) {
        BubbleText(stringResource(R.string.review_card_body))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bubbleButtonColor, RoundedCornerShape(14.dp))
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(18.dp), tint = StarYellow)
            BubbleButtonText(stringResource(R.string.review_card_cta))
        }
    }
}

@Composable
private fun ReviewStopCard(actions: PromptActions) {
    ReviewBubble {
        BubbleText(stringResource(R.string.review_stop_title))
        BubbleButton(stringResource(R.string.review_stop_cta), bubbleButtonColor, actions.onReviewStop)
        BubbleButton(stringResource(R.string.prompt_later), Color.Transparent, actions.onReviewLater)
    }
}

@Composable
private fun BubbleButton(text: String, background: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) { BubbleButtonText(text) }
}

@Composable
private fun BubbleText(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
        fontWeight = FontWeight.SemiBold,
        color = LockTheme.colors.onSurface,
    )
}

@Composable
private fun BubbleButtonText(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = bubbleButtonTextColor,
        textAlign = TextAlign.Center,
    )
}

/** Hand with a phone, saying what is in the speech bubble. */
@Composable
private fun ReviewBubble(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val background = bubbleColor
    Row(modifier.padding(start = 4.dp, end = 12.dp)) {
        Image(
            painter = painterResource(R.drawable.review_gesture),
            contentDescription = null,
            modifier = Modifier.size(58.dp, 63.dp),
        )
        Spacer(Modifier.width(6.dp))
        Canvas(Modifier.offset(x = 1.dp, y = 28.dp).size(14.dp, 16.dp)) {
            val tip = Path().apply {
                moveTo(size.width, 0f)
                lineTo(0f, size.height / 2)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(tip, background)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 4.dp)
                .background(background, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}
