package com.nathanb.lock.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathanb.lock.R
import com.nathanb.lock.ui.theme.IllustrationBackground
import com.nathanb.lock.ui.theme.LockTheme

private const val SUPPORT_URL = "https://ko-fi.com/nathanpmdev"

/** Opens the support (Ko-fi) page. */
fun openSupportPage(context: Context) {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_URL)))
}

private val SCENE_HEIGHT = 240.dp
private val SCENE_HEIGHT_SMALL = 180.dp
private const val SMALL_SCREEN_DP = 760

// Measured on the full-size scene; the small one scales them down.
private val IMAGE_WIDTH = 237.dp
private val IMAGE_HEIGHT = 291.dp
private val IMAGE_OVERHANG = 64.dp

/**
 * "A coffee for Nathan?": the first support request, also behind the Support button.
 * The illustration sticks out above the sheet, so the sheet itself is transparent and the
 * visible panel is drawn lower inside it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportSheet(onSupport: () -> Unit, onDismiss: () -> Unit) {
    val colors = LockTheme.colors
    val isDark = LockTheme.isDark
    val sceneHeight =
        if (LocalConfiguration.current.screenHeightDp < SMALL_SCREEN_DP) SCENE_HEIGHT_SMALL else SCENE_HEIGHT
    val scale = sceneHeight / SCENE_HEIGHT
    val overhang = IMAGE_OVERHANG * scale

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Transparent,
        shape = RectangleShape,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = if (isDark) 0.7f else 0.6f),
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Box(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            // Looks like the area around the sheet, so it closes it too.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(overhang)
                    .clickable(interactionSource = null, indication = null, onClick = onDismiss)
                    .clearAndSetSemantics {},
            )
            Column(
                modifier = Modifier
                    .padding(top = overhang)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                    .background(if (isDark) colors.surfaceContainer else colors.surface),
            ) {
                Spacer(Modifier.fillMaxWidth().height(sceneHeight).background(IllustrationBackground))
                SupportSheetText(onSupport = onSupport, onDismiss = onDismiss)
            }
            Image(
                painter = painterResource(R.drawable.support_nathan),
                contentDescription = null,
                modifier = Modifier.size(IMAGE_WIDTH * scale, IMAGE_HEIGHT * scale),
            )
        }
    }
}

@Composable
private fun SupportSheetText(onSupport: () -> Unit, onDismiss: () -> Unit) {
    val colors = LockTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.support_sheet_title),
            fontSize = 28.sp,
            lineHeight = 34.sp,
            letterSpacing = (-0.6).sp,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.support_sheet_body),
            fontSize = 16.sp,
            lineHeight = 23.sp,
            letterSpacing = 0.sp,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.support_sheet_thanks),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant,
            )
            Icon(
                Icons.Rounded.Favorite,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = colors.primary,
            )
        }
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Button(
                onClick = onSupport,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = onPrimaryButton(),
                ),
            ) {
                Text(stringResource(R.string.support_sheet_cta), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant),
            ) {
                Text(stringResource(R.string.prompt_later), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** White is hard to read on the light green of the dark theme. */
@Composable
internal fun onPrimaryButton(): Color = if (LockTheme.isDark) LockTheme.colors.surface else Color.White
