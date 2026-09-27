package com.bookkeeper.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R

/**
 * 月报「近 12 个月趋势」自绘柱状图（**零新增依赖**，仅 `Canvas` / `Paint`）。
 *
 * 支出为主系列（primary），收入为次系列（on_primary_container）；数值全部由调用方按服务层数据传入。
 */
class TrendChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var expense: List<Long> = emptyList()
    private var income: List<Long> = emptyList()

    private val expensePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.primary)
    }
    private val incomePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.on_primary_container)
    }
    private val baselinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.outline)
    }

    fun setSeries(expenseCents: List<Long>, incomeCents: List<Long>) {
        expense = expenseCents
        income = incomeCents
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val count = maxOf(expense.size, income.size)
        if (count == 0) return

        val baselineY = height - BOTTOM_PAD
        canvas.drawRect(0f, baselineY, width.toFloat(), baselineY + 1f, baselinePaint)

        val slot = width.toFloat() / count
        val barWidth = slot * BAR_WIDTH_RATIO / 2f
        val maxValue = (expense + income).maxOrNull()?.takeIf { it > 0 } ?: 1L
        val usableHeight = height - BOTTOM_PAD - TOP_PAD

        for (index in 0 until count) {
            val centerX = slot * index + slot / 2f
            val expenseHeight = usableHeight * ((expense.getOrNull(index) ?: 0L).toFloat() / maxValue)
            val incomeHeight = usableHeight * ((income.getOrNull(index) ?: 0L).toFloat() / maxValue)
            canvas.drawRect(
                centerX - barWidth - 1f, baselineY - expenseHeight,
                centerX - 1f, baselineY, expensePaint,
            )
            canvas.drawRect(
                centerX + 1f, baselineY - incomeHeight,
                centerX + barWidth + 1f, baselineY, incomePaint,
            )
        }
    }

    private companion object {
        const val TOP_PAD = 6f
        const val BOTTOM_PAD = 2f
        const val BAR_WIDTH_RATIO = 0.62f
    }
}
