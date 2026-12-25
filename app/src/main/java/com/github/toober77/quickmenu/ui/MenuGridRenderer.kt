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
import com.github.toober77.quickmenu.data.GeneralIcon
import com.github.toober77.quickmenu.data.InstalledApps
import com.github.toober77.quickmenu.data.QuickMenuItem
import com.github.toober77.quickmenu.data.QuickMenuRepository
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 共用的宮格繪製：懸浮選單、設定頁的 4×4 編輯格、預覽頁都用這裡，確保樣式與尺寸一致。
 * 深色半透明圓角卡片、只有細線分隔、圖示置中、名稱以半透明底置中疊在圖示上。
 * 單格基準寬度約 80dp × 縮放；顯示 4 欄時整張卡片會比 3 欄寬一格。
 */
class MenuGridRenderer(private val context: Context) {

    companion object {
        /** 100% 時單格的基準寬度（dp）。原本 3 欄 240dp，即每格 80dp。 */
        const val BASE_CELL_WIDTH_DP = 80f
        const val BASE_CELL_HEIGHT_DP = 84f
        const val BASE_ICON_DP = 36f
        const val GRID = QuickMenuRepository.GRID
        /** 卡片左右保留的邊距（dp），避免貼齊螢幕邊緣。 */
        const val SCREEN_MARGIN_DP = 24f
    }

    fun dp(v: Float): Int = (v * context.resources.displayMetrics.density).roundToInt()
    private fun dpf(v: Float): Float = v * context.resources.displayMetrics.density

    /** 螢幕可用寬度（扣掉左右邊距）。 */
    private fun availableWidthPx(): Int =
        (context.resources.displayMetrics.widthPixels - dp(SCREEN_MARGIN_DP)).coerceAtLeast(dp(BASE_CELL_WIDTH_DP))

    /**
     * 單格寬度（px）：基準 80dp × 縮放；若 [columns] 欄放不下螢幕可用寬度則等比縮小。
     * [columns] 預設以 4 欄計算上限，讓同一縮放下各形狀的單格大小一致。
     */
    fun cellWidthPx(scale: Float, columns: Int = GRID): Float {
        val base = dpf(BASE_CELL_WIDTH_DP * scale)
        val maxCell = availableWidthPx() / columns.coerceIn(1, GRID).toFloat()
        return min(base, maxCell)
    }

    /** 顯示 [columns] 欄時的卡片寬度，單格寬度固定為基準寬度（必要時受螢幕寬度限制）。 */
    fun cardWidthPx(scale: Float, columns: Int = 3): Int = (cellWidthPx(scale, columns) * columns.coerceIn(1, GRID)).roundToInt()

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
     * 建立完整的 4×4 編輯卡片（含空格）。
     * @param slots 長度 16 的格子
     * @param firstSlot 第一個要顯示的格子（0、4、8 或 12）
     * @param firstColumn 第一個要顯示的欄（0～3）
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
        val cellH = cellHeightPx(s)
        var rowStart = firstSlot
        val startCol = firstColumn.coerceIn(0, GRID - 1)
        while (rowStart <= (GRID - 1) * GRID) {
            if (rowStart != firstSlot) {
                column.addView(View(context).apply { setBackgroundColor(0x24FFFFFF) },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, divider))
            }
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            for (col in startCol until GRID) {
                if (col > startCol) {
                    row.addView(View(context).apply { setBackgroundColor(0x24FFFFFF) },
                        LinearLayout.LayoutParams(divider, LinearLayout.LayoutParams.MATCH_PARENT))
                }
                val index = rowStart + col
                val cell = buildCell(index, slots.getOrNull(index), opts, s)
                cellDecorator?.invoke(index, cell)
                row.addView(cell, LinearLayout.LayoutParams(0, cellH, 1f))
            }
            column.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, cellH))
            rowStart += GRID
        }
        card.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        return card
    }

    /**
     * @param contentScale 圖示與文字的縮放（單格因螢幕寬度被縮小時一起縮小）
     */
    private fun buildCell(index: Int, item: QuickMenuItem?, opts: Options, contentScale: Float): FrameLayout {
        val s = contentScale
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
        if (item.showIcon) {
            iconFor(item, opts.lowSaturation)?.let { icon ->
                cell.addView(ImageView(context).apply {
                    setImageDrawable(icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER))
            }
        }
        val label = item.displayLabel(context).trim()
        if (item.showLabel && label.isNotEmpty()) {
            cell.addView(buildLabel(label, s), FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
                val m = dp(4f * s)
                leftMargin = m; rightMargin = m
            })
        } else if (opts.editor && !item.showIcon) {
            // 編輯頁：圖示與名稱都隱藏時，仍以淡色預設名稱標示這格有設定
            cell.addView(buildLabel(item.defaultLabel(context), s).apply { alpha = 0.45f }, FrameLayout.LayoutParams(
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

    /**
     * 項目要顯示的圖示：有選通用圖示時用通用圖示（單色細線，不受低彩度影響）；
     * 否則系統動作用內建細線圖示，app／捷徑用其圖示（可套用低彩度）。
     * 不考慮 showIcon，呼叫端自行決定是否繪製。
     */
    fun iconFor(item: QuickMenuItem, lowSaturation: Boolean): Drawable? {
        GeneralIcon.fromId(item.customIconId)?.let { return context.getDrawable(it.iconRes)?.mutate() }
        return when (item) {
            is QuickMenuItem.BuiltIn -> context.getDrawable(item.action.iconRes)?.mutate()
            is QuickMenuItem.App -> (InstalledApps.icon(context, item.packageName) ?: context.getDrawable(R.drawable.ic_shortcut_fallback))
                ?.mutate()?.also { if (lowSaturation) desaturate(it) }
            is QuickMenuItem.IntentShortcut -> (shortcutIcon(item) ?: context.getDrawable(R.drawable.ic_shortcut_fallback))
                ?.mutate()?.also { if (lowSaturation) desaturate(it) }
        }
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
     * 格子維持原本 4 欄 × 4 排的位置；上方連續空排與左側連續空欄會省略，右側與下方的空格保留為透明空間，
     * 因此靠右下角對齊時，各欄各排的擺放位置仍然有意義。透明空間不攔截觸控，點下去等同點外圍。
     * 全部空白時退回顯示下排 3 格的空框。
     */
    fun buildShapeCard(slots: List<QuickMenuItem?>, opts: Options): FrameLayout {
        val s = opts.scale
        val occ = List(GRID * GRID) { slots.getOrNull(it) != null }
        if (occ.none { it }) return buildEmptyCard(s)

        val firstRow = (0 until GRID).first { r -> (0 until GRID).any { c -> occ[r * GRID + c] } }
        val firstCol = (0 until GRID).first { c -> (0 until GRID).any { r -> occ[r * GRID + c] } }
        val rows = GRID - firstRow
        val cols = GRID - firstCol
        val cellW = cellWidthPx(s, cols)
        val fit = cellW / dpf(BASE_CELL_WIDTH_DP * s)
        val cellH = (cellHeightPx(s) * fit).roundToInt()
        val divider = dp(1f).coerceAtLeast(1)
        val w = (cellW * cols).roundToInt()
        val h = cellH * rows

        val dividers = ArrayList<FloatArray>()
        for (r in firstRow until GRID) for (c in firstCol until GRID) {
            if (!occ[r * GRID + c]) continue
            val l = (c - firstCol) * cellW
            val t = ((r - firstRow) * cellH).toFloat()
            if (c < GRID - 1 && occ[r * GRID + c + 1]) dividers += floatArrayOf(l + cellW, t, l + cellW, t + cellH)
            if (r < GRID - 1 && occ[(r + 1) * GRID + c]) dividers += floatArrayOf(l, t + cellH, l + cellW, t + cellH)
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
        for (r in firstRow until GRID) for (c in firstCol until GRID) {
            val index = r * GRID + c
            if (!occ[index]) continue
            val cell = buildCell(index, slots[index], opts, s * fit)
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
        card.layoutParams = FrameLayout.LayoutParams(cardWidthPx(s, 3), cellHeightPx(s))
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
