package com.github.toober77.quickmenu.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.Path
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.github.toober77.quickmenu.R
import com.github.toober77.quickmenu.data.InstalledApps
import com.github.toober77.quickmenu.data.QuickMenuItem
import kotlin.math.roundToInt

/**
 * 共用的宮格繪製：懸浮選單、設定頁的 3×3 編輯格、預覽頁都用這裡，確保樣式與尺寸一致。
 * 深色半透明圓角卡片、只有細線分隔、圖示置中、名稱以半透明底置中疊在圖示上。
 */
class MenuGridRenderer(private val context: Context) {

    companion object {
        /** 100% 時的基準尺寸（dp）。 */
        const val BASE_WIDTH_DP = 240f
        const val BASE_CELL_HEIGHT_DP = 84f
        const val BASE_ICON_DP = 36f
    }

    fun dp(v: Float): Int = (v * context.resources.displayMetrics.density).roundToInt()
    private fun dpf(v: Float): Float = v * context.resources.displayMetrics.density

    /** 3 欄時的卡片寬度。 */
    fun cardWidthPx(scale: Float) = dp(BASE_WIDTH_DP * scale)

    /** 顯示 [columns] 欄（1～3）時的卡片寬度，單格寬度與 3 欄時相同。 */
    fun cardWidthPx(scale: Float, columns: Int): Int = dp(BASE_WIDTH_DP * scale * columns.coerceIn(1, 3) / 3f)
    fun cellHeightPx(scale: Float) = dp(BASE_CELL_HEIGHT_DP * scale)

    class Options(
        val scale: Float,
        val lowSaturation: Boolean,
        /** 編輯模式：空格顯示 +，並可設定點擊 / 長按。 */
        val editor: Boolean = false,
        val onCellClick: ((Int) -> Unit)? = null,
        val onCellLongClick: ((Int, View) -> Boolean)? = null,
    )

    /**
     * 建立卡片。
     * @param slots 長度 9 的格子
     * @param firstSlot 第一個要顯示的格子（0、3 或 6）
     * @param firstColumn 第一個要顯示的欄（0、1 或 2）；左側整欄空白時可略過
     */
    fun buildCard(slots: List<QuickMenuItem?>, firstSlot: Int, opts: Options, firstColumn: Int = 0, cellDecorator: ((Int, FrameLayout) -> Unit)? = null): FrameLayout {
        val s = opts.scale
        val card = FrameLayout(context).apply {
            background = context.getDrawable(R.drawable.menu_card_bg)
            elevation = dpf(8f * s)
            clipToOutline = true
            isClickable = true
        }
        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val divider = dp(1f).coerceAtLeast(1)
        var rowStart = firstSlot
        val startCol = firstColumn.coerceIn(0, 2)
        while (rowStart <= 6) {
            if (rowStart != firstSlot) {
                column.addView(View(context).apply { setBackgroundColor(0x24FFFFFF) },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, divider))
            }
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            for (col in startCol..2) {
                if (col > startCol) {
                    row.addView(View(context).apply { setBackgroundColor(0x24FFFFFF) },
                        LinearLayout.LayoutParams(divider, LinearLayout.LayoutParams.MATCH_PARENT))
                }
                val index = rowStart + col
                val cell = buildCell(index, slots.getOrNull(index), opts)
                cellDecorator?.invoke(index, cell)
                row.addView(cell, LinearLayout.LayoutParams(0, cellHeightPx(s), 1f))
            }
            column.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, cellHeightPx(s)))
            rowStart += 3
        }
        card.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        return card
    }

    private fun buildCell(index: Int, item: QuickMenuItem?, opts: Options): FrameLayout {
        val s = opts.scale
        val cell = FrameLayout(context)
        if (item == null) {
            if (opts.editor) {
                val size = dp(22f * s)
                cell.addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_plus)
                    alpha = 0.55f
                }, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
                cell.background = context.getDrawable(R.drawable.cell_ripple)
                opts.onCellClick?.let { cb -> cell.setOnClickListener { cb(index) } }
                cell.contentDescription = context.getString(R.string.add_item)
            }
            return cell
        }
        val iconSize = dp(BASE_ICON_DP * s)
        iconFor(item, opts.lowSaturation)?.let { icon ->
            cell.addView(ImageView(context).apply {
                setImageDrawable(icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER))
        }
        val label = item.displayLabel(context).trim()
        if (item.showLabel && label.isNotEmpty()) {
            cell.addView(buildLabel(label, s), FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
                val m = dp(4f * s)
                leftMargin = m; rightMargin = m
            })
        }
        cell.background = context.getDrawable(R.drawable.cell_ripple)
        opts.onCellClick?.let { cb -> cell.setOnClickListener { cb(index) } }
        opts.onCellLongClick?.let { cb -> cell.setOnLongClickListener { v -> cb(index, v) } }
        cell.contentDescription = label.ifEmpty { item.defaultLabel(context) }
        return cell
    }

    /** 置中疊在圖示上的名稱：深色半透明圓角底、字級依長度調整、最多兩行。 */
    private fun buildLabel(label: String, s: Float): TextView {
        val len = label.codePointCount(0, label.length)
        val baseSp = when {
            len <= 2 -> 13f
            len <= 4 -> 12f
            len <= 6 -> 11f
            else -> 10f
        }
        return TextView(context).apply {
            text = label
            setTextColor(0xFFF2F4F8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, baseSp * s.coerceIn(0.8f, 1.2f))
            gravity = Gravity.CENTER
            maxLines = 2
            includeFontPadding = false
            background = context.getDrawable(R.drawable.label_badge_bg)
            val px = dp(5f * s); val py = dp(2f * s)
            setPadding(px, py, px, py)
        }
    }

    fun iconFor(item: QuickMenuItem, lowSaturation: Boolean): Drawable? = when (item) {
        is QuickMenuItem.BuiltIn -> context.getDrawable(item.action.iconRes)?.mutate()
        is QuickMenuItem.App -> (InstalledApps.icon(context, item.packageName) ?: context.getDrawable(R.drawable.ic_shortcut_fallback))
            ?.mutate()?.also { if (lowSaturation) desaturate(it) }
        is QuickMenuItem.IntentShortcut -> (shortcutIcon(item) ?: context.getDrawable(R.drawable.ic_shortcut_fallback))
            ?.mutate()?.also { if (lowSaturation) desaturate(it) }
    }

    private fun shortcutIcon(item: QuickMenuItem.IntentShortcut): Drawable? = runCatching {
        val intent = Intent.parseUri(item.intentUri, Intent.URI_INTENT_SCHEME)
        val pm = context.packageManager
        val pkg = intent.getPackage()
        intent.component?.let { cn -> runCatching { pm.getActivityIcon(cn) }.getOrNull() }
            ?: pkg?.let { InstalledApps.icon(context, it) }
            ?: intent.resolveActivity(pm)?.let { cn -> runCatching { pm.getActivityIcon(cn) }.getOrNull() }
    }.getOrNull()

    private fun desaturate(d: Drawable) {
        d.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.2f) })
    }

    /**
     * 懸浮選單 / 預覽用：只畫有設定的格子，外框跟著佔用格子的形狀走（可非長方形），所有外緣轉角皆圓角。
     * 格子維持原本 3 欄 × 3 排的位置；上方連續空排與左側連續空欄會省略，右側與下方的空格保留為透明空間，
     * 因此靠右下角對齊時，左 / 中 / 右的擺放位置仍然有意義。透明空間不攔截觸控，點下去等同點外圍。
     * 全部空白時退回顯示下排 3 格的空框。
     */
    fun buildShapeCard(slots: List<QuickMenuItem?>, opts: Options): FrameLayout {
        val s = opts.scale
        val occ = List(9) { slots.getOrNull(it) != null }
        if (occ.none { it }) return buildEmptyCard(s)

        val firstRow = (0..2).first { r -> (0..2).any { c -> occ[r * 3 + c] } }
        val firstCol = (0..2).first { c -> (0..2).any { r -> occ[r * 3 + c] } }
        val rows = 3 - firstRow
        val cols = 3 - firstCol
        val fullW = cardWidthPx(s)
        val cellW = fullW / 3f
        val cellH = cellHeightPx(s)
        val divider = dp(1f).coerceAtLeast(1)
        val w = (cellW * cols).roundToInt()
        val h = cellH * rows

        val dividers = ArrayList<FloatArray>()
        for (r in firstRow..2) for (c in firstCol..2) {
            if (!occ[r * 3 + c]) continue
            val l = (c - firstCol) * cellW
            val t = ((r - firstRow) * cellH).toFloat()
            if (c < 2 && occ[r * 3 + c + 1]) dividers += floatArrayOf(l + cellW, t, l + cellW, t + cellH)
            if (r < 2 && occ[(r + 1) * 3 + c]) dividers += floatArrayOf(l, t + cellH, l + cellW, t + cellH)
        }
        val bg = OccupiedShapeDrawable(
            occupied = occ,
            firstRow = firstRow,
            firstCol = firstCol,
            radius = dpf(20f),
            fillColor = 0xE2181A1E.toInt(),
            strokeColor = 0x26FFFFFF,
            strokeWidth = divider.toFloat(),
            dividerColor = 0x24FFFFFF,
            dividerWidth = divider.toFloat(),
            shadowRadius = dpf(8f * s),
            dividers = dividers,
        )
        // 不用 elevation：非凸形狀的 elevation 陰影只會是外接矩形；改由背景沿形狀畫陰影（軟體圖層）
        val card = ShapeClipFrameLayout(context, bg).apply {
            background = bg
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        }
        for (r in firstRow..2) for (c in firstCol..2) {
            val index = r * 3 + c
            if (!occ[index]) continue
            val cell = buildCell(index, slots[index], opts)
            card.addView(cell, FrameLayout.LayoutParams(cellW.roundToInt(), cellH, Gravity.TOP or Gravity.START).apply {
                leftMargin = ((c - firstCol) * cellW).roundToInt()
                topMargin = (r - firstRow) * cellH
            })
        }
        card.layoutParams = FrameLayout.LayoutParams(w, h)
        return card
    }

    private fun buildEmptyCard(s: Float): FrameLayout {
        val card = FrameLayout(context).apply {
            background = context.getDrawable(R.drawable.menu_card_bg)
            elevation = dpf(8f * s)
            isClickable = true
        }
        card.layoutParams = FrameLayout.LayoutParams(cardWidthPx(s), cellHeightPx(s))
        return card
    }

    /** 依外框形狀裁切子 view（水波紋不會畫到圓角外）。 */
    private class ShapeClipFrameLayout(context: Context, private val shape: OccupiedShapeDrawable) : FrameLayout(context) {
        private val clip = Path()
        override fun dispatchDraw(canvas: Canvas) {
            clip.set(shape.outlinePath())
            val save = canvas.save()
            if (!clip.isEmpty) canvas.clipPath(clip)
            super.dispatchDraw(canvas)
            canvas.restoreToCount(save)
        }
    }
}
