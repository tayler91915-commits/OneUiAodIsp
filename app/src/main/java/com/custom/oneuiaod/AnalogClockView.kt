package com.custom.oneuiaod

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class AnalogClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var accentColor: Int = Color.parseColor("#3E91FF")
        set(value) {
            field = value
            invalidate()
        }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.parseColor("#3A3A3E")
    }

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#8E8E93")
    }

    private val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }

    private val minutePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
    }

    private val centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            invalidate()
            postDelayed(this, 15_000L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(tickRunnable)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tickRunnable)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(cx, cy) - 16f

        minutePaint.color = accentColor
        centerDotPaint.color = accentColor

        canvas.drawCircle(cx, cy, radius, ringPaint)

        for (i in 0 until 12) {
            val angle = Math.toRadians((i * 30 - 90).toDouble())
            val innerR = if (i % 3 == 0) radius - 22f else radius - 12f
            val startX = cx + (innerR * cos(angle)).toFloat()
            val startY = cy + (innerR * sin(angle)).toFloat()
            val stopX = cx + ((radius - 4f) * cos(angle)).toFloat()
            val stopY = cy + ((radius - 4f) * sin(angle)).toFloat()
            canvas.drawLine(startX, startY, stopX, stopY, tickPaint)
        }

        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR)
        val minute = cal.get(Calendar.MINUTE)

        val hourAngle = Math.toRadians(((hour + minute / 60f) * 30f - 90f).toDouble())
        val minuteAngle = Math.toRadians((minute * 6f - 90f).toDouble())

        canvas.drawLine(
            cx, cy,
            cx + (radius * 0.52f * cos(hourAngle)).toFloat(),
            cy + (radius * 0.52f * sin(hourAngle)).toFloat(),
            hourPaint
        )

        canvas.drawLine(
            cx, cy,
            cx + (radius * 0.76f * cos(minuteAngle)).toFloat(),
            cy + (radius * 0.76f * sin(minuteAngle)).toFloat(),
            minutePaint
        )

        canvas.drawCircle(cx, cy, 10f, centerDotPaint)
    }
}
