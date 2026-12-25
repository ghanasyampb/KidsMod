package com.kidsmod.tv.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.kidsmod.tv.data.PrefsStore
import com.kidsmod.tv.gate.ParentalGateActivity
import com.kidsmod.tv.launcher.InstalledAppsLoader
import com.kidsmod.tv.launcher.KidLauncherActivity
import com.kidsmod.tv.overlay.CountdownOverlayManager

class KioskAccessibilityService : AccessibilityService() {

    private lateinit var prefsStore: PrefsStore
    private lateinit var overlayManager: CountdownOverlayManager

    private val handler = Handler(Looper.getMainLooper())
    private var lastRedirectElapsedMs: Long = 0L
    private var isTicking = false

    private val timerTick = object : Runnable {
        override fun run() {
            if (!isTicking) return
            runTimerCycle()
            if (isTicking) {
                handler.postDelayed(this, TICK_INTERVAL_MS)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefsStore = PrefsStore(this)
        overlayManager = CountdownOverlayManager(
            context = this,
            useAccessibilityOverlay = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1
        )
        instance = this
        isRunning = true

        // Stop legacy foreground watchdog if running — Accessibility supersedes it.
        KioskWatchdogService.stop(this)
        syncInternal()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!::prefsStore.isInitialized || !prefsStore.isKidModeActive) return
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val pkg = event.packageName?.toString()?.takeIf { it.isNotEmpty() } ?: return
        if (pkg in IGNORED_TRANSIENT_PACKAGES) return

        val now = System.currentTimeMillis()
        if (prefsStore.isClockRollbackDetected(now)) {
            prefsStore.markLocked()
        }
        val remainingMs = prefsStore.remainingTimeMs(now)
        val lockedOrExpired = prefsStore.isLocked || remainingMs <= 0L

        if (lockedOrExpired) {
            prefsStore.markLocked()
            overlayManager.hide()
            if (pkg != packageName) {
                redirectToKidLauncher()
            }
            return
        }

        if (pkg == packageName) {
            if (KidLauncherActivity.isForeground || ParentalGateActivity.isForeground) {
                overlayManager.hide()
            }
            return
        }

        if (!isPackageAllowed(pkg)) {
            overlayManager.hide()
            redirectToKidLauncher()
            return
        }

        // Allowed app in foreground: ensure timer loop is running and show countdown pill.
        startTickingIfNeeded()
        overlayManager.showOrUpdate(
            formattedTime = PrefsStore.formatRemainingTime(remainingMs),
            isWarning = remainingMs <= WARNING_THRESHOLD_MS
        )
    }

    override fun onInterrupt() {
        // No speech/feedback output to interrupt.
    }

    override fun onDestroy() {
        stopTicking()
        if (::overlayManager.isInitialized) {
            overlayManager.hide()
        }
        if (instance === this) {
            instance = null
        }
        isRunning = false
        super.onDestroy()
    }

    private fun syncInternal() {
        if (!::prefsStore.isInitialized) return
        if (prefsStore.isKidModeActive) {
            startTickingIfNeeded()
        } else {
            stopTicking()
            if (::overlayManager.isInitialized) {
                overlayManager.hide()
            }
        }
    }

    private fun startTickingIfNeeded() {
        if (isTicking) return
        isTicking = true
        handler.removeCallbacks(timerTick)
        handler.post(timerTick)
    }

    private fun stopTicking() {
        isTicking = false
        handler.removeCallbacks(timerTick)
    }

    private fun runTimerCycle() {
        if (!prefsStore.isKidModeActive) {
            stopTicking()
            overlayManager.hide()
            return
        }

        val now = System.currentTimeMillis()
        if (prefsStore.isClockRollbackDetected(now)) {
            prefsStore.markLocked()
        }

        val remainingMs = prefsStore.remainingTimeMs(now)
        val isKidsModForeground = KidLauncherActivity.isForeground || ParentalGateActivity.isForeground

        if (prefsStore.isLocked || remainingMs <= 0L) {
            prefsStore.markLocked()
            overlayManager.hide()
            if (!isKidsModForeground) {
                redirectToKidLauncher()
            }
            return
        }

        if (isKidsModForeground) {
            overlayManager.hide()
            return
        }

        overlayManager.showOrUpdate(
            formattedTime = PrefsStore.formatRemainingTime(remainingMs),
            isWarning = remainingMs <= WARNING_THRESHOLD_MS
        )
    }

    private fun isPackageAllowed(pkg: String): Boolean {
        if (pkg == packageName) return true
        if (pkg in NEVER_ALLOW_PACKAGES) return false
        return pkg in prefsStore.allowlistedPackages
    }

    private fun redirectToKidLauncher() {
        val elapsed = SystemClock.elapsedRealtime()
        if (elapsed - lastRedirectElapsedMs < REDIRECT_COOLDOWN_MS) return
        lastRedirectElapsedMs = elapsed
        runCatching { KidLauncherActivity.launch(this) }
    }

    companion object {
        private const val TICK_INTERVAL_MS = 1_000L
        private const val REDIRECT_COOLDOWN_MS = 400L
        private const val WARNING_THRESHOLD_MS = 60_000L

        private val NEVER_ALLOW_PACKAGES = InstalledAppsLoader.EXCLUDED_PACKAGES

        // Transient system UI (volume slider, toasts) should not kick kids out of allowed apps.
        private val IGNORED_TRANSIENT_PACKAGES = setOf(
            "com.android.systemui",
            "android"
        )

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        private var instance: KioskAccessibilityService? = null

        fun syncSessionState(context: Context) {
            val service = instance ?: return
            service.handler.post { service.syncInternal() }
        }

        fun isEnabled(context: Context): Boolean {
            if (isRunning) return true
            return try {
                val accessibilityEnabled = Settings.Secure.getInt(
                    context.contentResolver,
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    0
                )
                if (accessibilityEnabled != 1) return false

                val enabledServices = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false

                val expected = ComponentName(
                    context.packageName,
                    KioskAccessibilityService::class.java.name
                )
                val full = expected.flattenToString()
                val short = expected.flattenToShortString()
                enabledServices.split(':').any { entry ->
                    entry.equals(full, ignoreCase = true) || entry.equals(short, ignoreCase = true)
                }
            } catch (_: Exception) {
                false
            }
        }
    }
}
