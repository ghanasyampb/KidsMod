package com.kidsmod.tv.gate

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.animation.CycleInterpolator
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.kidsmod.tv.R
import com.kidsmod.tv.data.PrefsStore
import com.kidsmod.tv.data.PrefsStore.GateMode
import com.kidsmod.tv.launcher.KidLauncherActivity
import com.kidsmod.tv.setup.SetupActivity

class ParentalGateActivity : Activity() {

    private lateinit var prefsStore: PrefsStore
    private lateinit var layoutPromptColumn: LinearLayout
    private lateinit var gridKeypad: GridLayout
    private lateinit var tvMathQuestion: TextView
    private lateinit var tvAnswerInput: TextView
    private lateinit var tvGateFeedback: TextView
    private lateinit var tvGateHint: TextView

    private val enteredInput = StringBuilder(8)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activityMode: String = MODE_ENTER
    private var activeGateMode: GateMode = GateMode.MATH
    private var currentChallenge: MathGateGenerator.Challenge? = null
    private var pendingSetupSecret: String? = null
    private var isLockedOut: Boolean = false

    private val lockoutTickRunnable = object : Runnable {
        override fun run() {
            val remainingMs = prefsStore.remainingLockoutMs()
            if (remainingMs > 0L) {
                isLockedOut = true
                val remainingSec = ((remainingMs + 999L) / 1000L).toInt()
                tvGateFeedback.text = getString(R.string.gate_lockout_countdown, remainingSec)
                tvGateFeedback.visibility = View.VISIBLE
                mainHandler.postDelayed(this, LOCKOUT_TICK_MS)
            } else {
                isLockedOut = false
                tvGateFeedback.visibility = View.INVISIBLE
                if (isUnlockMode() && activeGateMode == GateMode.MATH) {
                    loadNewChallenge(excludeAnswer = currentChallenge?.answer)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_parental_gate)

        prefsStore = PrefsStore(this)
        activityMode = intent.getStringExtra(EXTRA_MODE) ?: MODE_ENTER
        activeGateMode = when (activityMode) {
            MODE_SETUP_PIN -> GateMode.PIN
            MODE_SETUP_DPAD -> GateMode.DPAD_SEQ
            else -> prefsStore.gateMode
        }

        val tvTitle = findViewById<TextView>(R.id.tvGateTitle)
        val tvSubtitle = findViewById<TextView>(R.id.tvGateSubtitle)
        layoutPromptColumn = findViewById(R.id.layoutPromptColumn)
        gridKeypad = findViewById(R.id.gridKeypad)
        tvMathQuestion = findViewById(R.id.tvMathQuestion)
        tvAnswerInput = findViewById(R.id.tvAnswerInput)
        tvGateFeedback = findViewById(R.id.tvGateFeedback)
        tvGateHint = findViewById(R.id.tvGateHint)
        findViewById<TextView>(R.id.tvVersionBadge).text = formatAppVersion(this)

        configureHeader(tvTitle, tvSubtitle)
        configureInputMode()
    }

    override fun onResume() {
        super.onResume()
        isForeground = true
        if (isUnlockMode()) {
            refreshLockoutState()
        }
    }

    override fun onPause() {
        isForeground = false
        mainHandler.removeCallbacks(lockoutTickRunnable)
        super.onPause()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (activeGateMode == GateMode.DPAD_SEQ) {
            return handleDpadSequenceKey(keyCode, event)
        }

        if (isLockedOut) {
            return when (keyCode) {
                KeyEvent.KEYCODE_BACK -> super.onKeyDown(keyCode, event)
                else -> true
            }
        }

        when (keyCode) {
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                appendDigit(keyCode - KeyEvent.KEYCODE_0)
                return true
            }
            KeyEvent.KEYCODE_DEL -> {
                removeLastChar()
                return true
            }
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (currentFocus !is Button) {
                    submitInput()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun handleDpadSequenceKey(keyCode: Int, event: KeyEvent?): Boolean {
        if ((event?.repeatCount ?: 0) > 0) return true

        if (isLockedOut) {
            return when (keyCode) {
                KeyEvent.KEYCODE_BACK -> super.onKeyDown(keyCode, event)
                else -> true
            }
        }

        val dirChar = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> 'U'
            KeyEvent.KEYCODE_DPAD_DOWN -> 'D'
            KeyEvent.KEYCODE_DPAD_LEFT -> 'L'
            KeyEvent.KEYCODE_DPAD_RIGHT -> 'R'
            else -> null
        }
        if (dirChar != null) {
            if (enteredInput.length < PrefsStore.MAX_DPAD_SEQ_LENGTH) {
                tvGateFeedback.visibility = View.INVISIBLE
                enteredInput.append(dirChar)
                updateInputDisplay()
            }
            return true
        }

        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                submitInput()
                true
            }
            KeyEvent.KEYCODE_DEL -> {
                clearInput()
                true
            }
            KeyEvent.KEYCODE_BACK -> {
                if (enteredInput.isNotEmpty()) {
                    clearInput()
                    true
                } else {
                    super.onKeyDown(keyCode, event)
                }
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    private fun configureHeader(tvTitle: TextView, tvSubtitle: TextView) {
        when (activityMode) {
            MODE_EXIT -> {
                tvTitle.setText(R.string.gate_title_exit)
                tvSubtitle.setText(R.string.gate_subtitle_exit)
            }
            MODE_SETUP_PIN -> {
                tvTitle.setText(R.string.gate_setup_pin_title)
                tvSubtitle.setText(R.string.gate_setup_pin_subtitle)
            }
            MODE_SETUP_DPAD -> {
                tvTitle.setText(R.string.gate_setup_dpad_title)
                tvSubtitle.setText(R.string.gate_setup_dpad_subtitle)
            }
            else -> {
                tvTitle.setText(R.string.gate_title_enter)
                tvSubtitle.setText(R.string.gate_subtitle_enter)
            }
        }
    }

    private fun configureInputMode() {
        when (activeGateMode) {
            GateMode.MATH -> {
                gridKeypad.visibility = View.VISIBLE
                tvGateHint.visibility = View.GONE
                setupKeypad()
                loadNewChallenge()
                findViewById<Button>(R.id.btnKey1).requestFocus()
            }
            GateMode.PIN -> {
                gridKeypad.visibility = View.VISIBLE
                setupKeypad()
                if (activityMode == MODE_SETUP_PIN) {
                    tvMathQuestion.setText(R.string.gate_setup_pin_step1)
                    tvGateHint.text = getString(R.string.gate_adb_reset_hint, packageName)
                    tvGateHint.visibility = View.VISIBLE
                } else {
                    tvMathQuestion.setText(R.string.gate_pin_prompt)
                    tvGateHint.visibility = View.GONE
                }
                updateInputDisplay()
                findViewById<Button>(R.id.btnKey1).requestFocus()
            }
            GateMode.DPAD_SEQ -> {
                gridKeypad.visibility = View.GONE
                layoutPromptColumn.setPaddingRelative(0, 0, 0, 0)
                if (activityMode == MODE_SETUP_DPAD) {
                    tvMathQuestion.setText(R.string.gate_setup_dpad_step1)
                    tvGateHint.text = getString(R.string.gate_dpad_hint) +
                        "  •  " + getString(R.string.gate_adb_reset_hint, packageName)
                } else {
                    tvMathQuestion.setText(R.string.gate_dpad_prompt)
                    tvGateHint.setText(R.string.gate_dpad_hint)
                }
                tvGateHint.visibility = View.VISIBLE
                updateInputDisplay()
            }
        }
    }

    private fun setupKeypad() {
        val focusListener = View.OnFocusChangeListener { view, hasFocus ->
            val targetScale = if (hasFocus) 1.05f else 1.0f
            view.animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(100L)
                .start()
        }

        val digitButtonIds = listOf(
            R.id.btnKey0 to 0,
            R.id.btnKey1 to 1,
            R.id.btnKey2 to 2,
            R.id.btnKey3 to 3,
            R.id.btnKey4 to 4,
            R.id.btnKey5 to 5,
            R.id.btnKey6 to 6,
            R.id.btnKey7 to 7,
            R.id.btnKey8 to 8,
            R.id.btnKey9 to 9
        )

        for ((id, digit) in digitButtonIds) {
            findViewById<Button>(id).apply {
                onFocusChangeListener = focusListener
                setOnClickListener { appendDigit(digit) }
            }
        }

        findViewById<Button>(R.id.btnKeyClear).apply {
            onFocusChangeListener = focusListener
            setOnClickListener { clearInput() }
        }

        findViewById<Button>(R.id.btnKeyOk).apply {
            onFocusChangeListener = focusListener
            setOnClickListener { submitInput() }
        }
    }

    private fun loadNewChallenge(excludeAnswer: Int? = null) {
        val challenge = MathGateGenerator.nextChallenge(excludeAnswer)
        currentChallenge = challenge
        tvMathQuestion.text = challenge.question
        updateInputDisplay()
    }

    private fun appendDigit(digit: Int) {
        if (isLockedOut) return
        val maxLen = if (activeGateMode == GateMode.PIN) PrefsStore.MAX_PIN_LENGTH else MAX_MATH_DIGITS
        if (enteredInput.length >= maxLen) return
        tvGateFeedback.visibility = View.INVISIBLE
        enteredInput.append(digit)
        updateInputDisplay()
    }

    private fun removeLastChar() {
        if (isLockedOut || enteredInput.isEmpty()) return
        enteredInput.deleteCharAt(enteredInput.length - 1)
        updateInputDisplay()
    }

    private fun clearInput() {
        if (isLockedOut) return
        enteredInput.setLength(0)
        tvGateFeedback.visibility = View.INVISIBLE
        updateInputDisplay()
    }

    private fun updateInputDisplay() {
        tvAnswerInput.text = when (activeGateMode) {
            GateMode.MATH -> {
                if (enteredInput.isEmpty()) "_ _" else enteredInput.toString()
            }
            GateMode.PIN -> {
                if (enteredInput.isEmpty()) {
                    "_ _ _ _"
                } else {
                    buildSpacedSymbols('\u2022', enteredInput.length)
                }
            }
            GateMode.DPAD_SEQ -> {
                if (enteredInput.isEmpty()) {
                    "\u25CB \u25CB \u25CB \u25CB"
                } else {
                    buildSpacedSymbols('\u25CF', enteredInput.length)
                }
            }
        }
    }

    private fun buildSpacedSymbols(symbol: Char, count: Int): String {
        val sb = StringBuilder(count * 2)
        for (i in 0 until count) {
            if (i > 0) sb.append(' ')
            sb.append(symbol)
        }
        return sb.toString()
    }

    private fun submitInput() {
        if (isLockedOut) return

        when (activityMode) {
            MODE_SETUP_PIN -> submitSetupPin()
            MODE_SETUP_DPAD -> submitSetupDpad()
            else -> submitUnlock()
        }
    }

    private fun submitSetupPin() {
        val candidate = enteredInput.toString()
        if (!PrefsStore.isValidPin(candidate)) {
            showShakeFeedback(getString(R.string.gate_pin_length_error))
            return
        }

        val firstEntry = pendingSetupSecret
        if (firstEntry == null) {
            pendingSetupSecret = candidate
            enteredInput.setLength(0)
            tvGateFeedback.visibility = View.INVISIBLE
            tvMathQuestion.setText(R.string.gate_setup_pin_step2)
            updateInputDisplay()
        } else if (firstEntry == candidate) {
            prefsStore.setPinGate(candidate)
            setResult(RESULT_OK)
            finish()
        } else {
            pendingSetupSecret = null
            enteredInput.setLength(0)
            tvMathQuestion.setText(R.string.gate_setup_pin_step1)
            updateInputDisplay()
            showShakeFeedback(getString(R.string.gate_pin_mismatch))
        }
    }

    private fun submitSetupDpad() {
        val candidate = enteredInput.toString()
        if (!PrefsStore.isValidDpadSequence(candidate)) {
            showShakeFeedback(getString(R.string.gate_dpad_length_error))
            return
        }

        val firstEntry = pendingSetupSecret
        if (firstEntry == null) {
            pendingSetupSecret = candidate
            enteredInput.setLength(0)
            tvGateFeedback.visibility = View.INVISIBLE
            tvMathQuestion.setText(R.string.gate_setup_dpad_step2)
            updateInputDisplay()
        } else if (firstEntry == candidate) {
            prefsStore.setDpadSequenceGate(candidate)
            setResult(RESULT_OK)
            finish()
        } else {
            pendingSetupSecret = null
            enteredInput.setLength(0)
            tvMathQuestion.setText(R.string.gate_setup_dpad_step1)
            updateInputDisplay()
            showShakeFeedback(getString(R.string.gate_dpad_mismatch))
        }
    }

    private fun submitUnlock() {
        val input = enteredInput.toString()
        val isCorrect = when (activeGateMode) {
            GateMode.MATH -> {
                val challenge = currentChallenge
                challenge != null && input.toIntOrNull() == challenge.answer
            }
            GateMode.PIN -> {
                if (!PrefsStore.isValidPin(input)) {
                    showShakeFeedback(getString(R.string.gate_pin_length_error))
                    return
                }
                prefsStore.verifyGateSecret(GateMode.PIN, input)
            }
            GateMode.DPAD_SEQ -> {
                if (!PrefsStore.isValidDpadSequence(input)) {
                    showShakeFeedback(getString(R.string.gate_dpad_length_error))
                    return
                }
                prefsStore.verifyGateSecret(GateMode.DPAD_SEQ, input)
            }
        }

        if (isCorrect) {
            prefsStore.resetGateAttempts()
            if (activityMode == MODE_EXIT) {
                KidLauncherActivity.exitKidMode(this)
            } else {
                startActivity(Intent(this, SetupActivity::class.java))
            }
            finish()
            return
        }

        enteredInput.setLength(0)
        val lockoutMs = prefsStore.recordFailedGateAttempt()
        if (lockoutMs > 0L) {
            updateInputDisplay()
            shakeAnswerBox()
            refreshLockoutState()
            return
        }

        val remaining = prefsStore.remainingAttemptsBeforeLockout()
        val errorMsg = when (activeGateMode) {
            GateMode.MATH -> {
                loadNewChallenge(excludeAnswer = currentChallenge?.answer)
                getString(R.string.gate_wrong_math_attempts, remaining)
            }
            GateMode.PIN -> {
                updateInputDisplay()
                getString(R.string.gate_wrong_pin, remaining)
            }
            GateMode.DPAD_SEQ -> {
                updateInputDisplay()
                getString(R.string.gate_wrong_dpad, remaining)
            }
        }
        showShakeFeedback(errorMsg)
    }

    private fun refreshLockoutState() {
        mainHandler.removeCallbacks(lockoutTickRunnable)
        if (prefsStore.remainingLockoutMs() > 0L) {
            lockoutTickRunnable.run()
        } else {
            isLockedOut = false
        }
    }

    private fun showShakeFeedback(message: String) {
        tvGateFeedback.text = message
        tvGateFeedback.visibility = View.VISIBLE
        shakeAnswerBox()
    }

    private fun shakeAnswerBox() {
        tvAnswerInput.animate()
            .translationX(12f)
            .setDuration(250L)
            .setInterpolator(CycleInterpolator(3f))
            .withEndAction { tvAnswerInput.translationX = 0f }
            .start()
    }

    private fun isUnlockMode(): Boolean {
        return activityMode == MODE_ENTER || activityMode == MODE_EXIT
    }

    companion object {
        const val EXTRA_MODE = "extra_mode"
        const val MODE_ENTER = "mode_enter"
        const val MODE_EXIT = "mode_exit"
        const val MODE_SETUP_PIN = "mode_setup_pin"
        const val MODE_SETUP_DPAD = "mode_setup_dpad"

        private const val MAX_MATH_DIGITS = 3
        private const val LOCKOUT_TICK_MS = 500L

        @Volatile
        var isForeground: Boolean = false

        fun createExitIntent(context: Context): Intent {
            return Intent(context, ParentalGateActivity::class.java).apply {
                putExtra(EXTRA_MODE, MODE_EXIT)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        }

        fun createSetupPinIntent(context: Context): Intent {
            return Intent(context, ParentalGateActivity::class.java).apply {
                putExtra(EXTRA_MODE, MODE_SETUP_PIN)
            }
        }

        fun createSetupDpadIntent(context: Context): Intent {
            return Intent(context, ParentalGateActivity::class.java).apply {
                putExtra(EXTRA_MODE, MODE_SETUP_DPAD)
            }
        }

        fun formatAppVersion(context: Context): String {
            return try {
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageInfo(
                        context.packageName,
                        PackageManager.PackageInfoFlags.of(0L)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getPackageInfo(context.packageName, 0)
                }
                val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    info.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    info.versionCode.toLong()
                }
                "v${info.versionName ?: "?"} ($code)"
            } catch (_: Exception) {
                ""
            }
        }
    }
}
