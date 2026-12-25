package com.kidsmod.tv.setup

import android.app.Activity
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.kidsmod.tv.R
import com.kidsmod.tv.data.PrefsStore
import com.kidsmod.tv.gate.ParentalGateActivity
import com.kidsmod.tv.launcher.AppAdapter
import com.kidsmod.tv.launcher.InstalledAppsLoader
import com.kidsmod.tv.launcher.KidLauncherActivity
import com.kidsmod.tv.service.KioskAccessibilityService
import com.kidsmod.tv.service.KioskWatchdogService

class SetupActivity : Activity() {

    private lateinit var prefsStore: PrefsStore
    private lateinit var tvPermissionStatus: TextView
    private lateinit var btnEnableProtection: Button
    private lateinit var tvAppsHeader: TextView
    private lateinit var tvGateResetHint: TextView
    private lateinit var appAdapter: AppAdapter

    private val mainHandler = Handler(Looper.getMainLooper())
    private var selectedDurationMs: Long = PrefsStore.DEFAULT_DURATION_MS
    private lateinit var durationButtons: List<Pair<Button, Long>>
    private lateinit var gateModeButtons: List<Pair<Button, PrefsStore.GateMode>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)

        prefsStore = PrefsStore(this)
        selectedDurationMs = prefsStore.sessionDurationMs

        tvPermissionStatus = findViewById(R.id.tvPermissionStatus)
        btnEnableProtection = findViewById(R.id.btnEnableProtection)
        tvAppsHeader = findViewById(R.id.tvAppsHeader)
        tvGateResetHint = findViewById(R.id.tvGateResetHint)
        tvGateResetHint.text = getString(R.string.setup_lock_adb_reset, packageName)
        findViewById<TextView>(R.id.tvVersionBadge).text =
            ParentalGateActivity.formatAppVersion(this)

        btnEnableProtection.apply {
            setOnFocusChangeListener { view, hasFocus ->
                val scale = if (hasFocus) 1.05f else 1.0f
                view.animate().scaleX(scale).scaleY(scale).setDuration(100L).start()
            }
            setOnClickListener { openAccessibilitySettings() }
        }

        setupDurationButtons()
        setupGateModeButtons()
        setupStartButton()
        setupAppsGrid()
        loadAppsAsync()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionBanner()
        updateGateModeSelection()
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_SETUP_GATE && resultCode == RESULT_OK) {
            updateGateModeSelection()
            val messageRes = when (prefsStore.gateMode) {
                PrefsStore.GateMode.PIN -> R.string.setup_lock_saved_pin
                PrefsStore.GateMode.DPAD_SEQ -> R.string.setup_lock_saved_dpad
                PrefsStore.GateMode.MATH -> R.string.setup_lock_saved_math
            }
            Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun setupDurationButtons() {
        val focusScale = View.OnFocusChangeListener { view, hasFocus ->
            val scale = if (hasFocus) 1.05f else 1.0f
            view.animate().scaleX(scale).scaleY(scale).setDuration(100L).start()
        }

        durationButtons = listOf(
            findViewById<Button>(R.id.btnDur15) to 15L * 60_000L,
            findViewById<Button>(R.id.btnDur30) to 30L * 60_000L,
            findViewById<Button>(R.id.btnDur45) to 45L * 60_000L,
            findViewById<Button>(R.id.btnDur60) to 60L * 60_000L,
            findViewById<Button>(R.id.btnDur90) to 90L * 60_000L
        )

        var initialFocusButton: Button? = null
        for ((button, durationMs) in durationButtons) {
            button.onFocusChangeListener = focusScale
            button.setOnClickListener {
                selectedDurationMs = durationMs
                updateDurationSelection()
            }
            if (durationMs == selectedDurationMs) {
                initialFocusButton = button
            }
        }
        if (initialFocusButton == null) {
            selectedDurationMs = PrefsStore.DEFAULT_DURATION_MS
            initialFocusButton = durationButtons.firstOrNull { it.second == selectedDurationMs }?.first
                ?: durationButtons.first().first
        }
        updateDurationSelection()
        initialFocusButton.requestFocus()
    }

    private fun updateDurationSelection() {
        for ((button, durationMs) in durationButtons) {
            button.isSelected = (durationMs == selectedDurationMs)
        }
    }

    private fun setupGateModeButtons() {
        val focusScale = View.OnFocusChangeListener { view, hasFocus ->
            val scale = if (hasFocus) 1.05f else 1.0f
            view.animate().scaleX(scale).scaleY(scale).setDuration(100L).start()
        }

        val btnMath = findViewById<Button>(R.id.btnGateMath)
        val btnPin = findViewById<Button>(R.id.btnGatePin)
        val btnDpad = findViewById<Button>(R.id.btnGateDpad)

        gateModeButtons = listOf(
            btnMath to PrefsStore.GateMode.MATH,
            btnPin to PrefsStore.GateMode.PIN,
            btnDpad to PrefsStore.GateMode.DPAD_SEQ
        )

        for ((button, _) in gateModeButtons) {
            button.onFocusChangeListener = focusScale
        }

        btnMath.setOnClickListener {
            prefsStore.setMathGate()
            updateGateModeSelection()
            Toast.makeText(this, R.string.setup_lock_saved_math, Toast.LENGTH_SHORT).show()
        }

        btnPin.setOnClickListener {
            @Suppress("DEPRECATION")
            startActivityForResult(ParentalGateActivity.createSetupPinIntent(this), REQ_SETUP_GATE)
        }

        btnDpad.setOnClickListener {
            @Suppress("DEPRECATION")
            startActivityForResult(ParentalGateActivity.createSetupDpadIntent(this), REQ_SETUP_GATE)
        }

        updateGateModeSelection()
    }

    private fun updateGateModeSelection() {
        val activeMode = prefsStore.gateMode
        for ((button, mode) in gateModeButtons) {
            button.isSelected = (mode == activeMode)
        }
        tvGateResetHint.visibility = if (activeMode == PrefsStore.GateMode.MATH) {
            View.INVISIBLE
        } else {
            View.VISIBLE
        }
    }

    private fun setupStartButton() {
        findViewById<Button>(R.id.btnStartKidMode).apply {
            setOnFocusChangeListener { view, hasFocus ->
                val scale = if (hasFocus) 1.05f else 1.0f
                view.animate().scaleX(scale).scaleY(scale).setDuration(100L).start()
            }
            setOnClickListener { startKidMode() }
        }
    }

    private fun setupAppsGrid() {
        appAdapter = AppAdapter(selectable = true) { entry ->
            appAdapter.toggleSelection(entry.packageName)
            updateAppsHeader(appAdapter.getSelectedPackages().size)
        }
        findViewById<RecyclerView>(R.id.rvSetupApps).apply {
            layoutManager = GridLayoutManager(this@SetupActivity, GRID_COLUMNS)
            adapter = appAdapter
            setHasFixedSize(true)
        }
        updateAppsHeader(prefsStore.allowlistedPackages.size)
    }

    private fun loadAppsAsync() {
        val savedSelection = prefsStore.allowlistedPackages
        Thread {
            val apps = InstalledAppsLoader.loadLaunchableApps(applicationContext)
            val validSaved = savedSelection.intersect(apps.map { it.packageName }.toSet())
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    appAdapter.submitList(apps, validSaved)
                    updateAppsHeader(validSaved.size)
                }
            }
        }.start()
    }

    private fun updateAppsHeader(selectedCount: Int) {
        tvAppsHeader.text = getString(R.string.setup_apps_label) + " ($selectedCount selected)"
    }

    private fun startKidMode() {
        val selectedPackages = appAdapter.getSelectedPackages()
        if (selectedPackages.isEmpty()) {
            Toast.makeText(this, R.string.setup_no_apps_selected, Toast.LENGTH_SHORT).show()
            return
        }
        prefsStore.startSession(selectedPackages, selectedDurationMs)
        KidLauncherActivity.setHomeAliasEnabled(this, true)
        KioskWatchdogService.startFallbackIfNeeded(this)
        KidLauncherActivity.launch(this)
        finish()
    }

    private fun refreshPermissionBanner() {
        val accessibilityEnabled = KioskAccessibilityService.isEnabled(this)
        val legacyReady = hasOverlayPermission(this) && hasUsageStatsPermission(this)

        when {
            accessibilityEnabled -> {
                btnEnableProtection.visibility = View.GONE
                tvPermissionStatus.setText(R.string.setup_perm_protection_active)
                tvPermissionStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_success))
            }
            legacyReady -> {
                btnEnableProtection.visibility = View.VISIBLE
                tvPermissionStatus.setText(R.string.setup_perm_legacy_ok)
                tvPermissionStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_success))
            }
            else -> {
                btnEnableProtection.visibility = View.VISIBLE
                tvPermissionStatus.setText(R.string.setup_perm_accessibility_hint)
                tvPermissionStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_warning))
            }
        }
    }

    private fun openAccessibilitySettings() {
        // 1. Try direct exported Android TV / AOSP Accessibility activities first.
        for (component in DIRECT_ACCESSIBILITY_COMPONENTS) {
            val intent = Intent().setComponent(component)
            if (tryStartSafeActivity(intent, matchDefaultOnly = false)) {
                return
            }
        }

        // 2. Try standard ACTION_ACCESSIBILITY_SETTINGS only if it does not resolve to a TV stub.
        val accessibilityIntent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        if (tryStartSafeActivity(accessibilityIntent, matchDefaultOnly = true)) {
            return
        }

        // 3. Final fallback: open TV Settings (or MainSettings) with clear navigation guidance.
        val launchedSettings =
            tryStartSafeActivity(Intent(Settings.ACTION_SETTINGS), matchDefaultOnly = true) ||
                tryStartSafeActivity(
                    Intent().setComponent(TV_MAIN_SETTINGS_COMPONENT),
                    matchDefaultOnly = false
                )

        if (launchedSettings || !isFinishing) {
            Toast.makeText(
                this,
                R.string.setup_perm_accessibility_fallback_toast,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun tryStartSafeActivity(intent: Intent, matchDefaultOnly: Boolean): Boolean {
        val activityInfo = resolveActivityInfo(intent, matchDefaultOnly) ?: return false
        if (!activityInfo.exported || isStubActivity(activityInfo)) {
            return false
        }
        return try {
            startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveActivityInfo(intent: Intent, matchDefaultOnly: Boolean): ActivityInfo? {
        val flags = if (matchDefaultOnly) PackageManager.MATCH_DEFAULT_ONLY else 0
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(intent, flags)
        }
        return resolveInfo?.activityInfo
    }

    private fun isStubActivity(activityInfo: ActivityInfo): Boolean {
        val className = activityInfo.name.orEmpty()
        val pkgName = activityInfo.packageName.orEmpty()
        if (pkgName.contains("frameworkpackagestubs", ignoreCase = true)) {
            return true
        }
        return STUB_NAME_MARKERS.any { marker ->
            className.contains(marker, ignoreCase = true)
        }
    }

    companion object {
        private const val GRID_COLUMNS = 4
        private const val REQ_SETUP_GATE = 1001

        private val TV_MAIN_SETTINGS_COMPONENT = ComponentName(
            "com.android.tv.settings",
            "com.android.tv.settings.MainSettings"
        )

        private val DIRECT_ACCESSIBILITY_COMPONENTS = listOf(
            ComponentName(
                "com.android.tv.settings",
                "com.android.tv.settings.accessibility.AccessibilityActivity"
            ),
            ComponentName(
                "com.android.tv.settings",
                "com.android.tv.settings.system.AccessibilityActivity"
            ),
            ComponentName(
                "com.android.tv.settings",
                "com.android.tv.settings.device.AccessibilityActivity"
            ),
            ComponentName(
                "com.android.settings",
                "com.android.settings.Settings\$AccessibilitySettingsActivity"
            )
        )

        private val STUB_NAME_MARKERS = listOf(
            "Stub",
            "NotSupported",
            "Unsupported",
            "Fallback"
        )

        fun hasOverlayPermission(context: Context): Boolean {
            return Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                Settings.canDrawOverlays(context)
        }

        fun hasUsageStatsPermission(context: Context): Boolean {
            return try {
                val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                    ?: return false
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(),
                        context.packageName
                    )
                } else {
                    @Suppress("DEPRECATION")
                    appOps.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(),
                        context.packageName
                    )
                }
                mode == AppOpsManager.MODE_ALLOWED
            } catch (_: Exception) {
                false
            }
        }
    }
}
