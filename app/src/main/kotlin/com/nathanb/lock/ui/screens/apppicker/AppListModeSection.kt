package com.nathanb.lock.ui.screens.apppicker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nathanb.lock.R
import com.nathanb.lock.data.model.AppListMode
import com.nathanb.lock.data.model.Profile
import com.nathanb.lock.data.model.listMode
import com.nathanb.lock.ui.components.SegmentedControl
import com.nathanb.lock.ui.theme.LockTheme
import com.nathanb.lock.ui.theme.SatoshiFamily

/**
 * The two lists of a profile being edited and the mode in use. Each mode has its own list:
 * trying the other one and coming back loses nothing.
 */
@Stable
internal class AppSelection {
    var mode by mutableStateOf(AppListMode.BLOCK)
        private set
    private val blocked = mutableStateMapOf<String, Boolean>()
    private val allowed = mutableStateMapOf<String, Boolean>()
    private var allowedSeeded = false

    /** Ticked apps of the mode in use. */
    val current: SnapshotStateMap<String, Boolean>
        get() = if (mode == AppListMode.ALLOW) allowed else blocked

    val blockedPackages: List<String> get() = blocked.filter { it.value }.keys.toList()
    val allowedPackages: List<String> get() = allowed.filter { it.value }.keys.toList()

    fun load(profile: Profile) {
        profile.blockedPackages.forEach { blocked[it] = true }
        profile.allowedPackages.forEach { allowed[it] = true }
        mode = profile.listMode
        // A list emptied on purpose stays empty.
        allowedSeeded = mode == AppListMode.ALLOW || allowed.isNotEmpty()
    }

    /** [firstAllowed]: what a never used "allow" list starts with. */
    fun switchTo(newMode: AppListMode, firstAllowed: () -> Set<String>) {
        if (newMode == AppListMode.ALLOW && !allowedSeeded) {
            firstAllowed().forEach { allowed[it] = true }
            allowedSeeded = true
        }
        mode = newMode
    }
}

/** Block / allow switch with the sentence that explains the mode in use. */
@Composable
internal fun AppListModeSelector(mode: AppListMode, onSelect: (AppListMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SegmentedControl(
            options = listOf(
                AppListMode.BLOCK to stringResource(R.string.app_mode_block),
                AppListMode.ALLOW to stringResource(R.string.app_mode_allow),
            ),
            selected = mode,
            onSelect = onSelect,
        )
        Text(
            text = stringResource(
                if (mode == AppListMode.ALLOW) R.string.app_mode_allow_hint else R.string.app_mode_block_hint,
            ),
            fontFamily = SatoshiFamily,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = LockTheme.colors.onSurfaceVariant,
        )
    }
}

@Composable
internal fun AlwaysOpenNote() {
    val colors = LockTheme.colors
    Row(
        modifier = Modifier.padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(R.string.app_mode_always_open),
            fontFamily = SatoshiFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = colors.onSurfaceVariant,
        )
    }
}

/** Shown instead of the list while "allow apps" has no app: the session would block them all. */
@Composable
internal fun NothingAllowedWarning() {
    val colors = LockTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.warningContainer, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Outlined.Warning, contentDescription = null, tint = colors.warning, modifier = Modifier.size(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.app_mode_nothing_allowed_title),
                fontFamily = SatoshiFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = colors.onSurface,
            )
            Text(
                text = stringResource(R.string.app_mode_nothing_allowed_body),
                fontFamily = SatoshiFamily,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
