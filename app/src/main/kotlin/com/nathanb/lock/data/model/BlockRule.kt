package com.nathanb.lock.data.model

/** How a profile reads its app list. */
enum class AppListMode(val value: String) {
    /** The chosen apps are blocked, everything else stays open. */
    BLOCK("block"),

    /** Only the chosen apps stay open, every other app is blocked. */
    ALLOW("allow");

    companion object {
        fun fromValue(value: String?): AppListMode =
            entries.firstOrNull { it.value == value } ?: BLOCK
    }
}

/**
 * What a session blocks: [blocked] apps, plus every app outside [allowedOnly] when it is set.
 * An empty [allowedOnly] blocks every app; null means no such restriction.
 */
data class BlockRule(
    val blocked: Set<String> = emptySet(),
    val allowedOnly: Set<String>? = null,
) {
    val isEmpty: Boolean get() = blocked.isEmpty() && allowedOnly == null

    /**
     * [isLaunchable] tells whether the user can open the app from the launcher. Only those
     * fall under [allowedOnly]: keyboards, permission dialogs, the share sheet and the rest
     * of the system must keep working, and no list could name them all.
     */
    fun blocks(packageName: String, isLaunchable: (String) -> Boolean): Boolean =
        packageName in blocked ||
            (allowedOnly != null && packageName !in allowedOnly && isLaunchable(packageName))

    /** Both rules at once: an app blocked by either one is blocked. */
    operator fun plus(other: BlockRule): BlockRule = BlockRule(
        blocked = blocked + other.blocked,
        allowedOnly = when {
            allowedOnly == null -> other.allowedOnly
            other.allowedOnly == null -> allowedOnly
            else -> allowedOnly intersect other.allowedOnly
        },
    )
}

val Profile.listMode: AppListMode get() = AppListMode.fromValue(appMode)

/** The list the profile's mode uses: blocked apps or allowed apps. */
val Profile.listedPackages: List<String>
    get() = if (listMode == AppListMode.ALLOW) allowedPackages else blockedPackages

val Profile.blockRule: BlockRule
    get() = when (listMode) {
        AppListMode.BLOCK -> BlockRule(blocked = blockedPackages.toSet())
        AppListMode.ALLOW -> BlockRule(allowedOnly = allowedPackages.toSet())
    }

/** The apps whose notifications wait for the end of the session; empty when the option is off. */
val Profile.notificationRule: BlockRule get() = if (blockNotifications) blockRule else BlockRule()

/** True when starting this profile would block no app and no website. */
val Profile.blocksNothing: Boolean get() = blockRule.isEmpty && blockedDomains.isEmpty()
