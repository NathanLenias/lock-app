package com.nathanb.lock.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.telecom.TelecomManager

/** Apps no profile may block, resolved on the device: names differ per manufacturer. */
object AlwaysAllowedApps {

    /** The fixed list, plus this phone's dialer (emergency calls) and its home screen. */
    fun resolve(context: Context): Set<String> = buildSet {
        addAll(Constants.WHITELISTED_PACKAGES)
        context.getSystemService(TelecomManager::class.java)?.let { telecom ->
            telecom.defaultDialerPackage?.let(::add)
            telecom.systemDialerPackage?.let(::add)
        }
        addAll(homePackages(context))
    }

    /** The default launcher and the known ones. OEM launchers are not in the fixed list. */
    fun homePackages(context: Context): Set<String> = buildSet {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        context.packageManager
            .resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
            // "android" is the launcher chooser, shown when no default is set.
            ?.takeIf { it != "android" }
            ?.let(::add)
        addAll(Constants.KNOWN_LAUNCHER_PACKAGES)
    }

    /**
     * Ticked when a profile first switches to "allow apps", and free to untick: Android
     * Settings (the way out) and the clock, whose ringing alarm is a screen like any other.
     */
    fun suggestedAllowed(context: Context): Set<String> = buildSet {
        add(Constants.SETTINGS_PACKAGE)
        context.packageManager
            .resolveActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
            ?.takeIf { it != "android" }
            ?.let(::add)
    }
}
