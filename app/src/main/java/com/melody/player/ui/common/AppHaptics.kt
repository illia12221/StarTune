package com.fcs.startune.ui.common

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

val LocalAppHaptics = staticCompositionLocalOf<AppHaptics> {
    error("No AppHaptics provided")
}

/** Short, scaled touch effects with a system-controlled fallback on simpler motors. */
class AppHaptics(
    private val context: Context,
    private val view: View,
    private val enabled: Boolean = true,
) {
    private val vibrator: Vibrator? by lazy {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    private val lightEffect by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            primitiveEffect(VibrationEffect.Composition.PRIMITIVE_TICK, 0.52f)
        } else {
            null
        }
    }
    private val buttonEffect by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            primitiveEffect(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.65f)
        } else {
            null
        }
    }
    private val tickEffect by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            primitiveEffect(VibrationEffect.Composition.PRIMITIVE_TICK, 0.38f)
        } else {
            null
        }
    }
    private val sonificationAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
    private var lastFeedbackMs = -100L

    /** Small icon buttons, tabs, chips and secondary actions. */
    fun click() {
        perform(lightEffect, HapticFeedbackConstants.CLOCK_TICK, minimumIntervalMs = 40L)
    }

    /** Large buttons and primary actions. */
    fun mediumClick() {
        perform(buttonEffect, HapticFeedbackConstants.CONTEXT_CLICK, minimumIntervalMs = 40L)
    }

    /** Sparse, quiet detents while adjusting a value. */
    fun tick() {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        perform(tickEffect, fallback, minimumIntervalMs = 65L)
    }

    private fun primitiveEffect(primitive: Int, scale: Float): VibrationEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val motor = vibrator ?: return null
        return try {
            if (motor.areAllPrimitivesSupported(primitive)) {
                VibrationEffect.startComposition().addPrimitive(primitive, scale).compose()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun perform(effect: VibrationEffect?, fallback: Int, minimumIntervalMs: Long) {
        if (!enabled) return
        @Suppress("DEPRECATION")
        val touchFeedbackEnabled = try {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1,
            ) != 0
        } catch (_: Exception) {
            true
        }
        if (!view.isHapticFeedbackEnabled || !touchFeedbackEnabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastFeedbackMs < minimumIntervalMs) return
        lastFeedbackMs = now

        val motor = vibrator
        if (effect != null && motor != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    motor.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
                } else {
                    @Suppress("DEPRECATION")
                    motor.vibrate(effect, sonificationAttributes)
                }
                return
            } catch (_: Exception) {
                // Fall back to the view's permission-free touch effect on OEM vibrator errors.
            }
        }
        runCatching { view.performHapticFeedback(fallback) }
    }

    fun asComposeHapticFeedback(): HapticFeedback = object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            when (hapticFeedbackType) {
                HapticFeedbackType.TextHandleMove,
                HapticFeedbackType.SegmentTick,
                HapticFeedbackType.SegmentFrequentTick -> tick()
                HapticFeedbackType.LongPress,
                HapticFeedbackType.Confirm -> mediumClick()
                else -> click()
            }
        }
    }
}

@Composable
fun rememberAppHaptics(enabled: Boolean = true): AppHaptics {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view, enabled) { AppHaptics(context, view, enabled) }
}
