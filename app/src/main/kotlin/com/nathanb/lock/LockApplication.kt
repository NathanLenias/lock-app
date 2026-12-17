package com.nathanb.lock

import android.app.Application
import androidx.room.Room
import com.nathanb.lock.data.database.LockDatabase
import com.nathanb.lock.data.database.MIGRATION_1_2
import com.nathanb.lock.data.database.MIGRATION_2_3
import com.nathanb.lock.data.database.MIGRATION_3_4
import com.nathanb.lock.data.database.MIGRATION_4_5
import com.nathanb.lock.data.database.MIGRATION_5_6
import com.nathanb.lock.data.database.MIGRATION_6_7
import com.nathanb.lock.data.database.MIGRATION_7_8
import com.nathanb.lock.data.database.MIGRATION_8_9
import com.nathanb.lock.data.database.MIGRATION_9_10
import com.nathanb.lock.data.repository.GardenRepository
import com.nathanb.lock.data.repository.LockRepository
import androidx.room.withTransaction
import com.nathanb.lock.nfc.MifareClassicRouting
import com.nathanb.lock.schedule.AndroidScheduleEffects
import com.nathanb.lock.util.DeviceIdentity
import com.nathanb.lock.schedule.ScheduleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class LockApplication : Application() {

    lateinit var database: LockDatabase
        private set

    lateinit var repository: LockRepository
        private set

    lateinit var gardenRepository: GardenRepository
        private set

    lateinit var scheduleManager: ScheduleManager
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()

        database = Room.databaseBuilder(
            this,
            LockDatabase::class.java,
            "lock.db",
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
            .build()

        repository = LockRepository(
            context = this,
            profileDao = database.profileDao(),
            sessionDao = database.sessionDao(),
            nfcTagDao = database.nfcTagDao(),
            scheduleDao = database.scheduleDao(),
            scheduleProfileDao = database.scheduleProfileDao(),
            database = database,
        )

        gardenRepository = GardenRepository(
            gardenDao = database.gardenDao(),
            sessionDao = database.sessionDao(),
            transact = { block -> database.withTransaction { block() } },
            deviceId = { DeviceIdentity.fingerprint(this) },
        )
        // The garden travels in the backup, restored only on another phone.
        repository.gardenBackupSource = { gardenRepository.exportForBackup() }
        repository.gardenBackupRestorer = { gardenRepository.restoreFromBackup(it) }
        // The garden is born on the first launch that knows about it.
        appScope.launch { gardenRepository.ensureCreated() }

        scheduleManager = ScheduleManager(repository, AndroidScheduleEffects(this))
        // Any session end (NFC, manual, timeout alarm...) re-evaluates the windows.
        repository.onSessionEnded = { scheduleManager.evaluateAndRearm() }
        // Startup safety net: covers missed inexact alarms and process death.
        appScope.launch { scheduleManager.evaluateAndRearm() }

        // Background routing for UID-only MIFARE Classic cards follows the paired tags:
        // covers pairing, removal and backup restore without wiring each screen.
        appScope.launch {
            combine(repository.nfcTags, repository.classicUidOnlyTags) { tags, classic ->
                MifareClassicRouting.shouldEnable(tags.mapTo(HashSet()) { it.uid }, classic)
            }
                .distinctUntilChanged()
                .collect { MifareClassicRouting.apply(this@LockApplication, it) }
        }
    }
}
