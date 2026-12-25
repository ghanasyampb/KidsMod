package com.kidsmod.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kidsmod.tv.R
import com.kidsmod.tv.data.PrefsStore
import com.kidsmod.tv.gate.ParentalGateActivity
import com.kidsmod.tv.launcher.InstalledAppsLoader
import com.kidsmod.tv.launcher.KidLauncherActivity
import com.kidsmod.tv.overlay.CountdownOverlayManager
import com.kidsmod.tv.setup.SetupActivity

class KioskWatchdogService : Service() {

    private lateinit var prefsStore: PrefsStore
    private lateinit var overlayManager: CountdownOverlayManager
    private var usageStatsManager: UsageStatsManager? = null

    private val handler = Handler(Looper.getMainLooper())
    private val reusableEvent = UsageEvents.Event()

    private var lastKnownForegroundPackage: String? = null
    private var lastRedirectElapsedMs: Long = 0L
    private var isTicking = false

    private val watchdogTick = object : Runnable {
        override fun run() {
            if (!isTicking) return
            runWatchdogCycle()
            if (isTicking) {
                handler.postDelayed(this, TICK_INTERVAL_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefsStore = PrefsStore(this)
        overlayManager = CountdownOverlayManager(this)
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        promoteToForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        promoteToForeground()
        if (!prefsStore.isKidModeActive || KioskAccessibilityService.isRunning) {
            overlayManager.hide()
            stopSelf()
            return START_NOT_STICKY
        }

        if (!isTicking) {
            isTicking = true
            handler.removeCallbacks(watchdogTick)
            handler.post(watchdogTick)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isTicking = false
        handler.removeCallbacks(watchdogTick)
        overlayManager.hide()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun runWatchdogCycle() {
        if (!prefsStore.isKidModeActive || KioskAccessibilityService.isRunning) {
            isTicking = false
            overlayManager.hide()
            stopSelf()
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
            lastKnownForegroundPackage = packageName
            overlayManager.hide()
            return
        }

        val detectedPkg = queryLatestForegroundPackage(now)
        if (detectedPkg != null) {
            lastKnownForegroundPackage = detectedPkg
        }

        val currentPkg = lastKnownForegroundPackage
        if (currentPkg != null && !isPackageAllowed(currentPkg)) {
            redirectToKidLauncher()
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

    private fun queryLatestForegroundPackage(nowMs: Long): String? {
        val usm = usageStatsManager ?: return null
        return try {
            val events = usm.queryEvents(nowMs - USAGE_QUERY_WINDOW_MS, nowMs) ?: return null
            var latestPkg: String? = null
            var latestTime = Long.MIN_VALUE
            val resumeEventType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_FOREGROUND
            }

            while (events.hasNextEvent()) {
                events.getNextEvent(reusableEvent)
                if (reusableEvent.eventType == resumeEventType &&
                    reusableEvent.timeStamp >= latestTime
                ) {
                    val pkg = reusableEvent.packageName
                    if (!pkg.isNullOrEmpty()) {
                        latestPkg = pkg
                        latestTime = reusableEvent.timeStamp
                    }
                }
            }
            latestPkg
        } catch (_: Exception) {
            null
        }
    }

    private fun redirectToKidLauncher() {
        val elapsed = SystemClock.elapsedRealtime()
        if (elapsed - lastRedirectElapsedMs < REDIRECT_COOLDOWN_MS) return
        lastRedirectElapsedMs = elapsed
        runCatching { KidLauncherActivity.launch(this) }
    }

    private fun promoteToForeground() {
        ensureNotificationChannel()
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
            // Avoid crashing if foreground start restrictions apply unexpectedly.
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_kidsmod_icon)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "kidsmod_watchdog_channel"
        private const val NOTIFICATION_ID = 1001
        private const val TICK_INTERVAL_MS = 350L
        private const val USAGE_QUERY_WINDOW_MS = 5_000L
        private const val REDIRECT_COOLDOWN_MS = 500L
        private const val WARNING_THRESHOLD_MS = 60_000L

        private val NEVER_ALLOW_PACKAGES = InstalledAppsLoader.EXCLUDED_PACKAGES

        fun startFallbackIfNeeded(context: Context) {
            KioskAccessibilityService.syncSessionState(context)
            if (KioskAccessibilityService.isEnabled(context)) {
                stop(context)
                return
            }
            val hasLegacyPermissions = SetupActivity.hasOverlayPermission(context) ||
                SetupActivity.hasUsageStatsPermission(context)
            if (hasLegacyPermissions) {
                start(context)
            }
        }

        fun start(context: Context) {
            val intent = Intent(context, KioskWatchdogService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, KioskWatchdogService::class.java)
            runCatching {
                context.stopService(intent)
            }
        }
    }
}
