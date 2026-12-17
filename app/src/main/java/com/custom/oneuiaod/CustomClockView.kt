package com.custom.oneuiaod

import android.content.Context
import android.graphics.*
import android.os.Build
import android.util.AttributeSet
import android.view.View
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.ceil

class CustomClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var fontStyle: String = "sans"
    var fontWeight: Int = 400
    var clockSizeSp: Float = 78f
    var stretchX: Float = 1.0f
    var stretchY: Float = 1.0f
    var isVertical: Boolean = true
    var accentColor: Int = Color.parseColor("#3E91FF")
    var enableNeonGlow: Boolean = false

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val dimShapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#1AFFFFFF")
    }

    private val hhFormat = SimpleDateFormat("HH", Locale.getDefault())
    private val mmFormat = SimpleDateFormat("mm", Locale.getDefault())

    private val dotDigits: Map<Char, Array<String>> = mapOf(
        '0' to arrayOf(".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."),
        '1' to arrayOf("..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."),
        '2' to arrayOf(".###.", "#...#", "....#", "..##.", ".#...", "#....", "#####"),
        '3' to arrayOf(".###.", "#...#", "....#", "..##.", "....#", "#...#", ".###."),
        '4' to arrayOf("#...#", "#...#", "#...#", "#####", "....#", "....#", "....#"),
        '5' to arrayOf("#####", "#....", "####.", "....#", "....#", "#...#", ".###."),
        '6' to arrayOf(".###.", "#....", "####.", "#...#", "#...#", "#...#", ".###."),
        '7' to arrayOf("#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."),
        '8' to arrayOf(".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."),
        '9' to arrayOf(".###.", "#...#", "#...#", ".####", "....#", "#...#", ".###."),
        ':' to arrayOf("..", "..", ".#", "..", ".#", "..", "..")
    )

    private val segDigits: Map<Char, String> = mapOf(
        '0' to "ABCDEF",
        '1' to "BC",
        '2' to "ABGED",
        '3' to "ABGCD",
        '4' to "FGBC",
        '5' to "AFGCD",
        '6' to "AFGECD",
        '7' to "ABC",
        '8' to "ABCDEFG",
        '9' to "ABFGCD"
    )

    private val tickRunnable = object : Runnable {
        override fun run() {
            invalidate()
            postDelayed(this, 10_000L)
        }
    }

    fun applyConfig(
        fontStyle: String,
        fontWeight: Int,
        clockSizeSp: Float,
        stretchX: Float,
        stretchY: Float,
        isVertical: Boolean,
        accentColor: Int,
        enableNeonGlow: Boolean
    ) {
        this.fontStyle = fontStyle
        this.fontWeight = fontWeight.coerceIn(100, 900)
        this.clockSizeSp = clockSizeSp.coerceIn(32f, 130f)
        this.stretchX = stretchX.coerceIn(0.45f, 2.2f)
        this.stretchY = stretchY.coerceIn(0.45f, 2.4f)
        this.isVertical = isVertical
        this.accentColor = accentColor
        this.enableNeonGlow = enableNeonGlow
        preparePaint()
        requestLayout()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        preparePaint()
        post(tickRunnable)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tickRunnable)
        super.onDetachedFromWindow()
    }

    private fun preparePaint() {
        val density = resources.displayMetrics.density
        val scaledDensity = resources.displayMetrics.scaledDensity

        val baseFamily = when (fontStyle) {
            "condensed", "condensed_italic" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
            "serif", "serif_italic" -> Typeface.SERIF
            "serif_mono" -> Typeface.create("serif-monospace", Typeface.NORMAL)
            "mono" -> Typeface.MONOSPACE
            "cursive" -> Typeface.create("cursive", Typeface.NORMAL)
            "casual" -> Typeface.create("casual", Typeface.NORMAL)
            else -> Typeface.SANS_SERIF
        }
        val isItalic = fontStyle == "italic" ||
            fontStyle == "condensed_italic" ||
            fontStyle == "serif_italic"

        textPaint.typeface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(baseFamily, fontWeight, isItalic)
        } else {
            val legacy = when {
                fontWeight >= 600 && isItalic -> Typeface.BOLD_ITALIC
                fontWeight >= 600 -> Typeface.BOLD
                isItalic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            Typeface.create(baseFamily, legacy)
        }

        textPaint.textSize = clockSizeSp * scaledDensity
        textPaint.color = accentColor

        val isOutline = fontStyle == "outline" || fontStyle == "neon_outline"
        if (isOutline) {
            textPaint.style = Paint.Style.STROKE
            textPaint.strokeJoin = Paint.Join.ROUND
            textPaint.strokeWidth = (1.5f + ((fontWeight - 100f) / 800f) * 7.5f) * density
        } else {
            textPaint.style = Paint.Style.FILL
            textPaint.strokeWidth = 0f
        }

        val glow = enableNeonGlow || fontStyle == "neon_outline"
        if (glow) {
            textPaint.setShadowLayer(20f, 0f, 0f, accentColor)
            shapePaint.setShadowLayer(16f, 0f, 0f, accentColor)
        } else {
            textPaint.clearShadowLayer()
            shapePaint.clearShadowLayer()
        }

        shapePaint.color = accentColor
    }

    private fun currentLines(): List<String> {
        val now = Date()
        val hh = hhFormat.format(now)
        val mm = mmFormat.format(now)
        return if (isVertical) listOf(hh, mm) else listOf("$hh:$mm")
    }

    private fun measureRawSize(): Pair<Float, Float> {
        val density = resources.displayMetrics.density
        val pad = 18f * density

        return when (fontStyle) {
            "dot_matrix" -> {
                val cell = (clockSizeSp * density) / 7.5f
                val cols = if (isVertical) 11 else 26
                val rows = if (isVertical) 16 else 7
                Pair(cols * cell + pad * 2, rows * cell + pad * 2)
            }
            "seven_seg" -> {
                val dh = clockSizeSp * density * 0.92f
                val dw = dh * 0.56f
                val gap = dh * 0.16f
                val rawW = if (isVertical) {
                    dw * 2 + gap
                } else {
                    dw * 4 + gap * 4 + dh * 0.22f
                }
                val rawH = if (isVertical) dh * 2 + dh * 0.22f else dh
                Pair(rawW + pad * 2, rawH + pad * 2)
            }
            else -> {
                val fm = textPaint.fontMetrics
                val singleH = fm.descent - fm.ascent
                val sampleW = if (isVertical) {
                    textPaint.measureText("88")
                } else {
                    textPaint.measureText("88:88")
                }
                val rawH = if (isVertical) singleH * 1.86f else singleH
                Pair(sampleW + pad * 2, rawH + pad * 2)
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        preparePaint()
        val (rawW, rawH) = measureRawSize()
        val w = ceil(rawW * stretchX).toInt().coerceAtLeast(20)
        val h = ceil(rawH * stretchY).toInt().coerceAtLeast(20)
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val lines = currentLines()

        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(stretchX, stretchY)

        when (fontStyle) {
            "dot_matrix" -> drawDotMatrix(canvas, lines)
            "seven_seg" -> drawSevenSegment(canvas, lines)
            else -> drawStandardText(canvas, lines)
        }

        canvas.restore()
    }

    private fun drawStandardText(canvas: Canvas, lines: List<String>) {
        val fm = textPaint.fontMetrics
        val midOffset = -(fm.ascent + fm.descent) / 2f
        if (lines.size == 1) {
            canvas.drawText(lines[0], 0f, midOffset, textPaint)
        } else {
            val step = (fm.descent - fm.ascent) * 0.86f
            canvas.drawText(lines[0], 0f, -step / 2f + midOffset, textPaint)
            canvas.drawText(lines[1], 0f, step / 2f + midOffset, textPaint)
        }
    }

    private fun drawDotMatrix(canvas: Canvas, lines: List<String>) {
        val density = resources.displayMetrics.density
        val cell = (clockSizeSp * density) / 7.5f
        val radius = cell * (0.22f + ((fontWeight - 100f) / 800f) * 0.25f)
        val rowGap = 2f * cell
        val totalH = if (lines.size == 1) 7f * cell else (14f * cell + rowGap)
        var startY = -totalH / 2f

        for (line in lines) {
            val totalCols = line.sumOf { (dotDigits[it]?.first()?.length ?: 5) + 1 } - 1
            var xCursor = -(totalCols * cell) / 2f

            for (ch in line) {
                val pattern = dotDigits[ch] ?: dotDigits['0']!!
                val charCols = pattern[0].length
                for (r in pattern.indices) {
                    for (c in 0 until charCols) {
                        if (pattern[r][c] == '#') {
                            val cx = xCursor + (c + 0.5f) * cell
                            val cy = startY + (r + 0.5f) * cell
                            canvas.drawCircle(cx, cy, radius, shapePaint)
                        }
                    }
                }
                xCursor += (charCols + 1) * cell
            }
            startY += 7f * cell + rowGap
        }
    }

    private fun drawSevenSegment(canvas: Canvas, lines: List<String>) {
        val density = resources.displayMetrics.density
        val dh = clockSizeSp * density * 0.92f
        val dw = dh * 0.56f
        val gap = dh * 0.16f
        val colonW = dh * 0.22f
        val thick = dh * (0.06f + ((fontWeight - 100f) / 800f) * 0.10f)
        val lineGap = dh * 0.22f

        val totalH = if (lines.size == 1) dh else dh * 2 + lineGap
        var topY = -totalH / 2f

        for (line in lines) {
            var lineW = 0f
            for (i in line.indices) {
                lineW += if (line[i] == ':') colonW else dw
                if (i < line.lastIndex) lineW += gap
            }
            var x = -lineW / 2f
            for (ch in line) {
                if (ch == ':') {
                    val cx = x + colonW / 2f
                    canvas.drawCircle(cx, topY + dh * 0.33f, thick * 0.65f, shapePaint)
                    canvas.drawCircle(cx, topY + dh * 0.67f, thick * 0.65f, shapePaint)
                    x += colonW + gap
                } else {
                    drawSingleSevenSegDigit(canvas, ch, x, topY, dw, dh, thick)
                    x += dw + gap
                }
            }
            topY += dh + lineGap
        }
    }

    private fun drawSingleSevenSegDigit(
        canvas: Canvas,
        ch: Char,
        left: Float,
        top: Float,
        w: Float,
        h: Float,
        t: Float
    ) {
        val active = segDigits[ch] ?: ""
        val r = t * 0.5f
        val halfH = h / 2f
        val pad = t * 0.65f

        fun paintFor(seg: Char): Paint = if (active.contains(seg)) shapePaint else dimShapePaint

        canvas.drawRoundRect(left + pad, top, left + w - pad, top + t, r, r, paintFor('A'))
        canvas.drawRoundRect(left + pad, top + halfH - t / 2f, left + w - pad, top + halfH + t / 2f, r, r, paintFor('G'))
        canvas.drawRoundRect(left + pad, top + h - t, left + w - pad, top + h, r, r, paintFor('D'))
        canvas.drawRoundRect(left, top + pad, left + t, top + halfH - pad * 0.45f, r, r, paintFor('F'))
        canvas.drawRoundRect(left + w - t, top + pad, left + w, top + halfH - pad * 0.45f, r, r, paintFor('B'))
        canvas.drawRoundRect(left, top + halfH + pad * 0.45f, left + t, top + h - pad, r, r, paintFor('E'))
        canvas.drawRoundRect(left + w - t, top + halfH + pad * 0.45f, left + w, top + h - pad, r, r, paintFor('C'))
    }
}
