package com.github.toober77.quickmenu

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import com.github.toober77.quickmenu.data.BuiltInAction
import com.github.toober77.quickmenu.data.QuickMenuItem
import com.github.toober77.quickmenu.ui.MenuGridRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShapeCardTest {
    private lateinit var context: Context
    private lateinit var renderer: MenuGridRenderer
    private val density get() = context.resources.displayMetrics.density

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        renderer = MenuGridRenderer(context)
    }

    private fun slots(vararg indices: Int): List<QuickMenuItem?> = List(16) { i ->
        if (i in indices) QuickMenuItem.BuiltIn(BuiltInAction.HOME, id = "s$i", showLabel = false) else null
    }

    private fun card(slots: List<QuickMenuItem?>, scale: Float = 1f): FrameLayout =
        renderer.buildShapeCard(slots, MenuGridRenderer.Options(scale, true))

    private fun dp(v: Float) = v * density

    /** 卡片中實際放入的格子（以 contentDescription 對應項目）。 */
    private fun cellCount(card: FrameLayout) = (0 until card.childCount).count { card.getChildAt(it) is FrameLayout }

    private fun layout(card: FrameLayout) {
        val lp = card.layoutParams
        card.measure(View.MeasureSpec.makeMeasureSpec(lp.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(lp.height, View.MeasureSpec.EXACTLY))
        card.layout(0, 0, lp.width, lp.height)
    }

    @Test
    fun full4x4IsFourCellsWideAndTall() {
        val c = card(slots(*(0 until 16).toList().toIntArray()))
        assertEquals(dp(320f), c.layoutParams.width.toFloat(), dp(1.5f))
        assertEquals(dp(84f * 4), c.layoutParams.height.toFloat(), dp(1.5f))
        assertEquals(16, cellCount(c))
    }

    @Test
    fun threeColumnsKeepOriginalCellSize() {
        // 舊版預設：底排右側三格 → 寬度仍約 240dp、單格約 80dp
        val c = card(slots(13, 14, 15))
        assertEquals(dp(240f), c.layoutParams.width.toFloat(), dp(1.5f))
        assertEquals(dp(84f), c.layoutParams.height.toFloat(), dp(1.5f))
    }

    @Test
    fun leftEmptyColumnsAreTrimmed() {
        // 只有最右欄（3、7、11、15）
        val c = card(slots(3, 7, 11, 15))
        assertEquals(dp(80f), c.layoutParams.width.toFloat(), dp(1.5f))
        assertEquals(dp(84f * 4), c.layoutParams.height.toFloat(), dp(1.5f))
        // 左兩欄空：剩 2 欄
        val c2 = card(slots(2, 10, 15))
        assertEquals(dp(160f), c2.layoutParams.width.toFloat(), dp(1.5f))
    }

    @Test
    fun topEmptyRowsAreTrimmed() {
        // 只有最底排左欄
        val c = card(slots(12))
        assertEquals(dp(320f), c.layoutParams.width.toFloat(), dp(1.5f)) // 右側空格保留透明
        assertEquals(dp(84f), c.layoutParams.height.toFloat(), dp(1.5f))
        // 從第 3 排開始有東西 → 2 排
        val c2 = card(slots(8, 15))
        assertEquals(dp(84f * 2), c2.layoutParams.height.toFloat(), dp(1.5f))
    }

    @Test
    fun lShapeAndHoleRenderWithRoundedOutline() {
        // L 型：左欄整欄 + 底排
        val l = card(slots(0, 4, 8, 12, 13, 14, 15))
        assertEquals(7, cellCount(l))
        assertEquals(dp(320f), l.layoutParams.width.toFloat(), dp(1.5f))
        assertEquals(dp(84f * 4), l.layoutParams.height.toFloat(), dp(1.5f))
        layout(l)
        val bmp = Bitmap.createBitmap(l.width, l.height, Bitmap.Config.ARGB_8888)
        l.draw(Canvas(bmp))
        // 外框內（左上格中央）有底色；L 的缺口（右上角）透明
        assertTrue(android.graphics.Color.alpha(bmp.getPixel((dp(40f)).toInt(), (dp(42f)).toInt())) > 150)
        assertTrue(android.graphics.Color.alpha(bmp.getPixel((dp(280f)).toInt(), (dp(42f)).toInt())) < 20)
        // 外凸圓角：左上角像素透明
        assertTrue(android.graphics.Color.alpha(bmp.getPixel(1, 1)) < 20)

        // 中空洞：外圈 12 格，中間 5、6、9、10 空
        val ring = card(slots(0, 1, 2, 3, 4, 7, 8, 11, 12, 13, 14, 15))
        assertEquals(12, cellCount(ring))
        layout(ring)
        val hb = Bitmap.createBitmap(ring.width, ring.height, Bitmap.Config.ARGB_8888)
        ring.draw(Canvas(hb))
        assertTrue(android.graphics.Color.alpha(hb.getPixel((dp(160f)).toInt(), (dp(168f)).toInt())) < 20)
        assertTrue(android.graphics.Color.alpha(hb.getPixel((dp(40f)).toInt(), (dp(42f)).toInt())) > 150)
    }

    @Test
    fun diagonalSeparatedCellsAndSingleCell() {
        val d = card(slots(0, 5, 10, 15))
        assertEquals(4, cellCount(d))
        val one = card(slots(5))
        assertEquals(1, cellCount(one))
        // 單格在第 2 欄：右側第 3、4 欄保留透明 → 3 欄寬
        assertEquals(dp(240f), one.layoutParams.width.toFloat(), dp(1.5f))
        assertEquals(dp(84f * 3), one.layoutParams.height.toFloat(), dp(1.5f))
    }

    @Test
    fun emptyFallsBackToThreeCellBottomRow() {
        val c = card(List(16) { null })
        assertEquals(dp(240f), c.layoutParams.width.toFloat(), dp(1.5f))
        assertEquals(dp(84f), c.layoutParams.height.toFloat(), dp(1.5f))
    }

    @Test
    fun editorCardHasSixteenCells() {
        val c = renderer.buildCard(slots(0, 15), 0, MenuGridRenderer.Options(1f, true, editor = true))
        val column = c.getChildAt(0) as android.widget.LinearLayout
        assertEquals(7, column.childCount) // 4 排 + 3 條分隔線
        var cells = 0
        for (i in 0 until column.childCount) {
            val row = column.getChildAt(i) as? android.widget.LinearLayout ?: continue
            cells += (0 until row.childCount).count { row.getChildAt(it) is FrameLayout }
        }
        assertEquals(16, cells)
    }
}
