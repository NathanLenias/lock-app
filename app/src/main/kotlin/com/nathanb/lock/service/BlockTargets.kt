package com.nathanb.lock.service

import android.content.Context
import com.nathanb.lock.data.model.BlockRule
import com.nathanb.lock.util.AlwaysAllowedApps

/** Applies a [BlockRule] on this device: exceptions and launcher lookups, kept for one session. */
internal class BlockTargets(private val context: Context) {

    private var alwaysAllowed: Set<String> = AlwaysAllowedApps.resolve(context)
    private val launchable = mutableMapOf<String, Boolean>()

    /** Call when the rule changes: the default dialer, launcher or installed apps may differ. */
    fun refresh() {
        alwaysAllowed = AlwaysAllowedApps.resolve(context)
        launchable.clear()
    }

    fun isBlocked(rule: BlockRule, packageName: String): Boolean =
        packageName !in alwaysAllowed && rule.blocks(packageName, ::isLaunchable)

    private fun isLaunchable(packageName: String): Boolean = launchable.getOrPut(packageName) {
        context.packageManager.getLaunchIntentForPackage(packageName) != null
    }
}
