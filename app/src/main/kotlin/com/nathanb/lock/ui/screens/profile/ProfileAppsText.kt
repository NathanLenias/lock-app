package com.nathanb.lock.ui.screens.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.nathanb.lock.R
import com.nathanb.lock.data.model.AppListMode
import com.nathanb.lock.data.model.Profile
import com.nathanb.lock.data.model.ProfileType
import com.nathanb.lock.data.model.listMode
import com.nathanb.lock.data.model.listedPackages

/** "4 apps blocked" or "6 apps allowed". */
@Composable
internal fun appCountLabel(mode: AppListMode, count: Int): String = pluralStringResource(
    if (mode == AppListMode.ALLOW) R.plurals.apps_allowed_count else R.plurals.apps_blocked_count,
    count,
    count,
)

@Composable
internal fun Profile.appCountLabel(): String = appCountLabel(listMode, listedPackages.size)

/** Full sentence for a profile's card: what its sessions block. */
@Composable
internal fun Profile.appsSentence(): String {
    val count = listedPackages.size
    return when {
        listMode == AppListMode.ALLOW && count == 0 -> stringResource(R.string.profile_apps_none_allowed)
        listMode == AppListMode.ALLOW -> pluralStringResource(R.plurals.profile_apps_allowed_rest_blocked, count, count)
        ProfileType.fromValue(type) == ProfileType.NO_ESCAPE ->
            pluralStringResource(R.plurals.profile_apps_count_inaccessible, count, count)
        else -> pluralStringResource(R.plurals.profile_apps_count_blocked, count, count)
    }
}

/** Heading over a profile's app list. */
@Composable
internal fun appListTitle(mode: AppListMode): String = stringResource(
    if (mode == AppListMode.ALLOW) R.string.app_picker_title_allowed else R.string.app_picker_title,
)
