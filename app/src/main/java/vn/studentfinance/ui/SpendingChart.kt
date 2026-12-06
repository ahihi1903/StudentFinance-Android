package vn.studentfinance.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import vn.studentfinance.R

class SpendingChart(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    val palette = listOf(R.color.teal, R.color.sky, R.color.ochre, R.color.violet, R.color.red)
    var slices: List<Slice> = emptyList()
        set(value) { field = value; invalidate() }
    var centerValue: String = ""
        set(value) { field = value; invalidate() }
    var centerLabel: String = ""
        set(value) { field = value; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val diameter = minOf(width, height).toFloat()
        if (diameter <= 0f) return
        paint.strokeWidth = diameter * 0.16f
        val radius = (diameter - paint.strokeWidth) / 2f
        val x = width / 2f
        val y = height / 2f
        paint.color = ContextCompat.getColor(context, R.color.line)
        canvas.drawCircle(x, y, radius, paint)
        var start = -90f
        slices.forEachIndexed { i, slice ->
            paint.color = ContextCompat.getColor(context, palette[i % palette.size])
            val sweep = slice.millionths * (360f / 1_000_000)
            canvas.drawArc(x - radius, y - radius, x + radius, y + radius, start, sweep, false, paint)
            start += sweep
        }

        if (centerValue.isNotEmpty() || centerLabel.isNotEmpty()) {
            val innerWidth = (radius - paint.strokeWidth / 2f) * 1.72f
            valuePaint.color = ContextCompat.getColor(context, R.color.ink)
            var size = diameter * 0.115f
            valuePaint.textSize = size
            while (size > 16f && valuePaint.measureText(centerValue) > innerWidth) {
                size -= 1f
                valuePaint.textSize = size
            }
            labelPaint.color = ContextCompat.getColor(context, R.color.muted)
            labelPaint.textSize = diameter * 0.082f

            val valueMetrics = valuePaint.fontMetrics
            val labelMetrics = labelPaint.fontMetrics
            val gap = diameter * 0.025f
            val totalHeight = (valueMetrics.descent - valueMetrics.ascent) + gap +
                (labelMetrics.descent - labelMetrics.ascent)
            val top = y - totalHeight / 2f
            val valueBaseline = top - valueMetrics.ascent
            val labelBaseline = top + (valueMetrics.descent - valueMetrics.ascent) + gap - labelMetrics.ascent

            if (centerValue.isNotEmpty()) canvas.drawText(centerValue, x, valueBaseline, valuePaint)
            if (centerLabel.isNotEmpty()) canvas.drawText(centerLabel, x, labelBaseline, labelPaint)
        }
    }
}
