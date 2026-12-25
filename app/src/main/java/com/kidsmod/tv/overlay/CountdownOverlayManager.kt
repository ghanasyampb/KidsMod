package com.kidsmod.tv.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.kidsmod.tv.R

class CountdownOverlayManager(
    private val context: Context,
    private val useAccessibilityOverlay: Boolean = false
) {

    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val baseMarginPx = context.resources.getDimensionPixelSize(R.dimen.overscan_margin)
    private val density = context.resources.displayMetrics.density

    private val layoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayWindowType(useAccessibilityOverlay),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.END
        x = baseMarginPx
        y = baseMarginPx
    }

    private var pillView: TextView? = null
    private var isAttached = false
    private var shiftIndex = 0
    private var lastShiftElapsedMs = 0L
    private var lastFormattedTime: String? = null
    private var lastIsWarning: Boolean? = null

    fun showOrUpdate(formattedTime: String, isWarning: Boolean) {
        if (isAttached && formattedTime == lastFormattedTime && isWarning == lastIsWarning) {
            return
        }
        if (!hasOverlayPermission()) {
            hide()
            return
        }
        val wm = windowManager ?: return

        val view = ensureView() ?: return
        if (!isAttached || formattedTime != lastFormattedTime) {
            view.text = formattedTime
            lastFormattedTime = formattedTime
        }
        if (!isAttached || isWarning != lastIsWarning) {
            val colorRes = if (isWarning) R.color.accent_warning else R.color.text_primary
            view.setTextColor(ContextCompat.getColor(context, colorRes))
            lastIsWarning = isWarning
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        if (!isAttached) {
            lastShiftElapsedMs = nowElapsed
            applyShiftOffset(shiftIndex)
            try {
                wm.addView(view, layoutParams)
                isAttached = true
            } catch (_: Exception) {
                isAttached = false
            }
        } else if (nowElapsed - lastShiftElapsedMs >= OLED_SHIFT_INTERVAL_MS) {
            lastShiftElapsedMs = nowElapsed
            shiftIndex = (shiftIndex + 1) % OLED_SHIFT_OFFSETS_DP.size
            applyShiftOffset(shiftIndex)
            try {
                wm.updateViewLayout(view, layoutParams)
            } catch (_: Exception) {
                // View may have been detached by window manager token reset.
                isAttached = false
            }
        }
    }

    fun hide() {
        val view = pillView ?: return
        if (!isAttached) return
        try {
            windowManager?.removeViewImmediate(view)
        } catch (_: Exception) {
            // Safe ignore if already removed.
        } finally {
            isAttached = false
            lastFormattedTime = null
            lastIsWarning = null
        }
    }

    private fun hasOverlayPermission(): Boolean {
        if (useAccessibilityOverlay && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            return true
        }
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }

    @SuppressLint("InflateParams")
    private fun ensureView(): TextView? {
        if (pillView == null) {
            pillView = runCatching {
                LayoutInflater.from(context)
                    .inflate(R.layout.view_countdown_pill, null) as TextView
            }.getOrNull()
        }
        return pillView
    }

    private fun applyShiftOffset(index: Int) {
        val (dxDp, dyDp) = OLED_SHIFT_OFFSETS_DP[index]
        layoutParams.x = baseMarginPx + dpToPx(dxDp)
        layoutParams.y = baseMarginPx + dpToPx(dyDp)
    }

    private fun dpToPx(dp: Int): Int = (dp * density).toInt()

    companion object {
        private const val OLED_SHIFT_INTERVAL_MS = 60_000L

        private val OLED_SHIFT_OFFSETS_DP = arrayOf(
            0 to 0,
            4 to 2,
            6 to 5,
            2 to 6,
            -2 to 4,
            -4 to 1
        )

        private fun overlayWindowType(useAccessibilityOverlay: Boolean): Int {
            if (useAccessibilityOverlay && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                return WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            }
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
        }
    }
}
