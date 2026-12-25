package com.kidsmod.tv.setup

import android.app.Activity
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import com.kidsmod.tv.service.KioskWatchdogService

class SetupActivity : Activity() {

    private lateinit var prefsStore: PrefsStore
    private lateinit var tvPermissionStatus: TextView
    private lateinit var btnGrantOverlay: Button
    private lateinit var btnGrantUsage: Button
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
        btnGrantOverlay = findViewById(R.id.btnGrantOverlay)
        btnGrantUsage = findViewById(R.id.btnGrantUsage)
        tvAppsHeader = findViewById(R.id.tvAppsHeader)
        tvGateResetHint = findViewById(R.id.tvGateResetHint)
        tvGateResetHint.text = getString(R.string.setup_lock_adb_reset, packageName)

        btnGrantOverlay.setOnClickListener { openOverlaySettings() }
        btnGrantUsage.setOnClickListener { openUsageAccessSettings() }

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
        KioskWatchdogService.start(this)
        KidLauncherActivity.launch(this)
        finish()
    }

    private fun refreshPermissionBanner() {
        val hasOverlay = hasOverlayPermission(this)
        val hasUsage = hasUsageStatsPermission(this)

        btnGrantOverlay.visibility = if (hasOverlay) View.GONE else View.VISIBLE
        btnGrantUsage.visibility = if (hasUsage) View.GONE else View.VISIBLE

        when {
            hasOverlay && hasUsage -> {
                tvPermissionStatus.setText(R.string.setup_perm_all_ok)
                tvPermissionStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_success))
            }
            !hasOverlay && !hasUsage -> {
                tvPermissionStatus.text = getString(R.string.setup_perm_overlay_missing) +
                    " • " + getString(R.string.setup_perm_usage_missing)
                tvPermissionStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_warning))
            }
            !hasOverlay -> {
                tvPermissionStatus.setText(R.string.setup_perm_overlay_missing)
                tvPermissionStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_warning))
            }
            else -> {
                tvPermissionStatus.setText(R.string.setup_perm_usage_missing)
                tvPermissionStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_warning))
            }
        }
    }

    private fun openOverlaySettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                getString(R.string.setup_perm_adb_hint, packageName),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                getString(R.string.setup_perm_adb_hint, packageName),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    companion object {
        private const val GRID_COLUMNS = 4
        private const val REQ_SETUP_GATE = 1001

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
