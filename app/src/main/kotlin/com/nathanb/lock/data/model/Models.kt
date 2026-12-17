package com.nathanb.lock.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ProfileType(val value: String) {
    STANDARD("standard"),
    NO_ESCAPE("no_escape");

    companion object {
        fun fromValue(value: String?): ProfileType =
            entries.firstOrNull { it.value == value } ?: STANDARD
    }
}

@Entity(tableName = "profiles")
data class Profile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val blockedPackages: List<String>,
    @ColumnInfo(defaultValue = "standard") val type: String = ProfileType.STANDARD.value,
    @ColumnInfo(defaultValue = "0") val isDefault: Boolean = false,
    val durationMs: Long? = null,
    /** No-escape only: when the timer ends, keep blocking until the next tag scan. */
    @ColumnInfo(defaultValue = "0") val continuity: Boolean = false,
    /** Website hosts blocked in browsers (subdomains included), read by WebsiteBlockerService. */
    @ColumnInfo(defaultValue = "[]") val blockedDomains: List<String> = emptyList(),
    /** See [AppListMode]: whether the session uses [blockedPackages] or [allowedPackages]. */
    @ColumnInfo(defaultValue = "block") val appMode: String = AppListMode.BLOCK.value,
    /** Kept apart from [blockedPackages], so switching modes back and forth loses nothing. */
    @ColumnInfo(defaultValue = "[]") val allowedPackages: List<String> = emptyList(),
    /** Hold the notifications of blocked apps until the session ends (NotificationHoldService). */
    @ColumnInfo(defaultValue = "0") val blockNotifications: Boolean = false,
)

@Entity(tableName = "sessions", indices = [Index("startTime")])
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val startTime: Long,
    val endTime: Long? = null,
    val endReason: String? = null,
)

@Entity(tableName = "nfc_tags")
data class NfcTag(
    @PrimaryKey val uid: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val profileId: Long? = null,
)

/**
 * A recurring auto-lock window. Days are a bitmask (bit 0 = Monday … bit 6 = Sunday,
 * i.e. `1 shl (DayOfWeek.value - 1)`). An occurrence belongs to the day its START falls
 * on; endMinuteOfDay <= startMinuteOfDay means the window ends the next day (overnight).
 * Blocked apps come from the attached profiles (schedule_profiles join table); a schedule
 * with no attached profile is inert.
 */
/** What an NFC scan does during a schedule's window. */
enum class ScanBehavior(val value: String) {
    /** Current behavior: unblocks until the window's next occurrence (consumes it). */
    UNLOCK("unlock"),

    /** Unblocks for [Schedule.pauseDurationMs], then blocking resumes automatically. */
    PAUSE("pause");

    companion object {
        fun fromValue(value: String?): ScanBehavior =
            entries.firstOrNull { it.value == value } ?: UNLOCK
    }
}

@Entity(tableName = "schedules")
data class Schedule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val daysOfWeek: Int,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    @ColumnInfo(defaultValue = "1") val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    /** Covers the whole selected day (start/end minutes are ignored). */
    @ColumnInfo(defaultValue = "0") val allDay: Boolean = false,
    @ColumnInfo(defaultValue = "unlock") val scanBehavior: String = ScanBehavior.UNLOCK.value,
    /** PAUSE behavior only: how long a scan unblocks before blocking resumes. */
    val pauseDurationMs: Long? = null,
    /** PAUSE behavior only: pauses allowed per occurrence of the window; null = unlimited. */
    val maxPauses: Int? = null,
)

@Entity(
    tableName = "schedule_profiles",
    primaryKeys = ["scheduleId", "profileId"],
    indices = [Index("profileId")],
)
data class ScheduleProfileLink(
    val scheduleId: Long,
    val profileId: Long,
)

data class LockState(
    val isLocked: Boolean = false,
    val sessionStartTime: Long? = null,
    val activeProfileId: Long? = null,
    val timeoutDurationMs: Long = 5 * 60 * 60 * 1000L,
    val emergencyUnlocksRemaining: Int = 2,
    val isManualMode: Boolean = false,
    val lockDurationMs: Long? = null,
    val isNoEscape: Boolean = false,
    val isScheduleOrigin: Boolean = false,
)

data class SetupStatus(
    val permissionsOk: Boolean,
    val hasApps: Boolean,
    val hasNfcTag: Boolean,
) {
    val isComplete: Boolean get() = permissionsOk && hasApps && hasNfcTag
    /** Visible steps only — permissions hidden when granted */
    val visibleSteps: List<Boolean> get() =
        if (permissionsOk) listOf(hasApps, hasNfcTag)
        else listOf(hasApps, hasNfcTag, permissionsOk)
    val completedCount: Int get() = visibleSteps.count { it }
    val totalCount: Int get() = visibleSteps.size
}

enum class EndReason(val value: String) {
    NFC("nfc"),
    MANUAL("manual"),
    EMERGENCY("emergency"),
    TIMEOUT("timeout"),
    DURATION("duration"),
    CANCELLED("cancelled"),
    UNINSTALL("uninstall"),
    /** A scheduled window reached its end time. */
    SCHEDULE("schedule"),
}

/**
 * A plant on a garden cell. [plant] is a PlantKind key, [stage] starts at 1 (sprout).
 * Cells are numbered from 0 on both axes of the square terrain.
 */
@Entity(tableName = "garden_plots", primaryKeys = ["cellA", "cellB"])
data class GardenPlot(
    val cellA: Int,
    val cellB: Int,
    val plant: String,
    val stage: Int,
    val plantedAt: Long,
)

/**
 * Single row (id 0). [createdAt] is when the garden was born: drops and terrain growth are
 * counted from there. Earned drops are recomputed from the sessions, only the spent ones
 * are stored.
 */
@Entity(tableName = "garden_state")
data class GardenState(
    @PrimaryKey val id: Int = 0,
    val createdAt: Long,
    val dropsSpent: Int,
)
