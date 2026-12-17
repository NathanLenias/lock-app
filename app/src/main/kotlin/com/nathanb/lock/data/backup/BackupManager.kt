package com.nathanb.lock.data.backup

import android.content.Context
import android.net.Uri
import com.nathanb.lock.data.model.AppListMode
import com.nathanb.lock.data.model.GardenPlot
import com.nathanb.lock.data.model.NfcTag
import com.nathanb.lock.data.model.Profile
import com.nathanb.lock.data.model.Schedule
import com.nathanb.lock.data.model.ScheduleProfileLink
import com.nathanb.lock.data.model.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class BackupData(
    val profiles: List<Profile>,
    val nfcTags: List<NfcTag>,
    val sessions: List<Session>,
    val schedules: List<Schedule> = emptyList(),
    val scheduleLinks: List<ScheduleProfileLink> = emptyList(),
    /** Absent from backups older than v5. */
    val garden: GardenBackup? = null,
)

/**
 * The garden as it travels in a backup. [device] is the fingerprint of the phone that
 * wrote the file (see DeviceIdentity): the garden is only restored on another phone.
 */
data class GardenBackup(
    val device: String?,
    val createdAt: Long,
    val dropsSpent: Int,
    val plots: List<GardenPlot>,
)

object BackupManager {

    private const val BACKUP_VERSION = 5
    private val FILE_NAME_FORMAT = DateTimeFormatter.ofPattern("ddMMyyyyHHmm")

    fun suggestFileName(): String {
        val timestamp = LocalDateTime.now().format(FILE_NAME_FORMAT)
        return "lock-backup-$timestamp.json"
    }

    suspend fun export(
        context: Context,
        uri: Uri,
        profiles: List<Profile>,
        nfcTags: List<NfcTag>,
        sessions: List<Session>,
        schedules: List<Schedule> = emptyList(),
        scheduleLinks: List<ScheduleProfileLink> = emptyList(),
        garden: GardenBackup? = null,
    ): Unit = withContext(Dispatchers.IO) {
        val json = JSONObject().apply {
            put("version", BACKUP_VERSION)
            put("exportDate", Instant.now().toString())
            put("profiles", serializeProfiles(profiles))
            put("nfcTags", serializeNfcTags(nfcTags))
            put("sessions", serializeSessions(sessions))
            put("schedules", serializeSchedules(schedules))
            put("scheduleLinks", serializeScheduleLinks(scheduleLinks))
            if (garden != null) put("garden", serializeGarden(garden))
        }

        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(json.toString(2).toByteArray())
        } ?: throw IllegalStateException("Failed to open output stream")
    }

    suspend fun import(context: Context, uri: Uri): BackupData = withContext(Dispatchers.IO) {
        val jsonString = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader().readText()
        } ?: throw IllegalStateException("Failed to read backup file")

        val json = JSONObject(jsonString)
        val version = json.optInt("version", 0)
        if (version < 1) throw IllegalArgumentException("Invalid backup file")

        BackupData(
            profiles = parseProfiles(json.getJSONArray("profiles")),
            nfcTags = parseNfcTags(json.getJSONArray("nfcTags")),
            sessions = parseSessions(json.optJSONArray("sessions") ?: JSONArray()),
            // Absent from v1/v2 backups — default to empty
            schedules = parseSchedules(json.optJSONArray("schedules") ?: JSONArray()),
            scheduleLinks = parseScheduleLinks(json.optJSONArray("scheduleLinks") ?: JSONArray()),
            garden = json.optJSONObject("garden")?.let { parseGarden(it) },
        )
    }

    // --- Garden ---

    private fun serializeGarden(garden: GardenBackup): JSONObject = JSONObject().apply {
        if (garden.device != null) put("device", garden.device)
        put("createdAt", garden.createdAt)
        put("dropsSpent", garden.dropsSpent)
        put("plots", JSONArray().apply {
            garden.plots.forEach { plot ->
                put(JSONObject().apply {
                    put("a", plot.cellA)
                    put("b", plot.cellB)
                    put("plant", plot.plant)
                    put("stage", plot.stage)
                    put("plantedAt", plot.plantedAt)
                })
            }
        })
    }

    private fun parseGarden(obj: JSONObject): GardenBackup? {
        if (!obj.has("createdAt")) return null
        val plots = obj.optJSONArray("plots") ?: JSONArray()
        return GardenBackup(
            device = obj.optString("device", "").ifEmpty { null },
            createdAt = obj.getLong("createdAt"),
            dropsSpent = obj.optInt("dropsSpent", 0),
            plots = (0 until plots.length()).map { i ->
                val plot = plots.getJSONObject(i)
                GardenPlot(
                    cellA = plot.getInt("a"),
                    cellB = plot.getInt("b"),
                    plant = plot.getString("plant"),
                    stage = plot.optInt("stage", 1),
                    plantedAt = plot.optLong("plantedAt", 0L),
                )
            },
        )
    }

    // --- Serialization ---

    private fun serializeProfiles(profiles: List<Profile>): JSONArray {
        return JSONArray().apply {
            profiles.forEach { profile ->
                put(JSONObject().apply {
                    put("id", profile.id)
                    put("name", profile.name)
                    put("blockedPackages", JSONArray(profile.blockedPackages))
                    put("type", profile.type)
                    put("isDefault", profile.isDefault)
                    if (profile.durationMs != null) put("durationMs", profile.durationMs)
                    if (profile.continuity) put("continuity", true)
                    if (profile.blockedDomains.isNotEmpty()) {
                        put("blockedDomains", JSONArray(profile.blockedDomains))
                    }
                    if (profile.blockNotifications) put("blockNotifications", true)
                    if (profile.appMode != AppListMode.BLOCK.value) put("appMode", profile.appMode)
                    if (profile.allowedPackages.isNotEmpty()) {
                        put("allowedPackages", JSONArray(profile.allowedPackages))
                    }
                })
            }
        }
    }

    private fun serializeNfcTags(tags: List<NfcTag>): JSONArray {
        return JSONArray().apply {
            tags.forEach { tag ->
                put(JSONObject().apply {
                    put("uid", tag.uid)
                    put("name", tag.name)
                    put("createdAt", tag.createdAt)
                    if (tag.profileId != null) put("profileId", tag.profileId)
                })
            }
        }
    }

    private fun serializeSessions(sessions: List<Session>): JSONArray {
        return JSONArray().apply {
            sessions.forEach { session ->
                put(JSONObject().apply {
                    put("profileId", session.profileId)
                    put("startTime", session.startTime)
                    if (session.endTime != null) put("endTime", session.endTime)
                    if (session.endReason != null) put("endReason", session.endReason)
                })
            }
        }
    }

    private fun serializeSchedules(schedules: List<Schedule>): JSONArray {
        return JSONArray().apply {
            schedules.forEach { schedule ->
                put(JSONObject().apply {
                    put("id", schedule.id)
                    put("daysOfWeek", schedule.daysOfWeek)
                    put("startMinuteOfDay", schedule.startMinuteOfDay)
                    put("endMinuteOfDay", schedule.endMinuteOfDay)
                    put("enabled", schedule.enabled)
                    put("createdAt", schedule.createdAt)
                    put("allDay", schedule.allDay)
                    put("scanBehavior", schedule.scanBehavior)
                    if (schedule.pauseDurationMs != null) put("pauseDurationMs", schedule.pauseDurationMs)
                    if (schedule.maxPauses != null) put("maxPauses", schedule.maxPauses)
                })
            }
        }
    }

    private fun serializeScheduleLinks(links: List<ScheduleProfileLink>): JSONArray {
        return JSONArray().apply {
            links.forEach { link ->
                put(JSONObject().apply {
                    put("scheduleId", link.scheduleId)
                    put("profileId", link.profileId)
                })
            }
        }
    }

    // --- Parsing ---

    private fun parseProfiles(array: JSONArray): List<Profile> {
        return (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            val packages = obj.getJSONArray("blockedPackages")
            // Absent before v4 backups — default to no website
            val domains = obj.optJSONArray("blockedDomains") ?: JSONArray()
            // Absent before 1.6.0 backups: the profile blocks its list
            val allowed = obj.optJSONArray("allowedPackages") ?: JSONArray()
            Profile(
                id = obj.optLong("id", 0L),
                name = obj.getString("name"),
                blockedPackages = (0 until packages.length()).map { packages.getString(it) },
                type = obj.optString("type", "standard"),
                isDefault = obj.optBoolean("isDefault", false),
                durationMs = if (obj.has("durationMs")) obj.getLong("durationMs") else null,
                continuity = obj.optBoolean("continuity", false),
                blockedDomains = (0 until domains.length()).map { domains.getString(it) },
                appMode = obj.optString("appMode", AppListMode.BLOCK.value),
                allowedPackages = (0 until allowed.length()).map { allowed.getString(it) },
                blockNotifications = obj.optBoolean("blockNotifications", false),
            )
        }
    }

    private fun parseNfcTags(array: JSONArray): List<NfcTag> {
        return (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            NfcTag(
                uid = obj.getString("uid"),
                name = obj.getString("name"),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                profileId = if (obj.has("profileId")) obj.getLong("profileId") else null,
            )
        }
    }

    private fun parseSessions(array: JSONArray): List<Session> {
        return (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            Session(
                profileId = obj.getLong("profileId"),
                startTime = obj.getLong("startTime"),
                endTime = if (obj.has("endTime")) obj.getLong("endTime") else null,
                endReason = if (obj.has("endReason")) obj.getString("endReason") else null,
            )
        }
    }

    private fun parseSchedules(array: JSONArray): List<Schedule> {
        return (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            Schedule(
                id = obj.optLong("id", 0L),
                daysOfWeek = obj.getInt("daysOfWeek"),
                startMinuteOfDay = obj.getInt("startMinuteOfDay"),
                endMinuteOfDay = obj.getInt("endMinuteOfDay"),
                enabled = obj.optBoolean("enabled", true),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                allDay = obj.optBoolean("allDay", false),
                scanBehavior = obj.optString("scanBehavior", "unlock"),
                pauseDurationMs = if (obj.has("pauseDurationMs")) obj.getLong("pauseDurationMs") else null,
                maxPauses = if (obj.has("maxPauses")) obj.getInt("maxPauses") else null,
            )
        }
    }

    private fun parseScheduleLinks(array: JSONArray): List<ScheduleProfileLink> {
        return (0 until array.length()).map { i ->
            val obj = array.getJSONObject(i)
            ScheduleProfileLink(
                scheduleId = obj.getLong("scheduleId"),
                profileId = obj.getLong("profileId"),
            )
        }
    }
}
