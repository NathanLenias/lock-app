package com.nathanb.lock.nfc

import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import com.nathanb.lock.BuildConfig
import com.nathanb.lock.R
import com.nathanb.lock.data.model.EndReason
import com.nathanb.lock.data.model.ProfileType
import com.nathanb.lock.data.model.blocksNothing
import com.nathanb.lock.data.repository.LockRepository

/** Outcome of trying to write our routing data to a tag during pairing. */
enum class NdefWriteResult {
    /** Data written: the tag works everywhere, including when the app is closed. */
    SUCCESS,

    /** Contact lost mid-write (tag moved too soon). Recontact retries automatically. */
    TRANSIENT_FAILURE,

    /** Tag is write-protected, too small, or not NDEF-capable: works while Lock is open. */
    WRITE_PROTECTED,

    /**
     * MIFARE Classic on a phone whose NFC controller can't speak it (no NXP chip): the UID
     * is readable, the content isn't. Works while Lock is open.
     */
    CLASSIC_FOREGROUND_ONLY,

    /**
     * MIFARE Classic the phone could talk to but that refused the write (keys changed by its
     * previous use). Paired by UID; works with the app closed through [MifareClassicRouting].
     */
    CLASSIC_UID_ONLY,
}

/** Which routing message fits on a tag. */
internal enum class MessageChoice { FULL, MIME_ONLY }

/** Full message if it fits in [maxSize] bytes, else the MIME record alone, else null. */
internal fun pickMessage(maxSize: Int, fullSize: Int, mimeOnlySize: Int): MessageChoice? = when {
    maxSize >= fullSize -> MessageChoice.FULL
    maxSize >= mimeOnlySize -> MessageChoice.MIME_ONLY
    else -> null
}

/**
 * MIFARE Classic SAK values (ISO 14443-3A select acknowledge), readable on every phone even
 * when the controller can't speak MIFARE Classic: Mini, 1K, 4K, and Infineon 1K.
 */
internal fun isMifareClassicSak(sak: Int): Boolean = sak in MIFARE_CLASSIC_SAKS

private val MIFARE_CLASSIC_SAKS = setOf(0x09, 0x08, 0x18, 0x88)

sealed interface NfcResult {
    /**
     * A tag was presented in pairing mode. [writeResult] tells whether the routing data
     * could be written. On TRANSIENT_FAILURE the pairing screen keeps waiting so the next
     * contact retries; SUCCESS / WRITE_PROTECTED are terminal for this tag.
     */
    data class TagPaired(val uid: String, val writeResult: NdefWriteResult) : NfcResult
    data class Started(val profileId: Long, val tagName: String?, val isNoEscape: Boolean) : NfcResult
    data class Stopped(val tagName: String?) : NfcResult

    /** Scheduled pause-window scan: unblocked for a limited time, blocking resumes alone. */
    data class Paused(val resumeInMinutes: Int, val tagName: String?) : NfcResult
    data object IgnoredNoEscapeActive : NfcResult

    /** The schedule covering now has no pause left: blocking goes on. */
    data object PauseLimitReached : NfcResult
    data object UnknownTag : NfcResult
    data class Error(@StringRes val messageRes: Int) : NfcResult
}

class NfcManager(
    private val repository: LockRepository,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    companion object {
        private const val TAG = "NfcManager"
        private const val MIME_TYPE = "application/vnd.lock.toggle"
        private const val APP_PACKAGE = "com.nathanb.lock"
        private const val PAIRING_GRACE_MS = 3_000L

        /**
         * One physical tag presentation must produce exactly one toggle. The same scan can
         * be delivered twice through two paths ~100-500 ms apart (NDEF intent, then Reader
         * Mode re-reading the tag after the activity cycle re-enables it, seen when the
         * Reader Mode registration was silently lost on wake from sleep). Ignore the same
         * UID for this window after a successful toggle.
         */
        private const val TOGGLE_REFRACTORY_MS = 1_000L
        const val MAX_WRITE_RETRIES = 5

        /**
         * Every technology on purpose, even those Lock has no use for. With only A, B and V,
         * a Galaxy A17 (Android 16, One UI 8.5) stops detecting tags once the reader has been
         * idle for a while, and only re-enabling it helps. The full set keeps working.
         */
        private const val READER_FLAGS =
            NfcAdapter.FLAG_READER_NFC_A or
                NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or
                NfcAdapter.FLAG_READER_NFC_V or
                NfcAdapter.FLAG_READER_NFC_BARCODE
    }

    private var isPairingMode = false

    /**
     * Set when a tag pairs successfully. Within [PAIRING_GRACE_MS], that tag can't toggle a
     * session: leaving the pairing screen with the tag still near the phone used to fire a
     * lock session on the rebound.
     */
    private var justPairedUid: String? = null
    private var justPairedAt: Long = 0L

    /** Last UID that toggled a session, for the [TOGGLE_REFRACTORY_MS] deduplication. */
    private var lastToggleUid: String? = null
    private var lastToggleAt: Long = 0L

    /**
     * Consecutive interrupted writes on the current pairing attempt. After
     * [MAX_WRITE_RETRIES] the UI offers to pair anyway (a genuinely defective tag would
     * otherwise block pairing forever, even though it works fine in the foreground).
     */
    private var writeFailureCount = 0

    fun consecutiveWriteFailures(): Int = writeFailureCount

    fun enablePairingMode() {
        isPairingMode = true
        writeFailureCount = 0
    }

    fun disablePairingMode() {
        isPairingMode = false
        writeFailureCount = 0
    }

    /** User accepted a tag we can't write to: pair it, foreground-only. */
    fun forcePairWithoutWrite() {
        isPairingMode = false
        writeFailureCount = 0
    }

    /**
     * Rewrite the routing data on an already-paired tag (repair path for tags whose write
     * failed, that were erased by another app, or that were paired before we wrote NDEF).
     */
    private var rewriteUid: String? = null

    fun enableRewriteMode(uid: String) {
        rewriteUid = uid
    }

    fun disableRewriteMode() {
        rewriteUid = null
    }

    /**
     * Enable NFC Reader Mode — modern API that delivers tags via direct callback
     * instead of the intent-based foreground dispatch system.
     *
     * Benefits over foreground dispatch:
     * - Direct Tag callback (no PendingIntent/Intent overhead)
     * - Disables platform NFC sounds (app provides its own feedback)
     * - More reliable across lifecycle transitions
     *
     * @param onTagDiscovered called on a binder thread when a tag is detected
     */
    fun enableReaderMode(activity: ComponentActivity, onTagDiscovered: (Tag) -> Unit) {
        val adapter = NfcAdapter.getDefaultAdapter(activity)
        if (adapter == null) {
            if (BuildConfig.DEBUG) Log.w(TAG, "enableReaderMode — adapter is null!")
            return
        }
        try {
            adapter.enableReaderMode(
                activity,
                onTagDiscovered,
                READER_FLAGS,
                null,
            )
            if (BuildConfig.DEBUG) Log.d(TAG, "enableReaderMode — OK")
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.e(TAG, "enableReaderMode — FAILED: ${e.message}", e)
        }
    }

    fun disableReaderMode(activity: ComponentActivity) {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return
        adapter.disableReaderMode(activity)
        // Don't reset isPairingMode here — onPause/onResume cycle
        // (e.g. going to Settings for permissions) should preserve pairing state
    }

    /**
     * Process a Tag directly (used by Reader Mode in foreground).
     */
    suspend fun handleTag(tag: Tag): NfcResult? =
        handleScan(tag.id.toHexString()) { writeNdefToTag(tag) }

    /**
     * Scan decision tree, independent of the Android [Tag] object so it can be unit-tested.
     * [write] performs the actual NDEF write and is only invoked when we intend to write.
     */
    internal suspend fun handleScan(uid: String, write: () -> NdefWriteResult): NfcResult? {
        if (BuildConfig.DEBUG) Log.d(TAG, "Tag scanned: $uid")

        // Rewrite mode (repair): only the targeted tag is written, nothing else happens.
        rewriteUid?.let { target ->
            if (uid != target) return null
            val writeResult = write()
            if (writeResult != NdefWriteResult.TRANSIENT_FAILURE) rewriteUid = null
            if (BuildConfig.DEBUG) Log.d(TAG, "Tag rewritten: $uid ($writeResult)")
            return NfcResult.TagPaired(uid, writeResult)
        }

        // Pairing mode is STICKY: while the pairing screen is up, every contact is a pairing
        // attempt, never a session toggle. A transient write failure (tag moved too soon) keeps
        // the mode on, so simply recontacting the tag retries the write.
        if (isPairingMode) {
            val writeResult = write()
            if (writeResult == NdefWriteResult.TRANSIENT_FAILURE) {
                writeFailureCount++
            } else {
                writeFailureCount = 0
                isPairingMode = false
                justPairedUid = uid
                justPairedAt = clock()
            }
            if (BuildConfig.DEBUG) Log.d(TAG, "Tag paired: $uid ($writeResult, fails=$writeFailureCount)")
            return NfcResult.TagPaired(uid, writeResult)
        }

        // Grace period: ignore the tag that was just paired (rebound while leaving the screen).
        val paired = justPairedUid
        if (paired != null) {
            if (uid == paired && clock() - justPairedAt < PAIRING_GRACE_MS) {
                if (BuildConfig.DEBUG) Log.d(TAG, "Tap ignored — pairing grace period")
                return null
            }
            justPairedUid = null
        }

        // Refractory window: the same physical presentation delivered twice must not undo itself.
        if (uid == lastToggleUid && clock() - lastToggleAt < TOGGLE_REFRACTORY_MS) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Tap ignored — toggle refractory window")
            return null
        }

        val result = processKnownTag(uid)
        if (result is NfcResult.Started || result is NfcResult.Stopped) {
            lastToggleUid = uid
            lastToggleAt = clock()
        }
        return result
    }

    /**
     * Process an NFC Intent (used for background/manifest-based tag delivery).
     */
    suspend fun handleIntent(intent: Intent): NfcResult? {
        val action = intent.action ?: return null
        if (action != NfcAdapter.ACTION_TAG_DISCOVERED &&
            action != NfcAdapter.ACTION_NDEF_DISCOVERED &&
            action != NfcAdapter.ACTION_TECH_DISCOVERED
        ) return null

        val tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java) ?: return null
        return handleTag(tag)
    }

    /**
     * Resolve what a known tag does against the current lock state:
     * - locked + no-escape  -> ignored (timer is sacred)
     * - locked + standard   -> stop (universal deactivator: any tag stops a standard session)
     * - idle                -> start the tag's own profile
     */
    internal suspend fun processKnownTag(uid: String): NfcResult {
        val knownTag = repository.findNfcTag(uid)
        if (knownTag == null) {
            if (!repository.hasAnyNfcTag()) {
                return NfcResult.Error(R.string.toast_error_no_tag)
            }
            if (BuildConfig.DEBUG) Log.d(TAG, "Unknown tag: $uid")
            return NfcResult.UnknownTag
        }

        val state = repository.getLockState()
        return if (state.isLocked) {
            if (state.isNoEscape) {
                if (BuildConfig.DEBUG) Log.d(TAG, "Tap ignored — no-escape session active")
                NfcResult.IgnoredNoEscapeActive
            } else if (repository.isPauseLimitReached()) {
                if (BuildConfig.DEBUG) Log.d(TAG, "No pause left for this window")
                // A session started by hand still ends; the schedule then takes over.
                if (!state.isScheduleOrigin) repository.endLockSession(EndReason.NFC.value)
                NfcResult.PauseLimitReached
            } else {
                val pausedUntil = repository.endLockSession(EndReason.NFC.value)
                if (pausedUntil != null) {
                    if (BuildConfig.DEBUG) Log.d(TAG, "Paused via NFC until $pausedUntil (tag: ${knownTag.name})")
                    NfcResult.Paused(minutesUntil(pausedUntil), knownTag.name)
                } else {
                    if (BuildConfig.DEBUG) Log.d(TAG, "Stopped via NFC (tag: ${knownTag.name})")
                    NfcResult.Stopped(knownTag.name)
                }
            }
        } else {
            // Scanning while a schedule pause runs restarts the pause, it does not start a
            // new session (the phone is only unlocked because of the pause).
            val restartedUntil = repository.restartActivePause()
            if (restartedUntil != null) {
                if (BuildConfig.DEBUG) Log.d(TAG, "Pause restarted until $restartedUntil")
                return NfcResult.Paused(minutesUntil(restartedUntil), knownTag.name)
            }
            val profileId = knownTag.profileId ?: repository.getDefaultProfile()?.id
            val profile = profileId?.let { repository.getProfile(it) }
            when {
                profile == null -> NfcResult.Error(R.string.toast_error_no_profile)
                // Profile exists but blocks nothing yet (onboarding app picker skipped):
                // starting a session would lock nothing and confuse the user.
                profile.blocksNothing ->
                    NfcResult.Error(R.string.toast_error_no_apps)
                else -> {
                    repository.startLockSession(profile.id)
                    val isNoEscape = ProfileType.fromValue(profile.type) == ProfileType.NO_ESCAPE
                    if (BuildConfig.DEBUG) Log.d(TAG, "Started via NFC (profile=${profile.id}, SE=$isNoEscape)")
                    NfcResult.Started(profile.id, knownTag.name, isNoEscape)
                }
            }
        }
    }

    /**
     * Write NDEF message to tag so it's routed via NDEF_DISCOVERED (highest priority)
     * instead of TAG_DISCOVERED (lowest priority, causes dual-task bug).
     *
     * The full message contains:
     * 1. A custom MIME record (application/vnd.lock.toggle): the manifest filter routes on it
     * 2. An Android Application Record (AAR): pins the message to Lock, extra safety only
     *
     * The full message takes ~71 bytes on the tag. Smaller tags (Ultralight EV1 48-byte) get
     * the MIME record alone (~37 bytes), which still routes to Lock with the app closed.
     *
     * MIFARE Classic cards are handled apart: a phone whose NFC controller can't speak
     * MIFARE Classic can't write them at all (foreground only), and a card whose keys were
     * changed refuses the write for good (UID-only pairing, see [MifareClassicRouting]).
     */
    private fun writeNdefToTag(tag: Tag): NdefWriteResult {
        val mimeRecord = NdefRecord.createMime(MIME_TYPE, "lock".toByteArray())
        val aarRecord = NdefRecord.createApplicationRecord(APP_PACKAGE)
        val fullMessage = NdefMessage(arrayOf(mimeRecord, aarRecord))
        val mimeOnlyMessage = NdefMessage(arrayOf(mimeRecord))
        // MifareClassic tech is only listed when the phone's controller supports it (NXP).
        val isClassic = MifareClassic.get(tag) != null

        Ndef.get(tag)?.let { ndef ->
            return writeFormattedTag(tag, ndef, isClassic, fullMessage, mimeOnlyMessage)
        }

        val formatable = NdefFormatable.get(tag)
        if (formatable == null) {
            val sak = NfcA.get(tag)?.sak?.toInt()
            return when {
                isClassic -> NdefWriteResult.CLASSIC_UID_ONLY
                sak != null && isMifareClassicSak(sak) -> NdefWriteResult.CLASSIC_FOREGROUND_ONLY
                else -> {
                    if (BuildConfig.DEBUG) Log.w(TAG, "Tag does not support NDEF")
                    NdefWriteResult.WRITE_PROTECTED
                }
            }
        }
        return formatBlankTag(tag, formatable, isClassic, fullMessage, mimeOnlyMessage)
    }

    private fun writeFormattedTag(
        tag: Tag,
        ndef: Ndef,
        isClassic: Boolean,
        fullMessage: NdefMessage,
        mimeOnlyMessage: NdefMessage,
    ): NdefWriteResult = try {
        ndef.connect()
        if (!ndef.isWritable) {
            if (BuildConfig.DEBUG) Log.w(TAG, "Tag is read-only")
            if (isClassic) NdefWriteResult.CLASSIC_UID_ONLY else NdefWriteResult.WRITE_PROTECTED
        } else {
            val message = when (
                pickMessage(ndef.maxSize, fullMessage.byteArrayLength, mimeOnlyMessage.byteArrayLength)
            ) {
                MessageChoice.FULL -> fullMessage
                MessageChoice.MIME_ONLY -> mimeOnlyMessage
                null -> null
            }
            if (message == null) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Tag too small (${ndef.maxSize} bytes)")
                NdefWriteResult.WRITE_PROTECTED
            } else {
                ndef.writeNdefMessage(message)
                if (BuildConfig.DEBUG) Log.d(TAG, "NDEF written to formatted tag (${message.byteArrayLength} bytes)")
                NdefWriteResult.SUCCESS
            }
        }
    } catch (e: android.nfc.FormatException) {
        // The tag rejected the message itself: retrying won't help.
        if (BuildConfig.DEBUG) Log.e(TAG, "NDEF format rejected: ${e.message}", e)
        if (isClassic) NdefWriteResult.CLASSIC_UID_ONLY else NdefWriteResult.WRITE_PROTECTED
    } catch (e: Exception) {
        if (BuildConfig.DEBUG) Log.e(TAG, "NDEF write failed: ${e.message}", e)
        // Android allows one connected technology at a time: release Ndef before probing.
        runCatching { ndef.close() }
        classicFailureOrTransient(tag, isClassic)
    } finally {
        runCatching { ndef.close() }
    }

    private fun formatBlankTag(
        tag: Tag,
        formatable: NdefFormatable,
        isClassic: Boolean,
        fullMessage: NdefMessage,
        mimeOnlyMessage: NdefMessage,
    ): NdefWriteResult {
        val first = formatWith(formatable, fullMessage)
        if (first == null) return NdefWriteResult.SUCCESS
        if (first is android.nfc.FormatException) {
            return if (isClassic) NdefWriteResult.CLASSIC_UID_ONLY else NdefWriteResult.WRITE_PROTECTED
        }
        if (isClassic) return classicFailureOrTransient(tag, isClassic = true)

        // Capacity is unknown before formatting: the full message may simply not fit.
        // Retry once in the same contact with the MIME record alone.
        val second = formatWith(formatable, mimeOnlyMessage)
        return when (second) {
            null -> NdefWriteResult.SUCCESS
            is android.nfc.FormatException -> NdefWriteResult.WRITE_PROTECTED
            else -> NdefWriteResult.TRANSIENT_FAILURE
        }
    }

    /** Formats [formatable] with [message]. Returns null on success, the failure otherwise. */
    private fun formatWith(formatable: NdefFormatable, message: NdefMessage): Exception? = try {
        formatable.connect()
        formatable.format(message)
        if (BuildConfig.DEBUG) Log.d(TAG, "NDEF written to newly formatted tag (${message.byteArrayLength} bytes)")
        null
    } catch (e: Exception) {
        if (BuildConfig.DEBUG) Log.e(TAG, "NDEF format failed: ${e.message}", e)
        e
    } finally {
        runCatching { formatable.close() }
    }

    /**
     * A failed write can't tell a lost contact from a refusal (Android throws a plain
     * IOException for both). On a MIFARE Classic, if the card still answers right after,
     * the contact wasn't lost: its keys refuse the write, retrying would loop forever.
     */
    private fun classicFailureOrTransient(tag: Tag, isClassic: Boolean): NdefWriteResult {
        if (!isClassic) return NdefWriteResult.TRANSIENT_FAILURE
        val classic = MifareClassic.get(tag) ?: return NdefWriteResult.TRANSIENT_FAILURE
        return try {
            classic.connect()
            NdefWriteResult.CLASSIC_UID_ONLY
        } catch (e: Exception) {
            NdefWriteResult.TRANSIENT_FAILURE
        } finally {
            runCatching { classic.close() }
        }
    }

    /** Minutes until [epochMillis], rounded up (for the pause toast). */
    private fun minutesUntil(epochMillis: Long): Int =
        (((epochMillis - clock()).coerceAtLeast(0L) + 59_999L) / 60_000L).toInt()

    private fun ByteArray.toHexString(): String =
        joinToString("") { "%02X".format(it) }
}
