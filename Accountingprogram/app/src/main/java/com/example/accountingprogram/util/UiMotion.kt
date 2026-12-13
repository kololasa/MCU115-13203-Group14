package com.example.accountingprogram.util

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import com.example.accountingprogram.R
import com.google.android.material.progressindicator.LinearProgressIndicator

object UiMotion {

    private val overshoot = OvershootInterpolator(1.8f)
    private val decelerate = DecelerateInterpolator(1.6f)

    /**
     * Adds tactile spring press-down and overshoot release bounce without consuming clicks.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun View.attachBouncePress(scaleDown: Float = 0.94f) {
        setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(scaleDown)
                        .scaleY(scaleDown)
                        .setDuration(75L)
                        .setInterpolator(decelerate)
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(170L)
                        .setInterpolator(overshoot)
                        .start()
                }
            }
            false
        }
    }

    /**
     * Quick elastic pop feedback for newly selected tabs, categories, or pills.
     */
    fun View.popBounce(peakScale: Float = 1.07f) {
        animate().cancel()
        scaleX = 0.93f
        scaleY = 0.93f
        animate()
            .scaleX(peakScale)
            .scaleY(peakScale)
            .setDuration(90L)
            .setInterpolator(decelerate)
            .withEndAction {
                animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(150L)
                    .setInterpolator(overshoot)
                    .start()
            }
            .start()
    }

    /**
     * Subtle pulse when numeric values or expressions evaluate.
     */
    fun View.microPulse() {
        animate().cancel()
        animate()
            .scaleX(1.035f)
            .scaleY(1.035f)
            .setDuration(70L)
            .setInterpolator(decelerate)
            .withEndAction {
                animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(120L)
                    .setInterpolator(decelerate)
                    .start()
            }
            .start()
    }

    /**
     * Subtle directional slide + fade (e.g. when switching to previous/next month).
     */
    fun View.slideHint(direction: Int) {
        val offsetPx = direction * 20f * resources.displayMetrics.density
        animate().cancel()
        alpha = 0.45f
        translationX = offsetPx
        animate()
            .alpha(1f)
            .translationX(0f)
            .setDuration(210L)
            .setInterpolator(decelerate)
            .start()
    }

    /**
     * Smoothly animates layout changes (expand/collapse search bar, keypad hide/show, mode swap).
     */
    fun beginSmoothLayoutTransition(container: ViewGroup, durationMs: Long = 200L) {
        val transition = AutoTransition().apply {
            duration = durationMs
            interpolator = decelerate
        }
        TransitionManager.beginDelayedTransition(container, transition)
    }

    /**
     * Performs light tactile haptic tick on taps/keypad presses.
     */
    fun View.hapticTick() {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    /**
     * Smoothly rolls a currency TextView from its previous cents value to [targetCents].
     */
    fun TextView.animateCurrencyTo(
        targetCents: Long,
        showPlusSign: Boolean = false,
        suffix: String = ""
    ) {
        val existingAnim = getTag(R.id.tag_currency_animator) as? ValueAnimator
        existingAnim?.cancel()

        val previousCents = getTag(R.id.tag_currency_value) as? Long
        setTag(R.id.tag_currency_value, targetCents)

        if (previousCents == null || previousCents == targetCents) {
            text = Formatters.formatCurrency(targetCents, showPlusSign) + suffix
            return
        }

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260L
            interpolator = decelerate
            addUpdateListener { anim ->
                val frac = anim.animatedValue as Float
                val current = previousCents + ((targetCents - previousCents) * frac).toLong()
                text = Formatters.formatCurrency(current, showPlusSign) + suffix
            }
            start()
        }
        setTag(R.id.tag_currency_animator, animator)
    }

    /**
     * Smoothly animates a Material LinearProgressIndicator to [targetProgress].
     */
    fun LinearProgressIndicator.animateProgressTo(targetProgress: Int) {
        val clamped = targetProgress.coerceIn(0, max)
        val existing = getTag(R.id.tag_progress_animator) as? ObjectAnimator
        existing?.cancel()
        val anim = ObjectAnimator.ofInt(this, "progress", progress, clamped).apply {
            duration = 340L
            interpolator = decelerate
            start()
        }
        setTag(R.id.tag_progress_animator, anim)
    }
}
