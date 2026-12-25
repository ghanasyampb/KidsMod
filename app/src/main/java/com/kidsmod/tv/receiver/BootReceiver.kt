package com.kidsmod.tv.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kidsmod.tv.data.PrefsStore
import com.kidsmod.tv.launcher.KidLauncherActivity
import com.kidsmod.tv.service.KioskWatchdogService

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val prefsStore = PrefsStore(context)
        if (!prefsStore.isKidModeActive) return

        val now = System.currentTimeMillis()
        if (prefsStore.isClockRollbackDetected(now) || prefsStore.remainingTimeMs(now) <= 0L) {
            prefsStore.markLocked()
        }

        runCatching { KidLauncherActivity.setHomeAliasEnabled(context, true) }
        runCatching { KioskWatchdogService.startFallbackIfNeeded(context) }
        runCatching { KidLauncherActivity.launch(context) }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON"
        )
    }
}
