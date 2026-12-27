package com.gooseco.thechancer

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.content.res.ResourcesCompat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * The seating as a poker table: a long felt table with rounded ends, the
 * players' chips spaced evenly round it, clockwise from the top. Drag a chip
 * to another seat and the others slide round to make room. The first seat
 * (first to get the phone) and the last are marked.
 */
@SuppressLint("ViewConstructor")
class TableSeatingView(
    context: Context,
    private val seats: MutableList<Int>,
    private val name: (Int) -> String,
    private val hasName: (Int) -> Boolean,
    private val done: (Int) -> Boolean,
    private val heightPx: Int,
    private val onChanged: () -> Unit,
) : View(context) {

    private val d = resources.displayMetrics.density
    private val display: Typeface? = ResourcesCompat.getFont(context, R.font.display)
    private val body: Typeface? = ResourcesCompat.getFont(context, R.font.body)

    private val tableRect = RectF()
    private val seatPath = RectF()
    private var chipR = 22f * d

    /** Where each player's chip is drawn now; eased towards its seat every frame. */
    private val drawn = HashMap<Int, PointF>()

    private var dragging: Int? = null
    private var dragAt = PointF()

    private val feltPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF6B4A2B.toInt()
    }
    private val rimLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x66D4B06A
    }
    private val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
    private val chipText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(body, Typeface.BOLD)
    }
    private val nameText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF1E9D6.toInt()
        textSize = 12f * d
        typeface = body
    }
    private val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 10f * d
        typeface = Typeface.create(body, Typeface.BOLD)
        letterSpacing = 0.1f
    }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val centreText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = 0x99F1E9D6.toInt()
        textSize = 13f * d
        typeface = body
    }
    private val centreTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = 0xCCD4B06A.toInt()
        textSize = 20f * d
        typeface = display
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x55D4B06A
        strokeWidth = 2f * d
        strokeCap = Paint.Cap.ROUND
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = heightPx
        setMeasuredDimension(w, resolveSize(h, heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val tableW = min(w * 0.36f, 150f * d)
        val top = 46f * d
        tableRect.set((w - tableW) / 2, top, (w + tableW) / 2, h - top)
        val off = 30f * d
        seatPath.set(tableRect.left - off, tableRect.top - off, tableRect.right + off, tableRect.bottom + off)
        val perimeter = perimeterOf(seatPath)
        chipR = min(22f * d, perimeter / seats.size / 2.6f)
        feltPaint.shader = RadialGradient(
            w / 2f, h * 0.45f, h * 0.5f,
            0xFF23664E.toInt(), 0xFF123A2D.toInt(), Shader.TileMode.CLAMP,
        )
        rimPaint.strokeWidth = 9f * d
        rimPaint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF7A5534.toInt(), 0xFF4A301B.toInt(), Shader.TileMode.CLAMP)
        rimLine.strokeWidth = 1.2f * d
        drawn.clear()
    }

    private fun perimeterOf(r: RectF): Float {
        val rad = r.width() / 2
        val straight = r.height() - r.width()
        return 2 * straight + 2 * PI.toFloat() * rad
    }

    /** The point [i] of [n] round the stadium [r], clockwise from the top middle; with its outward normal. */
    private fun seatPoint(r: RectF, i: Int, n: Int): Pair<PointF, PointF> {
        val rad = r.width() / 2
        val straight = r.height() - r.width()
        val p = perimeterOf(r)
        var s = (i.toFloat() / n) * p
        val cx = r.centerX()
        val topC = r.top + rad
        val botC = r.bottom - rad
        val quarter = PI.toFloat() * rad / 2
        fun arc(c: Float, angle: Float): Pair<PointF, PointF> {
            val nx = cos(angle); val ny = sin(angle)
            return PointF(cx + rad * nx, c + rad * ny) to PointF(nx, ny)
        }
        // Top arc, from the top middle to the right side.
        if (s < quarter) return arc(topC, (-PI / 2).toFloat() + s / rad)
        s -= quarter
        if (s < straight) return PointF(r.right, topC + s) to PointF(1f, 0f)
        s -= straight
        if (s < 2 * quarter) return arc(botC, s / rad)
        s -= 2 * quarter
        if (s < straight) return PointF(r.left, botC - s) to PointF(-1f, 0f)
        s -= straight
        return arc(topC, PI.toFloat() + s / rad)
    }

    /** The seats as they look now: while dragging, the dragged chip is inserted at the seat nearest the finger. */
    private fun displayOrder(): List<Int> {
        val drag = dragging ?: return seats
        val rest = seats.filter { it != drag }.toMutableList()
        rest.add(nearestSeat(dragAt), drag)
        return rest
    }

    private fun nearestSeat(at: PointF): Int {
        var best = 0
        var bestD = Float.MAX_VALUE
        for (i in seats.indices) {
            val (p, _) = seatPoint(seatPath, i, seats.size)
            val dd = hypot(p.x - at.x, p.y - at.y)
            if (dd < bestD) { bestD = dd; best = i }
        }
        return best
    }

    override fun onDraw(canvas: Canvas) {
        // Table: brown rim, felt, a fine brass line inside.
        val rad = tableRect.width() / 2
        canvas.drawRoundRect(tableRect, rad, rad, feltPaint)
        canvas.drawRoundRect(tableRect, rad, rad, rimPaint)
        val inner = RectF(tableRect).apply { inset(12f * d, 12f * d) }
        canvas.drawRoundRect(inner, inner.width() / 2, inner.width() / 2, rimLine)
        drawCentre(canvas)

        val order = displayOrder()
        var moving = false
        for ((i, player) in order.withIndex()) {
            val (target, normal) = seatPoint(seatPath, i, order.size)
            val pos = drawn.getOrPut(player) { PointF(target.x, target.y) }
            if (player == dragging) {
                pos.set(dragAt.x, dragAt.y)
            } else {
                pos.x += (target.x - pos.x) * 0.25f
                pos.y += (target.y - pos.y) * 0.25f
                if (abs(target.x - pos.x) > 0.5f || abs(target.y - pos.y) > 0.5f) moving = true
                else pos.set(target.x, target.y)
            }
            if (player != dragging) drawSeat(canvas, player, pos, normal, i, order.size)
        }
        dragging?.let { p ->
            val i = order.indexOf(p)
            drawSeat(canvas, p, drawn.getValue(p), seatPoint(seatPath, i, order.size).second, i, order.size, lifted = true)
        }
        if (moving) postInvalidateOnAnimation()
    }

    private fun drawCentre(canvas: Canvas) {
        val cx = tableRect.centerX()
        val cy = tableRect.centerY()
        canvas.drawText("The", cx, cy - 26f * d, centreTitle)
        canvas.drawText("Chancer", cx, cy - 4f * d, centreTitle)
        canvas.drawText(context.getString(R.string.seating_clockwise_1), cx, cy + 26f * d, centreText)
        canvas.drawText(context.getString(R.string.seating_clockwise_2), cx, cy + 43f * d, centreText)
        // A clockwise arc arrow near the top of the felt.
        val r = tableRect.width() / 2 - 26f * d
        val arcRect = RectF(cx - r, tableRect.top + 26f * d, cx + r, tableRect.top + 26f * d + 2 * r)
        canvas.drawArc(arcRect, 215f, 110f, false, arrowPaint)
        val end = (325.0 * PI / 180).toFloat()
        val ex = arcRect.centerX() + r * cos(end)
        val ey = arcRect.centerY() + r * sin(end)
        val head = Path().apply {
            moveTo(ex - 7f * d, ey - 3f * d); lineTo(ex, ey); lineTo(ex - 2f * d, ey + 7f * d)
        }
        canvas.drawPath(head, arrowPaint)
    }

    private fun drawSeat(canvas: Canvas, player: Int, pos: PointF, normal: PointF, index: Int, n: Int, lifted: Boolean = false) {
        val r = if (lifted) chipR * 1.18f else chipR
        val alpha = if (done(player) && !lifted) 150 else 255
        canvas.drawCircle(pos.x, pos.y + (if (lifted) 6f else 2f) * d, r, shadowPaint)
        chipPaint.color = Chips.color(player)
        chipPaint.alpha = alpha
        canvas.drawCircle(pos.x, pos.y, r, chipPaint)
        // Dashed chip edge.
        ringPaint.color = 0xCCFFFFFF.toInt()
        ringPaint.alpha = (alpha * 0.8f).toInt()
        ringPaint.strokeWidth = r / 7f
        ringPaint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(r / 3.2f, r / 4.5f), 0f)
        canvas.drawCircle(pos.x, pos.y, r - r / 9f, ringPaint)
        ringPaint.pathEffect = null

        // First and last seats get a ring and a badge.
        val first = index == 0
        val last = index == n - 1
        if ((first || last) && !lifted) {
            ringPaint.color = if (first) 0xFFD4B06A.toInt() else 0xFFF1E9D6.toInt()
            ringPaint.alpha = 255
            ringPaint.strokeWidth = 2.5f * d
            canvas.drawCircle(pos.x, pos.y, r + 4f * d, ringPaint)
        }

        chipText.textSize = r * 0.85f
        chipText.color = Chips.textColor(player)
        chipText.alpha = alpha
        val label = Chips.label(player, if (hasName(player)) name(player) else null)
        canvas.drawText(label, pos.x, pos.y - (chipText.descent() + chipText.ascent()) / 2, chipText)

        // Name outside the chip, away from the table.
        val text = name(player).let { if (it.length > 11) it.take(10) + "…" else it }
        val gap = r + 6f * d
        nameText.alpha = alpha
        val ax: Float
        val ay: Float
        if (abs(normal.x) > 0.6f) {
            nameText.textAlign = if (normal.x > 0) Paint.Align.LEFT else Paint.Align.RIGHT
            ax = pos.x + normal.x * gap
            ay = pos.y + 4f * d
        } else {
            nameText.textAlign = Paint.Align.CENTER
            ax = pos.x + normal.x * gap
            ay = if (normal.y < 0) pos.y - gap - 2f * d else pos.y + gap + 12f * d
        }
        canvas.drawText(text, ax, ay, nameText)

        if ((first || last) && !lifted) {
            val badge = context.getString(if (first) R.string.seating_first else R.string.seating_last).uppercase()
            val bw = badgeText.measureText(badge) + 10f * d
            val bx = pos.x
            val by = pos.y - r - 4f * d
            badgePaint.color = if (first) 0xFFD4B06A.toInt() else 0xFFF1E9D6.toInt()
            val rect = RectF(bx - bw / 2, by - 8f * d, bx + bw / 2, by + 6f * d)
            canvas.drawRoundRect(rect, 7f * d, 7f * d, badgePaint)
            badgeText.color = 0xFF14201A.toInt()
            canvas.drawText(badge, bx, by + 2.5f * d, badgeText)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val hit = seats.firstOrNull { p ->
                    val pos = drawn[p] ?: return@firstOrNull false
                    hypot(pos.x - e.x, pos.y - e.y) < chipR * 1.6f
                } ?: return false
                parent.requestDisallowInterceptTouchEvent(true)
                dragging = hit
                dragAt.set(e.x, e.y)
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragging == null) return false
                val before = nearestSeat(dragAt)
                dragAt.set(e.x, e.y)
                if (nearestSeat(dragAt) != before) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val drag = dragging ?: return false
                val newOrder = displayOrder()
                dragging = null
                seats.clear()
                seats.addAll(newOrder)
                if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
                onChanged()
                invalidate()
                // Let the dropped chip settle into its seat.
                drawn[drag]?.set(dragAt.x, dragAt.y)
                return true
            }
        }
        return false
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    /** Call when the seats changed elsewhere (the list view). */
    fun refresh() = invalidate()
}
