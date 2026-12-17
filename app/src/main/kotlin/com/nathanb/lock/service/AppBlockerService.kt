package com.nathanb.lock.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.nathanb.lock.BuildConfig
import com.nathanb.lock.LockApplication
import com.nathanb.lock.data.model.BlockRule
import com.nathanb.lock.util.AlwaysAllowedApps
import com.nathanb.lock.util.AppPinning
import com.nathanb.lock.util.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AppBlockerService : AccessibilityService() {

    companion object {
        private const val TAG = "AppBlockerService"

        /**
         * How long to wait for the launcher to come to the front after GLOBAL_ACTION_HOME
         * before assuming the system dropped the request (happens on some OEMs when the
         * app is launched from a notification) and sending it again.
         */
        private const val HOME_CONFIRMATION_TIMEOUT_MS = 600L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var blockRule = BlockRule()

    /** Never blocked, whatever the rule says. Resolved again for each session (see below). */
    private var alwaysAllowed: Set<String> = Constants.WHITELISTED_PACKAGES

    /** Packages looked up in the launcher during this session: app -> has an icon there. */
    private val launchable = mutableMapOf<String, Boolean>()
    private var isEmergencyPaused = false
    private var isNoEscapeSession = false
    private var sessionStartTime: Long? = null
    private val attemptCounter = BlockAttemptCounter()
    private lateinit var overlayManager: BlockOverlayManager
    private lateinit var homeTracker: HomeConfirmationTracker
    private lateinit var unlockDeferral: UnlockDeferral
    private var homeRetryJob: Job? = null
    private var pinnedWatchJob: Job? = null

    /** Package of the last window seen, to know what is on screen once an app is unpinned. */
    private var lastWindowPackage: String? = null

    /**
     * Package of the last real screen (Activity) seen, tracked even while blocking is off.
     * Popups, the notification shade and the keyboard don't replace it.
     */
    private var foregroundActivityPackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (BuildConfig.DEBUG) Log.d(TAG, "Service connected")
        overlayManager = BlockOverlayManager(this)
        homeTracker = HomeConfirmationTracker(
            launcherPackages = AlwaysAllowedApps.homePackages(this),
            ownPackage = packageName,
        )
        unlockDeferral = UnlockDeferral(this) { blockForegroundIfNeeded() }.also { it.register() }

        val app = application as LockApplication
        scope.launch {
            app.repository.blockRule.collect { rule ->
                // The default dialer or launcher may have changed since the last session.
                alwaysAllowed = AlwaysAllowedApps.resolve(this@AppBlockerService)
                launchable.clear()
                blockRule = rule
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "Block rule updated: ${rule.blocked.size} blocked, allowed only: ${rule.allowedOnly?.size}")
                }
                // A schedule window starting while the user is in a newly blocked app.
                blockForegroundIfNeeded()
            }
        }
        scope.launch {
            app.repository.emergencyPause.collect { paused ->
                val resumed = isEmergencyPaused && !paused
                isEmergencyPaused = paused
                if (BuildConfig.DEBUG) Log.d(TAG, "Emergency pause: $paused")
                if (resumed) blockForegroundIfNeeded()
            }
        }
        scope.launch {
            app.repository.lockStateFlow.collect { state ->
                isNoEscapeSession = state.isNoEscape
                sessionStartTime = state.sessionStartTime
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        val isScreen = isActivity(packageName, event.className)
        if (isScreen) foregroundActivityPackage = packageName

        if (isEmergencyPaused) {
            if (overlayManager.isShowing) overlayManager.dismiss()
            return
        }

        lastWindowPackage = packageName

        if (homeTracker.onWindowEvent(packageName)) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Home confirmed by launcher event")
            homeRetryJob?.cancel()
            homeRetryJob = null
        }

        if (isBlocked(packageName)) {
            // Only react to real screens. Blocked apps also emit window events for popups,
            // menus and banners, sometimes while already in the background (Gmail shows
            // one ~1 s after launch), and those must not re-trigger the overlay.
            if (!isScreen) {
                if (BuildConfig.DEBUG) Log.d(TAG, "Ignoring non-activity window: $packageName/${event.className}")
                return
            }
            if (BuildConfig.DEBUG) Log.d(TAG, "Blocking: $packageName/${event.className}")
            if (AppPinning.isActive(this)) blockPinned(packageName) else block(packageName)
        }
    }

    private fun isBlocked(packageName: String): Boolean =
        packageName !in alwaysAllowed && blockRule.blocks(packageName, ::isLaunchable)

    private fun isLaunchable(packageName: String): Boolean = launchable.getOrPut(packageName) {
        packageManager.getLaunchIntentForPackage(packageName) != null
    }

    /**
     * Blocking only reacts to windows opening. When it starts again while a blocked app is
     * already on screen (end of an emergency pause, a schedule window starting), no window
     * opens, so the app in front is checked here or the user could stay in it.
     */
    private fun blockForegroundIfNeeded() {
        if (isEmergencyPaused) return
        val packageName = foregroundActivityPackage ?: return
        if (!isBlocked(packageName)) return
        if (!unlockDeferral.userIsPresent()) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Screen off or locked, check deferred to unlock: $packageName")
            return
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "Blocking app already on screen: $packageName")
        lastWindowPackage = packageName
        if (AppPinning.isActive(this)) blockPinned(packageName) else block(packageName)
    }

    private fun block(packageName: String) {
        // An app coming to the front often emits two screen events, and every event reaches
        // us (notificationTimeout is 0). One HOME per arrival: a second press would read as
        // a double tap on the home button, which OEM gestures react to.
        if (homeTracker.isDuplicateRequest(packageName, SystemClock.uptimeMillis())) {
            if (BuildConfig.DEBUG) Log.d(TAG, "HOME already requested, not pressing again: $packageName")
            // Same arrival: not a new attempt.
            overlayManager.show(packageName, isNoEscapeSession, attemptCounter.current(sessionStartTime, packageName))
            return
        }
        // HOME first (the real block), then overlay (visual feedback)
        pressHome()
        overlayManager.show(packageName, isNoEscapeSession, attemptCounter.record(sessionStartTime, packageName))
        scheduleHomeRetry(packageName)
    }

    /**
     * The blocked app is pinned: Android refuses HOME, so the overlay stays up (no OK button)
     * until the user unpins it, the session ends or an emergency pause starts.
     */
    private fun blockPinned(packageName: String) {
        overlayManager.showPinnedApp(packageName)
        if (pinnedWatchJob?.isActive == true) return
        if (BuildConfig.DEBUG) Log.d(TAG, "Blocked app is pinned: $packageName")
        pinnedWatchJob = scope.watchPinnedBlock(
            isPinned = { AppPinning.isActive(this) },
            blockingActive = { !blockRule.isEmpty && !isEmergencyPaused },
            foregroundStillBlocked = { lastWindowPackage?.let(::isBlocked) == true },
            onDismiss = { overlayManager.dismiss() },
            onBlockNormally = { lastWindowPackage?.let { block(it) } },
        )
    }

    /**
     * Simulates a HOME press. The accessibility framework only acknowledges the request;
     * on some devices the system drops it while a launch transition or the notification
     * shade animation is running, so callers pair this with [scheduleHomeRetry].
     * Falls back to [launchHome] when the press is rejected outright.
     */
    private fun pressHome() {
        if (!performGlobalAction(GLOBAL_ACTION_HOME)) {
            if (BuildConfig.DEBUG) Log.w(TAG, "GLOBAL_ACTION_HOME rejected, launching home intent")
            launchHome()
        }
    }

    /**
     * Brings the launcher to the front by starting it, without simulating a button press.
     * Used for the retry so a second HOME never reads as a double tap on the home
     * button, which OEM gestures (Samsung one-handed mode) react to.
     */
    private fun launchHome() {
        runCatching {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure { if (BuildConfig.DEBUG) Log.w(TAG, "Home intent failed", it) }
    }

    /** Launches the home screen if the launcher has not come to the front in time. */
    private fun scheduleHomeRetry(packageName: String) {
        homeTracker.onHomeRequested(packageName, SystemClock.uptimeMillis())
        homeRetryJob?.cancel()
        homeRetryJob = scope.launch {
            delay(HOME_CONFIRMATION_TIMEOUT_MS)
            if (homeTracker.shouldRetry() && !isEmergencyPaused && !blockRule.isEmpty) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Home not confirmed, launching home")
                launchHome()
            }
            homeTracker.reset()
        }
    }

    /** True when [className] is an Activity declared by [packageName] (a real screen). */
    private fun isActivity(packageName: String, className: CharSequence?): Boolean {
        val name = className?.toString() ?: return false
        return try {
            packageManager.getActivityInfo(ComponentName(packageName, name), 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    override fun onInterrupt() {
        if (BuildConfig.DEBUG) Log.d(TAG, "Service interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::overlayManager.isInitialized) overlayManager.dismiss()
        if (::unlockDeferral.isInitialized) unlockDeferral.unregister()
        homeRetryJob?.cancel()
        pinnedWatchJob?.cancel()
        scope.cancel()
        if (BuildConfig.DEBUG) Log.d(TAG, "Service destroyed")
    }
}
