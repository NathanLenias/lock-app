package com.nathanb.lock.ui.screens.settings

import android.icu.text.DateFormat
import androidx.annotation.ArrayRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathanb.lock.BuildConfig
import com.nathanb.lock.R
import com.nathanb.lock.ui.components.FitLinesText
import com.nathanb.lock.ui.theme.LockTheme
import com.nathanb.lock.util.RELEASE_HISTORY
import com.nathanb.lock.util.Release
import java.time.ZoneId
import java.util.Date

@Composable
fun UpdateHistoryScreen(onBack: () -> Unit) {
    val colors = LockTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val dateFormat = remember(locale) { DateFormat.getInstanceForSkeleton("yMMMMd", locale) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(54.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.primary,
                )
            }
            FitLinesText(
                text = stringResource(R.string.settings_history),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                ),
                color = colors.onSurface,
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(RELEASE_HISTORY, key = { it.version }) { release ->
                val start = release.date.atStartOfDay(ZoneId.systemDefault()).toInstant()
                ReleaseCard(release, date = dateFormat.format(Date.from(start)))
            }
        }
    }
}

@Composable
private fun ReleaseCard(release: Release, date: String) {
    val colors = LockTheme.colors
    SettingsCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = release.version,
                        modifier = Modifier.semantics { heading() },
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                    Text(text = date, fontSize = 13.sp, color = colors.onSurfaceVariant)
                }
                if (release.version == BuildConfig.VERSION_NAME) InstalledBadge()
            }
            release.news?.let { ReleaseSection(R.string.history_new, it, colors.primary) }
            release.fixes?.let { ReleaseSection(R.string.history_fixes, it, colors.onSurfaceVariant.copy(alpha = 0.5f)) }
        }
    }
}

@Composable
private fun InstalledBadge() {
    val colors = LockTheme.colors
    Text(
        text = stringResource(R.string.history_installed),
        modifier = Modifier
            .background(colors.primary.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (LockTheme.isDark) colors.primary else colors.onSurface,
    )
}

@Composable
private fun ReleaseSection(titleRes: Int, @ArrayRes itemsRes: Int, dotColor: Color) {
    val colors = LockTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(titleRes),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onSurfaceVariant,
        )
        stringArrayResource(itemsRes).forEach { item ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.padding(top = 7.dp).size(6.dp).background(dotColor, CircleShape))
                Text(
                    text = item,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    letterSpacing = 0.sp,
                    color = colors.onSurface,
                )
            }
        }
    }
}
