package com.example.accountingprogram.ui.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import com.example.accountingprogram.R
import kotlin.math.min

data class PieSlice(
    val label: String,
    val value: Float,
    val colorInt: Int
)

class PieChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private fun spToPx(sp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)

    private var slices: List<PieSlice> = emptyList()
    private var centerTitle: String = ""
    private var centerAmount: String = ""
    private var emptyMessage: String = context.getString(R.string.empty_chart_data)

    private var sweepProgress: Float = 1f
    private var animator: ValueAnimator? = null

    private val arcRect = RectF()

    private val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }

    private val emptyRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.chart_empty_ring)
    }

    private val centerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textAlign = Paint.Align.CENTER
        textSize = spToPx(13f)
    }

    private val centerAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_primary)
        textAlign = Paint.Align.CENTER
        textSize = spToPx(19f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun setData(
        newSlices: List<PieSlice>,
        title: String,
        amountText: String,
        animate: Boolean = true
    ) {
        slices = newSlices.filter { it.value > 0f }
        centerTitle = title
        centerAmount = amountText

        animator?.cancel()
        if (animate && slices.isNotEmpty()) {
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 520L
                interpolator = DecelerateInterpolator()
                addUpdateListener { anim ->
                    sweepProgress = anim.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else {
            sweepProgress = 1f
            invalidate()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val availableW = width - paddingLeft - paddingRight
        val availableH = height - paddingTop - paddingBottom
        val size = min(availableW, availableH).toFloat()
        if (size <= 0f) return

        val strokeWidth = (size * 0.17f).coerceIn(18f * density, 38f * density)
        slicePaint.strokeWidth = strokeWidth
        emptyRingPaint.strokeWidth = strokeWidth

        val radius = (size - strokeWidth) / 2f
        val cx = paddingLeft + availableW / 2f
        val cy = paddingTop + availableH / 2f

        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius)

        val total = slices.sumOf { it.value.toDouble() }.toFloat()
        if (slices.isEmpty() || total <= 0f) {
            canvas.drawArc(arcRect, 0f, 360f, false, emptyRingPaint)
            val textY = cy - (centerTitlePaint.descent() + centerTitlePaint.ascent()) / 2f
            canvas.drawText(emptyMessage, cx, textY, centerTitlePaint)
            return
        }

        // Draw subtle background ring so animation reveals cleanly
        canvas.drawArc(arcRect, 0f, 360f, false, emptyRingPaint)

        val gapDegrees = if (slices.size > 1) 1.6f else 0f
        var startAngle = -90f
        val maxTotalSweep = 360f * sweepProgress
        var drawnSweep = 0f

        for (slice in slices) {
            val sliceSweep = (slice.value / total) * 360f
            val remaining = maxTotalSweep - drawnSweep
            if (remaining <= 0f) break

            val visibleSweep = min(sliceSweep, remaining)
            val adjustedSweep = (visibleSweep - gapDegrees).coerceAtLeast(0.6f)

            slicePaint.color = slice.colorInt
            canvas.drawArc(arcRect, startAngle, adjustedSweep, false, slicePaint)

            startAngle += sliceSweep
            drawnSweep += sliceSweep
        }

        // Center text: title above, bold total below
        val titleY = cy - 6f * density
        val amountY = cy + 18f * density
        if (centerTitle.isNotEmpty()) {
            canvas.drawText(centerTitle, cx, titleY, centerTitlePaint)
        }
        if (centerAmount.isNotEmpty()) {
            // Auto-shrink amount text if very long
            val maxInnerWidth = (radius - strokeWidth * 0.55f) * 1.7f
            var targetSp = 19f
            centerAmountPaint.textSize = spToPx(targetSp)
            while (centerAmountPaint.measureText(centerAmount) > maxInnerWidth && targetSp > 11f) {
                targetSp -= 1f
                centerAmountPaint.textSize = spToPx(targetSp)
            }
            canvas.drawText(centerAmount, cx, amountY, centerAmountPaint)
        }
    }
}
