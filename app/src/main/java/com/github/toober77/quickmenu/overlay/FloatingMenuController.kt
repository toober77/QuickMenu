package com.github.toober77.quickmenu.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.github.toober77.quickmenu.R
import com.github.toober77.quickmenu.data.BuiltInAction
import com.github.toober77.quickmenu.data.InstalledApps
import com.github.toober77.quickmenu.data.QuickMenuItem
import com.github.toober77.quickmenu.data.QuickMenuRepository

/**
 * 以 TYPE_ACCESSIBILITY_OVERLAY 顯示的懸浮捷徑列表（不需要 SYSTEM_ALERT_WINDOW）。
 * 錨定在畫面右下角（無障礙功能按鈕附近）；點項目外部或按返回鍵關閉。
 *
 * 目前是骨架樣式，之後依 UI 設計替換 [buildMenu] 內容即可。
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
        val root = buildRoot(repository.getItems())
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // 可取得焦點以接收返回鍵；不加 FLAG_NOT_TOUCH_MODAL，外部點擊由 scrim 接收。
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

    private fun buildRoot(items: List<QuickMenuItem>): View {
        val root = BackAwareFrameLayout(themedContext) { hide() }.apply {
            setBackgroundColor(themedContext.getColor(R.color.overlay_scrim))
            isClickable = true
            isFocusableInTouchMode = true
            setOnClickListener { hide() }
        }
        val menu = buildMenu(items)
        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.END,
        )
        root.addView(menu, lp)
        root.setOnApplyWindowInsetsListener { _, insets ->
            val nav = sysBarInsets(insets)
            lp.rightMargin = nav[2] + dp(12)
            lp.bottomMargin = nav[3] + dp(56) // 避開導覽列 / 右下角無障礙按鈕
            menu.layoutParams = lp
            insets
        }
        return root
    }

    private fun buildMenu(items: List<QuickMenuItem>): View {
        val list = LinearLayout(themedContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        if (items.isEmpty()) {
            list.addView(TextView(themedContext).apply {
                text = themedContext.getString(R.string.items_empty)
                setTextColor(themedContext.getColor(R.color.menu_text))
                setPadding(dp(16), dp(12), dp(16), dp(12))
            })
        }
        items.filter { it !is QuickMenuItem.BuiltIn || it.action.isSupported }.forEach { item ->
            list.addView(buildRow(item))
        }
        val scroll = ScrollView(themedContext).apply {
            addView(list)
            isVerticalScrollBarEnabled = false
        }
        return FrameLayout(themedContext).apply {
            background = themedContext.getDrawable(R.drawable.menu_bg)
            elevation = dp(8).toFloat()
            clipToOutline = true
            isClickable = true // 點選單本身不關閉
            addView(scroll)
            layoutParams = FrameLayout.LayoutParams(dp(260), FrameLayout.LayoutParams.WRAP_CONTENT)
            minimumWidth = dp(220)
        }.also {
            // 限制最大高度，項目多時可捲動
            it.addOnLayoutChangeListener { v, _, top, _, bottom, _, _, _, _ ->
                val max = (service.resources.displayMetrics.heightPixels * 0.6f).toInt()
                if (bottom - top > max) v.layoutParams = v.layoutParams.apply { height = max }
            }
        }
    }

    private fun buildRow(item: QuickMenuItem): View {
        val row = LinearLayout(themedContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = themedContext.getDrawable(R.drawable.menu_item_bg)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isClickable = true
            setOnClickListener {
                hide()
                onItemSelected(item)
            }
        }
        iconFor(item)?.let { icon ->
            row.addView(ImageView(themedContext).apply { setImageDrawable(icon) },
                LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(12) })
        }
        row.addView(TextView(themedContext).apply {
            text = labelFor(item)
            textSize = 16f
            setTextColor(themedContext.getColor(R.color.menu_text))
            maxLines = 1
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.minimumWidth = dp(220)
        return row
    }

    fun labelFor(item: QuickMenuItem): String = when (item) {
        is QuickMenuItem.BuiltIn -> themedContext.getString(item.action.labelRes)
        is QuickMenuItem.App -> InstalledApps.label(service, item.packageName) ?: item.label
        is QuickMenuItem.IntentShortcut -> item.label
    }

    private fun iconFor(item: QuickMenuItem): Drawable? = when (item) {
        is QuickMenuItem.App -> InstalledApps.icon(service, item.packageName)
        is QuickMenuItem.IntentShortcut -> null
        is QuickMenuItem.BuiltIn -> themedContext.getDrawable(
            when (item.action) {
                BuiltInAction.NOTIFICATIONS, BuiltInAction.QUICK_SETTINGS -> android.R.drawable.ic_dialog_info
                else -> android.R.drawable.ic_menu_manage
            }
        )?.mutate()?.apply { setTint(themedContext.getColor(R.color.primary)) }
    }


    private fun sysBarInsets(insets: WindowInsets): IntArray =
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            intArrayOf(b.left, b.top, b.right, b.bottom)
        } else {
            @Suppress("DEPRECATION")
            intArrayOf(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }

    private fun dp(v: Int) = (v * service.resources.displayMetrics.density).toInt()

    private class BackAwareFrameLayout(context: Context, private val onBack: () -> Unit) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP) onBack()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    companion object { private const val TAG = "QuickMenu" }
}
