package com.github.toober77.quickmenu.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import com.github.toober77.quickmenu.R
import com.github.toober77.quickmenu.data.QuickMenuItem
import com.github.toober77.quickmenu.data.QuickMenuRepository
import com.github.toober77.quickmenu.ui.MenuGridRenderer

/**
 * 以 TYPE_ACCESSIBILITY_OVERLAY 顯示的懸浮捷徑宮格（不需要 SYSTEM_ALERT_WINDOW）。
 * 錨定在畫面右下角（無障礙功能按鈕附近）；依內容由下排往上展開為 3 / 6 / 9 格。
 * 點卡片外部或按返回鍵關閉；點項目後關閉並執行。
 */
class FloatingMenuController(
    private val service: AccessibilityService,
    private val repository: QuickMenuRepository,
    private val onItemSelected: (QuickMenuItem) -> Unit,
) {
    private val windowManager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val themedContext: Context = ContextThemeWrapper(service, R.style.Theme_QuickMenu)
    private var rootView: View? = null

    val isShowing: Boolean get() = rootView != null

    fun toggle() = if (isShowing) hide() else show()

    fun show() {
        if (isShowing) return
        val root = buildRoot()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // 可取得焦點以接收返回鍵；外部點擊由全螢幕底層接收。
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "QuickMenu"
        }
        try {
            windowManager.addView(root, params)
            rootView = root
            root.requestFocus()
        } catch (e: Exception) {
            Log.w(TAG, "addView failed", e)
        }
    }

    fun hide() {
        val v = rootView ?: return
        rootView = null
        runCatching { windowManager.removeViewImmediate(v) }
    }

    private fun buildRoot(): View {
        val root = BackAwareFrameLayout(themedContext) { v ->
            // 按返回鍵離開
            clickHaptic(v)
            hide()
        }.apply {
            isFocusableInTouchMode = true
            isClickable = true
            setOnClickListener {
                // 點選單外部離開
                clickHaptic(it)
                hide()
            }
        }
        val slots = repository.getSlots()
        val renderer = MenuGridRenderer(themedContext)
        val scale = repository.menuSizePercent / 100f
        val card = renderer.buildCard(
            slots,
            QuickMenuRepository.firstVisibleSlot(slots),
            MenuGridRenderer.Options(
                scale = scale,
                lowSaturation = repository.lowSaturationIcons,
                onCellClick = { index ->
                    val item = slots.getOrNull(index) ?: return@Options
                    clickHaptic(root)
                    hide()
                    onItemSelected(item)
                },
            ),
            firstColumn = QuickMenuRepository.firstVisibleColumn(slots),
        )
        // 卡片本身吃掉點擊，避免點到卡片內的空白格時被當成「點外面」而關閉
        card.setOnClickListener { }
        val lp = FrameLayout.LayoutParams(renderer.cardWidthPx(scale, QuickMenuRepository.visibleColumnCount(slots)), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END)
        root.addView(card, lp)
        root.setOnApplyWindowInsetsListener { _, insets ->
            val nav = sysBarInsets(insets)
            lp.rightMargin = nav[2] + renderer.dp(12f)
            lp.bottomMargin = nav[3] + renderer.dp(56f) // 避開導覽列 / 右下角無障礙按鈕
            card.layoutParams = lp
            insets
        }
        return root
    }

    private fun sysBarInsets(insets: WindowInsets): IntArray =
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            intArrayOf(b.left, b.top, b.right, b.bottom)
        } else {
            @Suppress("DEPRECATION")
            intArrayOf(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }

    private class BackAwareFrameLayout(context: Context, private val onBack: (View) -> Unit) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP) onBack(this)
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    companion object {
        private const val TAG = "QuickMenu"

        /** 短促的點擊震動（與一般按鈕點擊相同，不需要 VIBRATE 權限）。 */
        fun clickHaptic(v: View) {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }
}
