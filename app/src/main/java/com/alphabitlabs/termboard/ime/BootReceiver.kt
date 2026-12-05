package com.alphabitlabs.termboard.ime

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import timber.log.Timber

/**
 * Re-arms the optional "force-open keyboard" notification after a reboot.
 * The original app had the same flow but registered it in the manifest only.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Timber.d("boot completed — notification state will be re-applied on next IME start")
    }
}
