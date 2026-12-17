package com.nathanb.lock.service

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.content.edit
import com.nathanb.lock.BuildConfig
import com.nathanb.lock.LockApplication
import com.nathanb.lock.data.model.BlockRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Sets aside the notifications of blocked apps during a session and brings them back when it
 * ends. Optional: bound by Android only once the user grants notification access.
 *
 * Built on snoozing: Android keeps the notification, updates included, and shows it again by
 * itself at the deadline even if Lock is gone. Snoozing again with a 1 ms deadline brings it
 * back at once, which is how a session end releases everything.
 *
 * Reads the app, the category and the flags of a notification, never its content.
 */
class NotificationHoldService : NotificationListenerService() {

    private companion object {
        const val TAG = "NotificationHold"

        /**
         * Deadline of a held notification. Only matters if Lock can't release it (uninstalled
         * or access revoked mid-session); past it in a running session, it is held again.
         */
        const val HOLD_MS = 4 * 60 * 60 * 1000L
        const val RELEASE_MS = 1L

        const val PREFS = "held_notifications"
        const val KEY_HELD = "keys"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val targets by lazy { BlockTargets(this) }
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private var connected = false

    /** Null until the repository has read the session from disk: release nothing before that. */
    private var rule: BlockRule? = null

    /**
     * Keys held by Lock, kept on disk to survive a process restart. Needed because Android
     * also lists the notifications the user snoozed by hand, which must stay snoozed.
     */
    private var held: Set<String>
        get() = prefs.getStringSet(KEY_HELD, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit { putStringSet(KEY_HELD, value) }

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            (application as LockApplication).repository.notificationRule.filterNotNull().collect {
                rule = it
                targets.refresh()
                sync()
            }
        }
    }

    override fun onListenerConnected() {
        connected = true
        if (BuildConfig.DEBUG) Log.d(TAG, "Listener connected")
        sync()
    }

    override fun onListenerDisconnected() {
        connected = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val rule = rule ?: return
        if (rule.isEmpty || !connected) return
        runCatching { hold(rule, posted = sbn.key) }
            .onFailure { if (BuildConfig.DEBUG) Log.w(TAG, "Hold failed", it) }
    }

    /** Aligns what is held with the rule: session start, end, pause, or profiles overlapping. */
    private fun sync() {
        val rule = rule ?: return
        if (!connected) return
        runCatching {
            release { packageName -> !targets.isBlocked(rule, packageName) }
            if (!rule.isEmpty) hold(rule)
        }.onFailure { if (BuildConfig.DEBUG) Log.w(TAG, "Sync failed", it) }
    }

    /** Holds every active notification the rule covers, or only the one just [posted]. */
    private fun hold(rule: BlockRule, posted: String? = null) {
        val active = activeNotifications.orEmpty()
            .filter { targets.isBlocked(rule, it.packageName) }
            .map {
                ActiveNotification(
                    key = it.key,
                    group = it.groupKey,
                    isGroupSummary = it.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
                    isHoldable = isHoldable(it.isClearable, it.notification.category),
                )
            }
        val toHold = selectToHold(active).filter { posted == null || it.key == posted }
        if (toHold.isEmpty()) return
        // Android may snooze the rest of a group along with one of its notifications, so the
        // whole group is recorded. Recorded first: if the process dies in between, a key too
        // many is harmless.
        val groups = toHold.map { it.group }.toSet()
        held = held + active.filter { it.group in groups }.map { it.key }
        toHold.forEach { snoozeNotification(it.key, HOLD_MS) }
        if (BuildConfig.DEBUG) Log.d(TAG, "Held ${toHold.size} notification(s)")
    }

    private fun release(where: (packageName: String) -> Boolean) {
        val known = held
        if (known.isEmpty()) return
        val snoozed = snoozedNotifications.orEmpty().filter { it.key in known }
        val toRelease = snoozed.filter { where(it.packageName) }.map { it.key }
        // Also drops the keys Android no longer holds (deadline passed, app uninstalled).
        held = snoozed.map { it.key }.toSet() - toRelease.toSet()
        toRelease.forEach { snoozeNotification(it, RELEASE_MS) }
        if (BuildConfig.DEBUG) Log.d(TAG, "Released ${toRelease.size} notification(s)")
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

/**
 * Calls and alarms always come through, and so does anything the user can't swipe away
 * (music, navigation, a download): that is something running, not a message waiting.
 */
internal fun isHoldable(isClearable: Boolean, category: String?): Boolean =
    isClearable && category != Notification.CATEGORY_CALL && category != Notification.CATEGORY_ALARM

/** What deciding to hold a notification takes. [group] is unique per app and group. */
internal data class ActiveNotification(
    val key: String,
    val group: String,
    val isGroupSummary: Boolean,
    val isHoldable: Boolean,
)

/**
 * Snoozing a group summary takes its whole group along, so a summary stays as long as its
 * group contains something that must come through (a call next to two messages).
 */
internal fun selectToHold(active: List<ActiveNotification>): List<ActiveNotification> {
    val protectedGroups = active.filter { !it.isHoldable }.map { it.group }.toSet()
    return active.filter { it.isHoldable && !(it.isGroupSummary && it.group in protectedGroups) }
}
