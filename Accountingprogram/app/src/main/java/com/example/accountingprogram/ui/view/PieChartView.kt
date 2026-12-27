package com.example.accountingprogram.ui.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.example.accountingprogram.R
import com.example.accountingprogram.util.Formatters
import com.example.accountingprogram.util.UiMotion.hapticTick
import kotlin.math.atan2
import kotlin.math.hypot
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

    private var selectedIndex: Int? = null
    private var sweepProgress: Float = 1f
    private var animator: ValueAnimator? = null

    private var onSliceSelectedListener: ((Int?) -> Unit)? = null
    private var onCenterTapListener: ((Int?) -> Unit)? = null

    private val arcRect = RectF()
    private val selectedArcRect = RectF()
    private var lastCx: Float = 0f
    private var lastCy: Float = 0f
    private var lastRadius: Float = 0f
    private var lastStrokeWidth: Float = 0f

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

    private val centerHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.brand_primary)
        textAlign = Paint.Align.CENTER
        textSize = spToPx(10.5f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun setOnSliceInteractionListener(
        onSliceSelected: (Int?) -> Unit,
        onCenterTapped: (Int?) -> Unit = {}
    ) {
        onSliceSelectedListener = onSliceSelected
        onCenterTapListener = onCenterTapped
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
        selectedIndex = null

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

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (slices.isEmpty() || lastRadius <= 0f) return super.onTouchEvent(event)
        when (event.action) {
            MotionEvent.ACTION_DOWN -> return true
            MotionEvent.ACTION_UP -> {
                val dx = event.x - lastCx
                val dy = event.y - lastCy
                val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                val innerEdge = lastRadius - lastStrokeWidth * 0.65f
                val outerEdge = lastRadius + lastStrokeWidth * 0.85f

                if (dist < innerEdge) {
                    hapticTick()
                    val current = selectedIndex
                    if (current != null) {
                        onCenterTapListener?.invoke(current)
                    } else {
                        onCenterTapListener?.invoke(null)
                    }
                    performClick()
                    return true
                }

                if (dist in innerEdge..outerEdge) {
                    val total = slices.sumOf { it.value.toDouble() }.toFloat()
                    if (total > 0f) {
                        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                        if (angle < 0f) angle += 360f

                        var acc = 0f
                        var hitIndex: Int? = null
                        for (i in slices.indices) {
                            val sweep = (slices[i].value / total) * 360f
                            if (angle >= acc && angle <= acc + sweep) {
                                hitIndex = i
                                break
                            }
                            acc += sweep
                        }
                        if (hitIndex != null) {
                            hapticTick()
                            selectedIndex = if (selectedIndex == hitIndex) null else hitIndex
                            onSliceSelectedListener?.invoke(selectedIndex)
                            invalidate()
                            performClick()
                            return true
                        }
                    }
                }
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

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

        val popMargin = 6f * density
        val strokeWidth = (size * 0.165f).coerceIn(18f * density, 36f * density)
        emptyRingPaint.strokeWidth = strokeWidth

        val radius = (size - strokeWidth) / 2f - popMargin
        val cx = paddingLeft + availableW / 2f
        val cy = paddingTop + availableH / 2f
        lastCx = cx
        lastCy = cy
        lastRadius = radius
        lastStrokeWidth = strokeWidth

        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        val expandedR = radius + 3.5f * density
        selectedArcRect.set(cx - expandedR, cy - expandedR, cx + expandedR, cy + expandedR)

        val total = slices.sumOf { it.value.toDouble() }.toFloat()
        if (slices.isEmpty() || total <= 0f) {
            canvas.drawArc(arcRect, 0f, 360f, false, emptyRingPaint)
            val textY = cy - (centerTitlePaint.descent() + centerTitlePaint.ascent()) / 2f
            canvas.drawText(emptyMessage, cx, textY, centerTitlePaint)
            return
        }

        canvas.drawArc(arcRect, 0f, 360f, false, emptyRingPaint)

        val gapDegrees = if (slices.size > 1) 1.6f else 0f
        var startAngle = -90f
        val maxTotalSweep = 360f * sweepProgress
        var drawnSweep = 0f

        for (i in slices.indices) {
            val slice = slices[i]
            val sliceSweep = (slice.value / total) * 360f
            val remaining = maxTotalSweep - drawnSweep
            if (remaining <= 0f) break

            val visibleSweep = min(sliceSweep, remaining)
            val adjustedSweep = (visibleSweep - gapDegrees).coerceAtLeast(0.6f)
            val isSelected = selectedIndex == i
            val hasSelection = selectedIndex != null

            slicePaint.strokeWidth = if (isSelected) strokeWidth + 5f * density else strokeWidth
            slicePaint.color = if (hasSelection && !isSelected) {
                ColorUtils.setAlphaComponent(slice.colorInt, 92)
            } else {
                slice.colorInt
            }

            canvas.drawArc(
                if (isSelected) selectedArcRect else arcRect,
                startAngle,
                adjustedSweep,
                false,
                slicePaint
            )

            startAngle += sliceSweep
            drawnSweep += sliceSweep
        }

        val activeSlice = selectedIndex?.let { slices.getOrNull(it) }
        val displayTitle: String
        val displayAmount: String
        val displaySubHint: String?

        if (activeSlice != null) {
            val share = activeSlice.value / total
            displayTitle = "${activeSlice.label} · ${Formatters.formatPercent(share)}"
            displayAmount = Formatters.formatCurrency(activeSlice.value.toLong())
            displaySubHint = "點擊圓心查看明細"
        } else {
            displayTitle = centerTitle
            displayAmount = centerAmount
            displaySubHint = if (slices.size > 1) "點擊扇區查看佔比" else null
        }

        val titleY = cy - 9f * density
        val amountY = cy + 14f * density
        val hintY = cy + 31f * density

        if (displayTitle.isNotEmpty()) {
            canvas.drawText(displayTitle, cx, titleY, centerTitlePaint)
        }
        if (displayAmount.isNotEmpty()) {
            val maxInnerWidth = (radius - strokeWidth * 0.55f) * 1.7f
            var targetSp = 19f
            centerAmountPaint.textSize = spToPx(targetSp)
            while (centerAmountPaint.measureText(displayAmount) > maxInnerWidth && targetSp > 11f) {
                targetSp -= 1f
                centerAmountPaint.textSize = spToPx(targetSp)
            }
            canvas.drawText(displayAmount, cx, amountY, centerAmountPaint)
        }
        if (displaySubHint != null) {
            canvas.drawText(displaySubHint, cx, hintY, centerHintPaint)
        }
    }
}
