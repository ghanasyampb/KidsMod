package com.kidsmod.tv.launcher

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.kidsmod.tv.R
import com.kidsmod.tv.data.PrefsStore
import com.kidsmod.tv.gate.ParentalGateActivity
import com.kidsmod.tv.service.KioskAccessibilityService
import com.kidsmod.tv.service.KioskWatchdogService

class KidLauncherActivity : Activity() {

    private lateinit var prefsStore: PrefsStore
    private lateinit var layoutKidGrid: LinearLayout
    private lateinit var layoutTimesUp: LinearLayout
    private lateinit var tvRemainingTime: TextView
    private lateinit var tvEmptyApps: TextView
    private lateinit var rvKidApps: RecyclerView
    private lateinit var btnParentExit: Button
    private lateinit var btnParentUnlock: Button
    private lateinit var appAdapter: AppAdapter

    private val uiHandler = Handler(Looper.getMainLooper())
    private var loadedAllowlist: Set<String> = emptySet()

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isForeground) return
            updateTimerOrLockState()
            uiHandler.postDelayed(this, TICK_INTERVAL_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_kid_launcher)

        prefsStore = PrefsStore(this)
        layoutKidGrid = findViewById(R.id.layoutKidGrid)
        layoutTimesUp = findViewById(R.id.layoutTimesUp)
        tvRemainingTime = findViewById(R.id.tvRemainingTime)
        tvEmptyApps = findViewById(R.id.tvEmptyApps)
        rvKidApps = findViewById(R.id.rvKidApps)
        btnParentExit = findViewById(R.id.btnParentExit)
        btnParentUnlock = findViewById(R.id.btnParentUnlock)

        val focusScale = View.OnFocusChangeListener { view, hasFocus ->
            val scale = if (hasFocus) 1.05f else 1.0f
            view.animate().scaleX(scale).scaleY(scale).setDuration(100L).start()
        }

        btnParentExit.apply {
            onFocusChangeListener = focusScale
            setOnClickListener { startActivity(ParentalGateActivity.createExitIntent(this@KidLauncherActivity)) }
        }
        btnParentUnlock.apply {
            onFocusChangeListener = focusScale
            setOnClickListener { startActivity(ParentalGateActivity.createExitIntent(this@KidLauncherActivity)) }
        }

        appAdapter = AppAdapter(selectable = false) { entry ->
            if (!prefsStore.isLocked && prefsStore.remainingTimeMs() > 0L) {
                InstalledAppsLoader.createLaunchIntent(this, entry.packageName)?.let { intent ->
                    runCatching { startActivity(intent) }
                }
            }
        }
        rvKidApps.apply {
            layoutManager = GridLayoutManager(this@KidLauncherActivity, GRID_COLUMNS)
            adapter = appAdapter
            setHasFixedSize(true)
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (::prefsStore.isInitialized) {
            updateTimerOrLockState()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!prefsStore.isKidModeActive) {
            setHomeAliasEnabled(this, false)
            KioskAccessibilityService.syncSessionState(this)
            KioskWatchdogService.stop(this)
            finish()
            return
        }

        isForeground = true
        // Self-healing sync: wake Accessibility timer or start legacy fallback if enabled.
        KioskWatchdogService.startFallbackIfNeeded(this)

        val currentAllowlist = prefsStore.allowlistedPackages
        if (loadedAllowlist != currentAllowlist || appAdapter.itemCount == 0) {
            loadedAllowlist = currentAllowlist
            loadAllowlistedAppsAsync(currentAllowlist)
        }

        updateTimerOrLockState()
        uiHandler.removeCallbacks(tickRunnable)
        uiHandler.postDelayed(tickRunnable, TICK_INTERVAL_MS)
    }

    override fun onPause() {
        isForeground = false
        uiHandler.removeCallbacks(tickRunnable)
        super.onPause()
    }

    @Deprecated("Back is intentionally blocked inside Kid Mode.")
    override fun onBackPressed() {
        // Back is intentionally blocked inside Kid Mode.
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_SETTINGS,
            KeyEvent.KEYCODE_SEARCH,
            KeyEvent.KEYCODE_ASSIST,
            KeyEvent.KEYCODE_VOICE_ASSIST -> true
            else -> super.onKeyDown(keyCode, event)
        }
    }

    private fun loadAllowlistedAppsAsync(allowlist: Set<String>) {
        Thread {
            val safeAllowlist = allowlist - InstalledAppsLoader.EXCLUDED_PACKAGES
            val apps = InstalledAppsLoader.loadAllowlistedApps(applicationContext, safeAllowlist)
            uiHandler.post {
                if (!isFinishing && !isDestroyed) {
                    appAdapter.submitList(apps)
                    tvEmptyApps.visibility = if (apps.isEmpty()) View.VISIBLE else View.GONE
                    rvKidApps.visibility = if (apps.isEmpty()) View.GONE else View.VISIBLE
                    if (layoutKidGrid.visibility == View.VISIBLE) {
                        requestInitialGridFocus()
                    }
                }
            }
        }.start()
    }

    private fun updateTimerOrLockState() {
        val now = System.currentTimeMillis()
        if (prefsStore.isClockRollbackDetected(now)) {
            prefsStore.markLocked()
        }
        val remainingMs = prefsStore.remainingTimeMs(now)
        if (prefsStore.isLocked || remainingMs <= 0L) {
            prefsStore.markLocked()
            showLockedState()
        } else {
            showActiveGridState(remainingMs)
        }
    }

    private fun showLockedState() {
        if (layoutTimesUp.visibility != View.VISIBLE) {
            layoutKidGrid.visibility = View.GONE
            layoutTimesUp.visibility = View.VISIBLE
            btnParentUnlock.requestFocus()
        } else if (!btnParentUnlock.isFocused) {
            btnParentUnlock.requestFocus()
        }
    }

    private fun showActiveGridState(remainingMs: Long) {
        val wasLockedVisible = layoutTimesUp.visibility == View.VISIBLE
        if (wasLockedVisible || layoutKidGrid.visibility != View.VISIBLE) {
            layoutTimesUp.visibility = View.GONE
            layoutKidGrid.visibility = View.VISIBLE
            requestInitialGridFocus()
        }

        tvRemainingTime.text = PrefsStore.formatRemainingTime(remainingMs)
        val colorRes = if (remainingMs <= WARNING_THRESHOLD_MS) {
            R.color.accent_warning
        } else {
            R.color.accent_primary
        }
        tvRemainingTime.setTextColor(ContextCompat.getColor(this, colorRes))

        if (currentFocus == null) {
            requestInitialGridFocus()
        }
    }

    private fun requestInitialGridFocus() {
        rvKidApps.post {
            if (layoutKidGrid.visibility != View.VISIBLE) return@post
            val firstTile = rvKidApps.findViewHolderForAdapterPosition(0)?.itemView
            if (firstTile != null) {
                firstTile.requestFocus()
            } else {
                btnParentExit.requestFocus()
            }
        }
    }

    companion object {
        private const val GRID_COLUMNS = 4
        private const val TICK_INTERVAL_MS = 1_000L
        private const val WARNING_THRESHOLD_MS = 60_000L
        private const val HOME_ALIAS_CLASS = "com.kidsmod.tv.KidHomeAlias"

        @Volatile
        var isForeground: Boolean = false

        fun setHomeAliasEnabled(context: Context, enabled: Boolean) {
            val component = ComponentName(context.packageName, HOME_ALIAS_CLASS)
            val newState = if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            context.packageManager.setComponentEnabledSetting(
                component,
                newState,
                PackageManager.DONT_KILL_APP
            )
        }

        fun launch(context: Context) {
            val intent = Intent(context, KidLauncherActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            context.startActivity(intent)
        }

        fun exitKidMode(context: Context) {
            PrefsStore(context).endSession()
            KioskAccessibilityService.syncSessionState(context)
            KioskWatchdogService.stop(context)
            setHomeAliasEnabled(context, false)

            // Return user cleanly to the stock TV launcher.
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(homeIntent) }
        }
    }
}
