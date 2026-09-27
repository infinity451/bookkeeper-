package com.bookkeeper.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.bookkeeper.app.R

/**
 * 月报「支出分类」自绘环形饼图（**零新增依赖**，仅 `Canvas` / `Paint`）。
 *
 * 只做展示：切片角度按调用方传入的占比绘制；配色一律取语义 token（浅色 / 深色同源）。
 */
class PieChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    /** 每个切片：[0]=占比（0..100），[1]=金额（分，仅用于无障碍描述）。 */
    private var slices: List<Pair<Float, Long>> = emptyList()

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.home_progress_track)
    }
    private val bounds = RectF()

    /** 默认切片配色（按顺序循环取用；全部来自语义 token）。 */
    private val defaultPalette = intArrayOf(
        R.color.primary,
        R.color.primary_gradient_end,
        R.color.on_primary_container,
        R.color.muted,
        R.color.outline,
    ).map { ContextCompat.getColor(context, it) }.toIntArray()

    /** 当前生效配色（默认 = [defaultPalette]）。 */
    private var palette: IntArray = defaultPalette

    /**
     * 设置切片。[0]=占比（0..100）、[1]=金额（分，仅用于无障碍描述）。
     *
     * [colors] 为可选的自定义配色（按顺序循环取用）；传入时用于「类目色」场景
     * （首页支出分类环图：图例圆点与切片必须同色），不传则用既有语义 token 配色（月报沿用）。
     */
    fun setSlices(values: List<Pair<Float, Long>>, colors: IntArray? = null) {
        slices = values
        palette = colors ?: defaultPalette
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = minOf(width, height).toFloat()
        val stroke = size * RING_STROKE_RATIO
        val inset = stroke / 2f + size * 0.02f
        bounds.set(inset, inset, size - inset, size - inset)
        arcPaint.strokeWidth = stroke

        if (slices.isEmpty()) {
            canvas.drawArc(bounds, 0f, 360f, false, trackPaint)
            return
        }
        var start = -90f
        slices.forEachIndexed { index, (share, _) ->
            val sweep = 360f * (share / 100f)
            arcPaint.color = palette[index % palette.size]
            canvas.drawArc(bounds, start, sweep, false, arcPaint)
            start += sweep
        }
    }

    private companion object {
        const val RING_STROKE_RATIO = 0.22f
    }
}
