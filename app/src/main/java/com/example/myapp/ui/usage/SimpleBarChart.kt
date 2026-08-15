package com.example.myapp.ui.usage

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/**
 * 简易柱状图：带 Y 轴刻度/网格线和 X 轴，每根柱子可含多段（堆叠），
 * 每张图按自己的最大值独立缩放。
 */
class SimpleBarChart @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    data class Segment(val label: String, val value: Int, val color: Int)
    data class Bar(val label: String, val segments: List<Segment>)

    private val density = resources.displayMetrics.density
    private val segmentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 10f * density
        color = 0xFFFFFFFF.toInt()
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11f * density
        color = 0xFF757575.toInt()
        textAlign = Paint.Align.CENTER
    }
    private val yLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 10f * density
        color = 0xFF9E9E9E.toInt()
        textAlign = Paint.Align.RIGHT
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 1f * density
    }
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 1.5f * density
        color = 0x66000000
    }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var bars: List<Bar> = emptyList()

    fun setData(data: List<Bar>) {
        bars = data
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (bars.isEmpty()) return
        val maxTotal = bars.maxOfOrNull { it.segments.sumOf { s -> s.value } } ?: return
        if (maxTotal <= 0) return

        // 取"好看"的刻度步长：最大值的 1/4 向上取整到 5/10/15/30/60/...
        val steps = listOf(5, 10, 15, 30, 60, 120, 240, 480, 960)
        val step = steps.firstOrNull { it * 4 >= maxTotal } ?: 960
        val maxAxis = ((maxTotal + step - 1) / step) * step

        val axisLeft = 30f * density
        val pad = 8f * density
        val valueArea = 8f * density
        val labelArea = 18f * density
        val chartBottom = height - labelArea
        val chartTop = valueArea
        val usable = chartBottom - chartTop
        val plotLeft = axisLeft + pad
        val plotRight = width - pad

        // Y 轴：网格线 + 刻度
        var tick = 0
        while (tick <= maxAxis) {
            val y = chartBottom - usable * tick / maxAxis
            gridPaint.color = if (tick == maxAxis) 0x00000000 else if (tick == 0) 0x66000000 else 0x1F000000
            canvas.drawLine(plotLeft, y, plotRight, y, gridPaint)
            canvas.drawText(
                tick.toString(),
                axisLeft - 4f * density,
                y + yLabelPaint.textSize / 3,
                yLabelPaint
            )
            tick += step
        }
        // X 轴基线
        canvas.drawLine(plotLeft, chartBottom, plotRight, chartBottom, axisPaint)
        // 顶部的坐标轴线（位于条柱上方）
        canvas.drawLine(plotLeft, chartTop, plotRight, chartTop, axisPaint)

        // 柱子
        val slotWidth = (plotRight - plotLeft) / bars.size
        val barWidth = slotWidth * 0.5f
        val radius = 6f * density
        bars.forEachIndexed { i, bar ->
            val left = plotLeft + i * slotWidth + (slotWidth - barWidth) / 2
            var y = chartBottom
            bar.segments.forEach { seg ->
                val h = usable * seg.value / maxAxis
                val top = y - h
                barPaint.color = seg.color
                canvas.drawRoundRect(left, top, left + barWidth, y, radius, radius, barPaint)
                if (h >= 34f * density && seg.label.isNotEmpty()) {
                    canvas.drawText(
                        seg.label,
                        left + barWidth / 2,
                        top + h / 2 + segmentPaint.textSize / 3,
                        segmentPaint
                    )
                }
                y = top
            }
            canvas.drawText(bar.label, left + barWidth / 2, height - 4f * density, labelPaint)
        }
    }
}
