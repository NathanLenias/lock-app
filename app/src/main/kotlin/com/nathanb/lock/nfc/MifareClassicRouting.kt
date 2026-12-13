package com.nathanb.lock.nfc

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.nathanb.lock.BuildConfig

/**
 * Background routing for MIFARE Classic cards paired by UID alone.
 *
 * A card that refused the routing write carries nothing Lock's NDEF_DISCOVERED filter can
 * match, so with the app closed Android never hands it to Lock. The manifest declares an
 * activity-alias catching TECH_DISCOVERED for the MifareClassic technology only, disabled by
 * default: with it on, Lock also opens for the user's other MIFARE Classic cards (building
 * badge, transit card), a trade-off only the users who paired such a card accept. It is
 * switched on while at least one paired tag is marked UID-only, off otherwise.
 *
 * The MifareClassic technology is only reported by phones whose controller speaks it (NXP),
 * and is not reported for bank cards, so the filter never fires for those.
 */
object MifareClassicRouting {

    private const val TAG = "MifareClassicRouting"
    private const val ALIAS = "com.nathanb.lock.nfc.MifareClassicEntry"

    /** On while at least one paired tag is a UID-only MIFARE Classic. */
    internal fun shouldEnable(pairedUids: Set<String>, classicUidOnly: Set<String>): Boolean =
        classicUidOnly.any { it in pairedUids }

    fun apply(context: Context, enabled: Boolean) {
        val component = ComponentName(context, ALIAS)
        val pm = context.packageManager
        val target = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            // DEFAULT = the manifest's android:enabled="false".
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        }
        if (pm.getComponentEnabledSetting(component) == target) return
        pm.setComponentEnabledSetting(component, target, PackageManager.DONT_KILL_APP)
        if (BuildConfig.DEBUG) Log.d(TAG, "MIFARE Classic routing ${if (enabled) "on" else "off"}")
    }
}
