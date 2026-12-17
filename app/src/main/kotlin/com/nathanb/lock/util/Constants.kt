package com.nathanb.lock.util

object Constants {
    /** Launchers we know about; the device's default launcher is resolved at runtime on top of these */
    val KNOWN_LAUNCHER_PACKAGES = setOf(
        "com.google.android.apps.nexuslauncher",
        "com.google.android.launcher",
        "com.android.launcher3",
    )

    /**
     * Android Settings. Not whitelisted: blocking it is a deliberate per-profile choice
     * (it closes the door to disabling the accessibility service), confirmed in the picker.
     */
    const val SETTINGS_PACKAGE = "com.android.settings"

    /** Packages that must never be blocked: emergency calls, the launcher, Lock itself. */
    val WHITELISTED_PACKAGES = setOf(
        "com.google.android.dialer",
        "com.android.phone",
        "com.nathanb.lock",
    ) + KNOWN_LAUNCHER_PACKAGES

    // Default session settings (used as fallbacks when no user preference is saved)
    const val DEFAULT_TIMEOUT_DURATION_MS = 5 * 60 * 60 * 1000L // 5 hours
    const val DEFAULT_EMERGENCY_UNLOCK_DURATION_MS = 5 * 60 * 1000L // 5 minutes
    const val DEFAULT_MAX_EMERGENCY_UNLOCKS = 2
    const val DEFAULT_GRACE_PERIOD_MS = 30 * 1000L // 30 seconds
    const val DEFAULT_SCHEDULE_PAUSE_MS = 30 * 60 * 1000L // pause-behavior fallback

    /** Curated list of commonly distracting apps, ordered by suggestion priority */
    val CURATED_SUGGESTIONS = listOf(
        "com.zhiliaoapp.musically",   // TikTok
        "com.instagram.android",      // Instagram
        "com.snapchat.android",       // Snapchat
        "com.google.android.youtube", // YouTube
        "com.twitter.android",        // X
        "com.whatsapp",               // WhatsApp
        "com.facebook.katana",        // Facebook
        "com.reddit.frontpage",       // Reddit
        "tv.twitch.android.app",      // Twitch
        "com.linkedin.android",       // LinkedIn
    )

    /** Everyday apps worth keeping open, suggested when a profile only allows its list. */
    val CURATED_ALLOWED_SUGGESTIONS = listOf(
        "com.google.android.apps.messaging", // Messages
        "com.samsung.android.messaging",
        "com.whatsapp",
        "com.google.android.apps.maps",
        "com.google.android.deskclock",      // Clock
        "com.sec.android.app.clockpackage",
        "com.google.android.gm",             // Gmail
        "com.google.android.calendar",
        "com.samsung.android.calendar",
        "com.google.android.contacts",
        "com.samsung.android.app.contacts",
        "com.spotify.music",
        "com.google.android.GoogleCamera",
        "com.sec.android.app.camera",
        SETTINGS_PACKAGE,
    )

    /**
     * The in-app "What's new" card describes changes since this versionCode (1.5.0 = 26).
     * It only shows to users whose last seen version is older; a release that ships no
     * user-facing news keeps it, a release with new content raises it.
     */
    const val CHANGELOG_SINCE_VERSION_CODE = 26

    /**
     * The card's feature rows (the garden) describe 1.5.0 (= 26).
     * Users who already saw them only get the fixes row of a later bug-fix release.
     */
    const val CHANGELOG_FEATURES_SINCE_VERSION_CODE = 26

    const val NOTIFICATION_CHANNEL_ID = "lock_session"
    const val NOTIFICATION_ID = 1
    const val SESSION_NOTIFICATION_REQUEST_CODE = 100

    const val PRIVACY_URL = "https://lock-app.fr/privacy"
}
