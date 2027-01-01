package com.github.toober77.quickmenu

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.github.toober77.quickmenu.data.BuiltInAction
import com.github.toober77.quickmenu.data.QuickMenuItem
import com.github.toober77.quickmenu.data.QuickMenuRepository
import com.github.toober77.quickmenu.ui.MenuGridRenderer
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** 只在設定 QM_SHOTS_DIR 時輸出離線渲染截圖。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rTW-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    private lateinit var context: Context
    private val outDir: File? = System.getenv("QM_SHOTS_DIR")?.let { File(it).apply { mkdirs() } }

    @Before
    fun setUp() {
        assumeTrue(outDir != null)
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences(QuickMenuRepository.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private val repo get() = QuickMenuRepository(context)
    private fun b(a: BuiltInAction, label: String? = null, showLabel: Boolean = true, showIcon: Boolean = true, icon: String? = null) =
        QuickMenuItem.BuiltIn(a, customLabel = label, showLabel = showLabel, showIcon = showIcon, customIconId = icon)
    private fun app(pkg: String, label: String, showIcon: Boolean = true, icon: String? = null, showLabel: Boolean = true) =
        QuickMenuItem.App(pkg, label, showLabel = showLabel, showIcon = showIcon, customIconId = icon)

    private fun save(bmp: Bitmap, name: String) {
        File(outDir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun renderActivity(a: Activity): Bitmap {
        val decor = a.window.decorView
        val w = context.resources.displayMetrics.widthPixels
        val h = context.resources.displayMetrics.heightPixels
        decor.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        decor.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bmp))
        return bmp
    }

    /** 把選單卡片畫在深色背景上，模擬懸浮選單右下角。 */
    private fun renderMenu(slots: List<QuickMenuItem?>, name: String, scale: Float = 1f) {
        val r = MenuGridRenderer(context)
        val card = r.buildShapeCard(slots, MenuGridRenderer.Options(scale, true))
        val cw = card.layoutParams.width
        val ch = card.layoutParams.height
        val pad = r.dp(24f)
        val w = maxOf(cw + pad * 2, r.dp(300f))
        val h = ch + pad * 2
        val holder = FrameLayout(context).apply { setBackgroundColor(0xFF2A3140.toInt()) }
        holder.addView(card, FrameLayout.LayoutParams(cw, ch, Gravity.BOTTOM or Gravity.END).apply { rightMargin = pad; bottomMargin = pad })
        holder.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        holder.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        holder.draw(Canvas(bmp))
        save(bmp, name)
    }

    @Test
    fun shots() {
        // 1. 4×4 滿格懸浮選單
        val full = List<QuickMenuItem?>(16) { i ->
            listOf(
                b(BuiltInAction.BACK), b(BuiltInAction.HOME), b(BuiltInAction.RECENTS), b(BuiltInAction.POWER_DIALOG),
                app("com.android.settings", "設定", icon = "settings"), app("a", "相機", icon = "camera"), app("b", "音樂", icon = "music"), app("c", "地圖", icon = "pin"),
                app("d", "電話", icon = "phone"), app("e", "訊息", icon = "chat"), app("f", "日曆", icon = "calendar"), b(BuiltInAction.SCREENSHOT),
                b(BuiltInAction.CANCEL), b(BuiltInAction.NOTIFICATIONS), b(BuiltInAction.QUICK_SETTINGS), b(BuiltInAction.MEDIA_MUTE),
            )[i]
        }
        renderMenu(full, "menu-4x4-full.png")

        // 2. 不規則 4×4（L 型 + 取消 + 靜音）
        val irr = MutableList<QuickMenuItem?>(16) { null }
        irr[0] = b(BuiltInAction.CANCEL)
        irr[4] = b(BuiltInAction.MEDIA_MUTE)
        irr[8] = b(BuiltInAction.SCREENSHOT)
        irr[12] = b(BuiltInAction.BACK)
        irr[13] = b(BuiltInAction.NOTIFICATIONS)
        irr[14] = b(BuiltInAction.QUICK_SETTINGS)
        irr[15] = b(BuiltInAction.LOCK_SCREEN)
        renderMenu(irr, "menu-4x4-irregular-L.png")

        // 2b. 交錯 + 中空
        val stag = MutableList<QuickMenuItem?>(16) { null }
        for (i in listOf(1, 3, 4, 6, 9, 11, 12, 14)) stag[i] = b(BuiltInAction.entries[i % 8])
        renderMenu(stag, "menu-4x4-stagger.png")

        // 3. 隱藏圖示與自訂通用圖示
        val icons = MutableList<QuickMenuItem?>(16) { null }
        icons[9] = app("com.android.settings", "只顯示名稱", showIcon = false)
        icons[10] = app("a", "隱藏圖示", showIcon = false)
        icons[11] = b(BuiltInAction.MEDIA_MUTE, showIcon = false)
        icons[13] = app("b", "換成愛心", icon = "heart")
        icons[14] = b(BuiltInAction.NOTIFICATIONS, icon = "star")
        icons[15] = app("c", "", icon = "cart", showLabel = false)
        icons[5] = b(BuiltInAction.CANCEL)
        renderMenu(icons, "menu-hidden-and-custom-icons.png")

        // 4. 預設首次安裝外觀（遷移後不變）
        renderMenu(QuickMenuRepository.defaultSlots(), "menu-default.png")

        // 5. 編輯頁 4×4
        val edit = MutableList<QuickMenuItem?>(16) { null }
        edit[2] = b(BuiltInAction.CANCEL)
        edit[5] = app("a", "相機", icon = "camera")
        edit[7] = app("b", "只顯示名稱", showIcon = false)
        edit[10] = app("c", "", showIcon = false, showLabel = false)
        edit[11] = b(BuiltInAction.MEDIA_MUTE)
        edit[13] = b(BuiltInAction.NOTIFICATIONS)
        edit[14] = b(BuiltInAction.QUICK_SETTINGS, icon = "star")
        edit[15] = b(BuiltInAction.LOCK_SCREEN)
        repo.saveSlots(edit)
        val main = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        save(renderActivity(main), "settings-4x4.png")

        // 5.1 設定頁最下方的「應用程式更新」
        val bottom = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        renderActivity(bottom)
        fun findScroll(v: View): android.widget.ScrollView? {
            if (v is android.widget.ScrollView) return v
            if (v is ViewGroup) for (i in 0 until v.childCount) findScroll(v.getChildAt(i))?.let { return it }
            return null
        }
        val scroll = findScroll(bottom.window.decorView)
        if (scroll != null && scroll.childCount > 0) {
            scroll.scrollTo(0, maxOf(0, scroll.getChildAt(0).height - scroll.height + scroll.paddingTop + scroll.paddingBottom))
            save(renderActivity(bottom), "settings-update.png")
        }
        bottom.finish()

        // 6. 編輯對話框（顯示圖示開關 + 圖示選擇列）
        clickCell(main, 5)
        var dialog = ShadowDialog.getLatestDialog() as AlertDialog
        save(renderDialog(dialog), "edit-dialog-icon-options.png")

        // 7. 通用圖示選擇器
        val iconLabel = findByText(dialog.window!!.decorView, "圖示")
        (iconLabel?.parent as? View)?.performClick()
        dialog = ShadowDialog.getLatestDialog() as AlertDialog
        save(renderDialog(dialog), "icon-picker.png")
        dialog.dismiss()

        // 8. 預覽頁
        val preview = Robolectric.buildActivity(PreviewActivity::class.java).setup().get()
        save(renderActivity(preview), "preview-4x4.png")

        // 9. 圖示總覽
        iconSheet()
    }

    private fun renderDialog(d: AlertDialog): Bitmap {
        val decor = d.window!!.decorView
        val w = (context.resources.displayMetrics.widthPixels * 0.9f).toInt()
        decor.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        decor.layout(0, 0, decor.measuredWidth, decor.measuredHeight)
        val bmp = Bitmap.createBitmap(decor.measuredWidth.coerceAtLeast(1), decor.measuredHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        bmp.eraseColor(0xFF111316.toInt())
        decor.draw(Canvas(bmp))
        return bmp
    }

    private fun findByText(v: View, text: String): TextView? {
        if (v is TextView && v.text?.toString() == text) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findByText(v.getChildAt(i), text)?.let { return it }
        return null
    }

    private fun clickCell(a: Activity, index: Int) {
        val holder = findGrid(a.window.decorView) ?: return
        val cells = ArrayList<FrameLayout>()
        fun walk(v: View) {
            if (v is FrameLayout && v !== holder && v.isClickable && v.parent is android.widget.LinearLayout && (v.parent as View).parent is android.widget.LinearLayout) cells += v
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(holder)
        cells.getOrNull(index)?.performClick()
    }

    private fun findGrid(v: View): FrameLayout? {
        // gridHolder 是包含卡片的 FrameLayout；以卡片背景辨識
        if (v is FrameLayout && v.childCount == 1 && v.getChildAt(0) is FrameLayout && (v.getChildAt(0) as FrameLayout).childCount == 1 && (v.getChildAt(0) as FrameLayout).getChildAt(0) is android.widget.LinearLayout) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findGrid(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun iconSheet() {
        val r = MenuGridRenderer(context)
        val all = listOf(
            R.drawable.ic_action_cancel to "取消", R.drawable.ic_action_media_mute to "媒體靜音",
        ) + com.github.toober77.quickmenu.data.GeneralIcon.entries.map { it.iconRes to context.getString(it.labelRes) }
        val cols = 6
        val cell = r.dp(72f)
        val rows = (all.size + cols - 1) / cols
        val bmp = Bitmap.createBitmap(cols * cell, rows * cell, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFF181A1E.toInt())
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB0B6C0.toInt(); textSize = r.dp(11f).toFloat(); textAlign = android.graphics.Paint.Align.CENTER }
        all.forEachIndexed { i, (res, label) ->
            val x = (i % cols) * cell
            val y = (i / cols) * cell
            val d = context.getDrawable(res)!!
            val size = r.dp(36f)
            d.setBounds(x + (cell - size) / 2, y + r.dp(8f), x + (cell + size) / 2, y + r.dp(8f) + size)
            d.draw(c)
            c.drawText(label, x + cell / 2f, y + cell - r.dp(10f).toFloat(), paint)
        }
        save(bmp, "icon-sheet.png")
    }
}
