package com.kidsmod.tv.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

class PrefsStore(context: Context) {

    enum class GateMode(val key: String) {
        MATH("MATH"),
        PIN("PIN"),
        DPAD_SEQ("DPAD_SEQ");

        companion object {
            fun fromKey(raw: String?): GateMode {
                return entries.firstOrNull { it.key == raw } ?: MATH
            }
        }
    }

    private val prefs: SharedPreferences = storageContext(context).getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    val isKidModeActive: Boolean
        get() = prefs.getBoolean(KEY_IS_KID_MODE_ACTIVE, false)

    val isLocked: Boolean
        get() = prefs.getBoolean(KEY_IS_LOCKED, false)

    val endTimestamp: Long
        get() = prefs.getLong(KEY_END_TIMESTAMP, 0L)

    val sessionDurationMs: Long
        get() = prefs.getLong(KEY_SESSION_DURATION_MS, DEFAULT_DURATION_MS)

    val allowlistedPackages: Set<String>
        get() = prefs.getStringSet(KEY_ALLOWLISTED_PACKAGES, emptySet())?.toSet() ?: emptySet()

    val gateMode: GateMode
        get() {
            val stored = GateMode.fromKey(prefs.getString(KEY_GATE_MODE, GateMode.MATH.key))
            if (stored != GateMode.MATH && prefs.getString(KEY_GATE_SECRET_HASH, null).isNullOrEmpty()) {
                return GateMode.MATH
            }
            return stored
        }

    val failedGateAttempts: Int
        get() = prefs.getInt(KEY_FAILED_GATE_ATTEMPTS, 0)

    val gateLockoutUntilMs: Long
        get() = prefs.getLong(KEY_GATE_LOCKOUT_UNTIL_MS, 0L)

    fun setMathGate() {
        prefs.edit()
            .putString(KEY_GATE_MODE, GateMode.MATH.key)
            .remove(KEY_GATE_SECRET_HASH)
            .putInt(KEY_FAILED_GATE_ATTEMPTS, 0)
            .putLong(KEY_GATE_LOCKOUT_UNTIL_MS, 0L)
            .commit()
    }

    fun setPinGate(pin: String): Boolean {
        if (!isValidPin(pin)) return false
        prefs.edit()
            .putString(KEY_GATE_MODE, GateMode.PIN.key)
            .putString(KEY_GATE_SECRET_HASH, sha256Hex(GateMode.PIN, pin))
            .putInt(KEY_FAILED_GATE_ATTEMPTS, 0)
            .putLong(KEY_GATE_LOCKOUT_UNTIL_MS, 0L)
            .commit()
        return true
    }

    fun setDpadSequenceGate(sequence: String): Boolean {
        if (!isValidDpadSequence(sequence)) return false
        prefs.edit()
            .putString(KEY_GATE_MODE, GateMode.DPAD_SEQ.key)
            .putString(KEY_GATE_SECRET_HASH, sha256Hex(GateMode.DPAD_SEQ, sequence))
            .putInt(KEY_FAILED_GATE_ATTEMPTS, 0)
            .putLong(KEY_GATE_LOCKOUT_UNTIL_MS, 0L)
            .commit()
        return true
    }

    fun verifyGateSecret(mode: GateMode, input: String): Boolean {
        val storedHash = prefs.getString(KEY_GATE_SECRET_HASH, null) ?: return false
        val candidateHash = sha256Hex(mode, input)
        return MessageDigest.isEqual(
            storedHash.toByteArray(StandardCharsets.UTF_8),
            candidateHash.toByteArray(StandardCharsets.UTF_8)
        )
    }

    fun remainingLockoutMs(nowMs: Long = System.currentTimeMillis()): Long {
        val until = gateLockoutUntilMs
        if (until <= nowMs) return 0L
        val remaining = until - nowMs
        if (remaining > GATE_LOCKOUT_DURATION_MS + CLOCK_ROLLBACK_TOLERANCE_MS) {
            resetGateAttempts()
            return 0L
        }
        return remaining
    }

    /**
     * Records a failed parental gate attempt.
     * Returns the lockout duration in ms if the threshold was reached, or 0L otherwise.
     */
    fun recordFailedGateAttempt(nowMs: Long = System.currentTimeMillis()): Long {
        val nextAttempts = failedGateAttempts + 1
        return if (nextAttempts >= MAX_FAILED_GATE_ATTEMPTS) {
            prefs.edit()
                .putInt(KEY_FAILED_GATE_ATTEMPTS, 0)
                .putLong(KEY_GATE_LOCKOUT_UNTIL_MS, nowMs + GATE_LOCKOUT_DURATION_MS)
                .commit()
            GATE_LOCKOUT_DURATION_MS
        } else {
            prefs.edit()
                .putInt(KEY_FAILED_GATE_ATTEMPTS, nextAttempts)
                .commit()
            0L
        }
    }

    fun remainingAttemptsBeforeLockout(): Int {
        return (MAX_FAILED_GATE_ATTEMPTS - failedGateAttempts).coerceAtLeast(0)
    }

    fun resetGateAttempts() {
        if (failedGateAttempts != 0 || gateLockoutUntilMs != 0L) {
            prefs.edit()
                .putInt(KEY_FAILED_GATE_ATTEMPTS, 0)
                .putLong(KEY_GATE_LOCKOUT_UNTIL_MS, 0L)
                .commit()
        }
    }

    fun startSession(
        allowlistedPackages: Set<String>,
        durationMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ) {
        prefs.edit()
            .putStringSet(KEY_ALLOWLISTED_PACKAGES, HashSet(allowlistedPackages))
            .putLong(KEY_SESSION_DURATION_MS, durationMs)
            .putLong(KEY_END_TIMESTAMP, nowMs + durationMs)
            .putBoolean(KEY_IS_KID_MODE_ACTIVE, true)
            .putBoolean(KEY_IS_LOCKED, false)
            .commit()
    }

    fun endSession() {
        prefs.edit()
            .putBoolean(KEY_IS_KID_MODE_ACTIVE, false)
            .putBoolean(KEY_IS_LOCKED, false)
            .putLong(KEY_END_TIMESTAMP, 0L)
            .commit()
    }

    fun markLocked() {
        if (!isLocked) {
            prefs.edit()
                .putBoolean(KEY_IS_LOCKED, true)
                .commit()
        }
    }

    fun remainingTimeMs(nowMs: Long = System.currentTimeMillis()): Long {
        if (!isKidModeActive || isLocked) return 0L
        return (endTimestamp - nowMs).coerceAtLeast(0L)
    }

    fun isClockRollbackDetected(nowMs: Long = System.currentTimeMillis()): Boolean {
        val duration = sessionDurationMs
        return isKidModeActive &&
            duration > 0L &&
            (endTimestamp - nowMs) > duration + CLOCK_ROLLBACK_TOLERANCE_MS
    }

    companion object {
        private const val PREFS_NAME = "kidsmod_prefs"

        private const val KEY_END_TIMESTAMP = "end_timestamp"
        private const val KEY_SESSION_DURATION_MS = "session_duration_ms"
        private const val KEY_IS_KID_MODE_ACTIVE = "is_kid_mode_active"
        private const val KEY_IS_LOCKED = "is_locked"
        private const val KEY_ALLOWLISTED_PACKAGES = "allowlisted_packages"

        private const val KEY_GATE_MODE = "gate_mode"
        private const val KEY_GATE_SECRET_HASH = "gate_secret_hash"
        private const val KEY_FAILED_GATE_ATTEMPTS = "failed_gate_attempts"
        private const val KEY_GATE_LOCKOUT_UNTIL_MS = "gate_lockout_until_ms"

        const val DEFAULT_DURATION_MS = 30L * 60_000L
        const val MIN_PIN_LENGTH = 4
        const val MAX_PIN_LENGTH = 6
        const val MIN_DPAD_SEQ_LENGTH = 4
        const val MAX_DPAD_SEQ_LENGTH = 8
        const val MAX_FAILED_GATE_ATTEMPTS = 5
        const val GATE_LOCKOUT_DURATION_MS = 30_000L
        private const val CLOCK_ROLLBACK_TOLERANCE_MS = 60_000L

        fun isValidPin(pin: String): Boolean {
            return pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it in '0'..'9' }
        }

        fun isValidDpadSequence(sequence: String): Boolean {
            return sequence.length in MIN_DPAD_SEQ_LENGTH..MAX_DPAD_SEQ_LENGTH &&
                sequence.all { it == 'U' || it == 'D' || it == 'L' || it == 'R' }
        }

        private fun sha256Hex(mode: GateMode, secret: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val payload = "kidsmod:v1:${mode.key}:$secret".toByteArray(StandardCharsets.UTF_8)
            val bytes = digest.digest(payload)
            val hex = StringBuilder(bytes.size * 2)
            for (b in bytes) {
                hex.append(String.format(Locale.US, "%02x", b.toInt() and 0xFF))
            }
            return hex.toString()
        }

        private fun storageContext(context: Context): Context {
            val appCtx = context.applicationContext ?: context
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                appCtx.createDeviceProtectedStorageContext()
            } else {
                appCtx
            }
        }

        fun formatRemainingTime(remainingMs: Long): String {
            val totalSeconds = if (remainingMs <= 0L) 0L else (remainingMs + 999L) / 1000L
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }
    }
}
