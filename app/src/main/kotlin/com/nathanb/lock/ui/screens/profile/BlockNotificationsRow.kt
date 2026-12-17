package com.nathanb.lock.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsPaused
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nathanb.lock.R
import com.nathanb.lock.ui.components.LockBottomSheet
import com.nathanb.lock.ui.theme.LockTheme
import com.nathanb.lock.ui.theme.SatoshiFamily
import com.nathanb.lock.util.PermissionHelper

/**
 * "Block notifications" switch of a profile, with its explanation and the notification access
 * it needs. Turning it on without the access asks for it first; the switch only turns on once
 * the user comes back with the access granted.
 */
@Composable
internal fun BlockNotificationsRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = LockTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var accessGranted by remember { mutableStateOf(PermissionHelper.hasNotificationAccess(context)) }
    var turnOnOnceGranted by rememberSaveable { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showAccess by remember { mutableStateOf(false) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            accessGranted = PermissionHelper.hasNotificationAccess(context)
            if (turnOnOnceGranted) {
                turnOnOnceGranted = false
                if (accessGranted) onCheckedChange(true)
            }
        }
    }

    val accessLost = checked && !accessGranted
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.cardContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.notif_hold_title),
                        fontFamily = SatoshiFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showInfo = true }
                            .padding(8.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.notif_hold_info_cd),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (accessLost) R.string.notif_hold_access_lost else R.string.notif_hold_subtitle,
                    ),
                    fontFamily = SatoshiFamily,
                    fontSize = 13.sp,
                    color = if (accessLost) colors.warning else colors.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { turnOn ->
                    if (turnOn && !accessGranted) showAccess = true else onCheckedChange(turnOn)
                },
                modifier = Modifier.scale(0.8f),
                colors = SwitchDefaults.colors(
                    checkedTrackColor = if (accessLost) colors.warning else colors.primary,
                    checkedThumbColor = colors.cardContainer,
                ),
            )
        }
        if (accessLost) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.warningContainer)
                    .clickable { PermissionHelper.openNotificationAccessSettings(context) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = null, tint = colors.warning, modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(R.string.notif_hold_open_settings),
                    fontFamily = SatoshiFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = colors.warning,
                )
            }
        }
    }

    if (showInfo) {
        LockBottomSheet(
            onDismiss = { showInfo = false },
            icon = Icons.Outlined.NotificationsPaused,
            title = stringResource(R.string.notif_hold_info_title),
            body = stringResource(R.string.notif_hold_info_body),
        )
    }
    if (showAccess) {
        LockBottomSheet(
            onDismiss = { showAccess = false },
            icon = Icons.Outlined.NotificationsActive,
            title = stringResource(R.string.notif_hold_access_title),
            body = stringResource(R.string.notif_hold_access_body),
            actions = {
                Button(
                    onClick = {
                        showAccess = false
                        turnOnOnceGranted = true
                        PermissionHelper.openNotificationAccessSettings(context)
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                ) {
                    Text(
                        text = stringResource(R.string.notif_hold_open_settings),
                        fontFamily = SatoshiFamily,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { showAccess = false }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.notif_hold_access_later),
                        fontFamily = SatoshiFamily,
                        color = colors.onSurfaceVariant,
                    )
                }
            },
        )
    }
}
