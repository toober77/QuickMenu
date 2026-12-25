package com.github.toober77.quickmenu.ui

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import kotlin.math.abs
import kotlin.math.min

/**
 * 依「有設定的格子」聯集畫出的背景：外框跟著佔用格子走，可為 L 形、階梯形等非長方形。
 * 外框上每一個轉角（外凸與內凹）都以圓角連接，並加上細邊框。
 *
 * @param occupied 長度 16 的佔用旗標（索引 = 排 * 4 + 欄，4×4）
 * @param firstRow 顯示範圍的第一排（之前的空排已省略）
 */
class OccupiedShapeDrawable(
    occupied: List<Boolean>,
    private val firstRow: Int,
    private val firstCol: Int,
    private val radius: Float,
    private val fillColor: Int,
    private val strokeColor: Int,
    private val strokeWidth: Float,
    dividerColor: Int,
    private val dividerWidth: Float,
    private val shadowRadius: Float = 0f,
    /** 要畫的細分隔線：(x1, y1, x2, y2)，座標相對於本 drawable。 */
    private val dividers: List<FloatArray> = emptyList(),
) : Drawable() {

    private val occ = BooleanArray(GRID * GRID) { occupied.getOrNull(it) == true }
    private val path = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor; style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor; style = Paint.Style.STROKE; this.strokeWidth = strokeWidth
    }
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dividerColor; style = Paint.Style.STROKE; strokeWidth = dividerWidth }

    private fun isOcc(r: Int, c: Int) = r in 0 until GRID && c in 0 until GRID && occ[r * GRID + c]

    override fun onBoundsChange(bounds: android.graphics.Rect) {
        super.onBoundsChange(bounds)
        buildPath()
    }

    /** 格子 (r, c) 的邊界（含半條邊框內縮，讓邊框完整顯示）。 */
    private fun cellRect(r: Int, c: Int): RectF {
        val b = bounds
        val inset = strokeWidth / 2f
        val cw = (b.width() - strokeWidth) / (GRID - firstCol)
        val ch = (b.height() - strokeWidth) / (GRID - firstRow)
        val left = b.left + inset + (c - firstCol) * cw
        val top = b.top + inset + (r - firstRow) * ch
        return RectF(left, top, left + cw, top + ch)
    }

    private data class Edge(val x1: Int, val y1: Int, val x2: Int, val y2: Int) {
        val dx get() = x2 - x1
        val dy get() = y2 - y1
    }

    private fun buildPath() {
        path.reset()
        if (bounds.isEmpty) return
        // 以格點座標（欄 0..4、排 0..4）收集邊界邊，方向讓佔用格在右側（順時針）
        val edges = ArrayList<Edge>()
        for (r in 0 until GRID) for (c in 0 until GRID) {
            if (!isOcc(r, c)) continue
            if (!isOcc(r - 1, c)) edges += Edge(c, r, c + 1, r)         // 上：向右
            if (!isOcc(r, c + 1)) edges += Edge(c + 1, r, c + 1, r + 1) // 右：向下
            if (!isOcc(r + 1, c)) edges += Edge(c + 1, r + 1, c, r + 1) // 下：向左
            if (!isOcc(r, c - 1)) edges += Edge(c, r + 1, c, r)         // 左：向上
        }
        val unused = edges.toMutableList()
        val loops = ArrayList<List<Edge>>()
        while (unused.isNotEmpty()) {
            val loop = ArrayList<Edge>()
            var cur = unused.removeAt(0)
            loop += cur
            while (true) {
                val candidates = unused.filter { it.x1 == cur.x2 && it.y1 == cur.y2 }
                if (candidates.isEmpty()) break
                // 對角相接時有兩個出口：選最靠右的轉彎，維持各自的外框
                val next = candidates.minByOrNull { turnRank(cur, it) }!!
                unused.remove(next)
                if (next.x2 == loop[0].x1 && next.y2 == loop[0].y1) { loop += next; cur = next; break }
                loop += next
                cur = next
            }
            loops += loop
        }
        for (loop in loops) addRoundedLoop(loop)
    }

    /** 0 = 右轉、1 = 直行、2 = 左轉（螢幕座標 y 向下，右轉 cross > 0）。 */
    private fun turnRank(a: Edge, b: Edge): Int {
        val cross = a.dx * b.dy - a.dy * b.dx
        return when {
            cross > 0 -> 0
            cross == 0 -> 1
            else -> 2
        }
    }

    private fun gx(x: Int): Float = cellRect(firstRow, firstCol).left + (x - firstCol) * cellRect(firstRow, firstCol).width()
    private fun gy(y: Int): Float = cellRect(firstRow, firstCol).top + (y - firstRow) * cellRect(firstRow, firstCol).height()

    private fun addRoundedLoop(loop: List<Edge>) {
        val n = loop.size
        if (n < 4) return
        // 只保留轉角頂點
        val corners = ArrayList<Int>()
        for (i in 0 until n) {
            val prev = loop[(i - 1 + n) % n]
            if (prev.dx != loop[i].dx || prev.dy != loop[i].dy) corners += i
        }
        if (corners.size < 4) return
        val px = corners.map { gx(loop[it].x1) }
        val py = corners.map { gy(loop[it].y1) }
        val m = corners.size
        // 每個轉角的圓角半徑：不超過相鄰邊長的一半
        val rad = FloatArray(m) { i ->
            val j = (i + 1) % m
            val k = (i - 1 + m) % m
            val lenNext = abs(px[j] - px[i]) + abs(py[j] - py[i])
            val lenPrev = abs(px[i] - px[k]) + abs(py[i] - py[k])
            min(radius, min(lenNext, lenPrev) / 2f)
        }
        // 相鄰轉角共用一條邊時，兩個半徑加起來不能超過邊長
        for (i in 0 until m) {
            val j = (i + 1) % m
            val len = abs(px[j] - px[i]) + abs(py[j] - py[i])
            val sum = rad[i] + rad[j]
            if (sum > len && sum > 0f) {
                val f = len / sum
                rad[i] *= f; rad[j] *= f
            }
        }
        val sub = Path()
        for (i in 0 until m) {
            val k = (i - 1 + m) % m
            val j = (i + 1) % m
            val r = rad[i]
            val inDx = sign(px[i] - px[k]); val inDy = sign(py[i] - py[k])
            val outDx = sign(px[j] - px[i]); val outDy = sign(py[j] - py[i])
            val ax = px[i] - inDx * r; val ay = py[i] - inDy * r   // 進入轉角前
            val bx = px[i] + outDx * r; val by = py[i] + outDy * r // 離開轉角後
            if (i == 0) sub.moveTo(ax, ay) else sub.lineTo(ax, ay)
            if (r <= 0.01f) { sub.lineTo(px[i], py[i]); continue }
            // 圓心：從 A 沿進入方向的右側（或左側）偏移 r；用二次貝茲近似四分之一圓在這裡不夠精準，改用圓弧
            val cross = inDx * outDy - inDy * outDx
            val cx: Float; val cy: Float
            if (cross > 0) { // 右轉：圓心在右側
                cx = ax + (-inDy) * r; cy = ay + inDx * r
            } else {         // 左轉（內凹）：圓心在左側
                cx = ax + inDy * r; cy = ay + (-inDx) * r
            }
            val oval = RectF(cx - r, cy - r, cx + r, cy + r)
            val start = Math.toDegrees(Math.atan2((ay - cy).toDouble(), (ax - cx).toDouble())).toFloat()
            val sweep = if (cross > 0) 90f else -90f
            sub.arcTo(oval, start, sweep, false)
        }
        sub.close()
        path.addPath(sub)
    }

    private fun sign(v: Float) = if (v > 0.001f) 1f else if (v < -0.001f) -1f else 0f

    /** 外框路徑（供裁切水波紋使用）。 */
    fun outlinePath(): Path = Path(path)

    override fun draw(canvas: Canvas) {
        // 陰影需要軟體繪製；硬體畫布不支援時略過陰影
        if (shadowRadius > 0f && !canvas.isHardwareAccelerated) fill.setShadowLayer(shadowRadius, 0f, shadowRadius / 3f, 0x66000000)
        else fill.clearShadowLayer()
        canvas.drawPath(path, fill)
        for (d in dividers) canvas.drawLine(d[0], d[1], d[2], d[3], dividerPaint)
        canvas.drawPath(path, stroke)
    }

    companion object {
        /** 宮格的排數／欄數。 */
        const val GRID = 4
    }

    override fun setAlpha(alpha: Int) { fill.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { fill.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

}
