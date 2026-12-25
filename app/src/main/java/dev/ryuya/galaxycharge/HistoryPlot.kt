package dev.ryuya.galaxycharge

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.TypedValue
import android.view.View
import com.google.android.material.color.MaterialColors
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** 履歴はメインスレッドで更新し、新しい測定値またはサイズ変更があるときだけ線を引き直す。 */
internal class HistoryPlot(
    context: Context,
    private val samples: List<HistorySample>,
    private val temperature: Boolean,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val primary = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary)
    private val secondary =
        MaterialColors.getColor(this, com.google.android.material.R.attr.colorTertiary)
    private val textColor =
        MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant)
    private val paths = Array(if (temperature) 2 else 1) { Path() }
    private val labels = Array(4) { "" }
    private var labelLocale: Locale? = null
    private var low = 0.0
    private var high = 0.0
    private var hasReadings = false
    private var plotDensity = 0f
    private var left = 0f
    private var top = 0f
    private var bottom = 0f
    private var right = 0f
    private var plottedWidth = -1
    private var plottedHeight = -1

    fun samplesChanged() {
        plottedWidth = -1
        invalidate()
    }

    private fun reading(sample: HistorySample, series: Int): Double? = when {
        sample.snapshot.error != null -> null
        !temperature -> sample.watts
        series == 0 -> sample.batteryTemperature
        else -> sample.lrpTemperature
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (samples.size < 2) return
        val metrics = resources.displayMetrics
        if (plottedWidth != width || plottedHeight != height || plotDensity != metrics.density) {
            rebuildPaths(metrics.density)
        }
        if (!hasReadings) return
        val locale = Locale.getDefault(Locale.Category.FORMAT)
        if (locale != labelLocale) {
            for (i in labels.indices) labels[i] = String.format(locale, "%.0f", low + (high - low) * i / 3)
            labelLocale = locale
        }
        paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11f, metrics)
        paint.color = textColor
        paint.strokeWidth = metrics.density
        for (i in labels.indices) {
            val y = bottom - (bottom - top) * i / 3
            paint.alpha = 50
            canvas.drawLine(left, y, right, y, paint)
            paint.alpha = 255
            canvas.drawText(labels[i], 0f, y + 4, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2 * metrics.density
        for (index in paths.indices) {
            paint.color = if (index == 0) primary else secondary
            canvas.drawPath(paths[index], paint)
        }
        paint.style = Paint.Style.FILL
    }

    private fun rebuildPaths(density: Float) {
        plottedWidth = width
        plottedHeight = height
        plotDensity = density
        var minimum = Double.POSITIVE_INFINITY
        var maximum = Double.NEGATIVE_INFINITY
        for (series in paths.indices) for (sample in samples) {
            val value = reading(sample, series) ?: continue
            minimum = min(minimum, value)
            maximum = max(maximum, value)
        }
        hasReadings = minimum != Double.POSITIVE_INFINITY
        if (!hasReadings) return
        val newLow = if (temperature) minimum - 2 else min(0.0, minimum - 1)
        val newHigh = max(newLow + 1, maximum + 2)
        if (low != newLow || high != newHigh) labelLocale = null
        low = newLow
        high = newHigh
        left = 46 * density
        top = 24 * density
        bottom = height - 32 * density
        right = width - 12 * density
        val start = samples.first().snapshot.time
        val duration = max(1L, samples.last().snapshot.time - start)
        for (index in paths.indices) {
            val line = paths[index]
            line.rewind()
            var pen = false
            for (sample in samples) {
                val value = reading(sample, index)
                if (value == null) {
                    pen = false
                    continue
                }
                val x = left + (sample.snapshot.time - start).toFloat() / duration * (right - left)
                val y = bottom - ((value - low) / (high - low) * (bottom - top)).toFloat()
                if (!pen || sample.startsSegment) line.moveTo(x, y) else line.lineTo(x, y)
                pen = true
            }
        }
    }
}
