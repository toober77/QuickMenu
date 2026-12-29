package com.github.toober77.quickmenu.update

import android.app.Activity
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.github.toober77.appupdater.Updater
import com.github.toober77.quickmenu.R

/**
 * github 變體：設定頁底部的「檢查更新」列，邏輯交給共用 lib AppUpdater。
 * 開啟設定頁時每天最多靜默檢查一次（[Updater.checkQuietly]），有新版只顯示小紅點與提示，不跳視窗；
 * 使用者點這一列才顯示 AppUpdater 的更新視窗（手動檢查、下載進度、安裝引導都由 lib 處理）。
 * 無障礙服務、懸浮選單與小工具不會建立這個類別，也不會連網。
 */
class UpdateSectionController(private val activity: Activity) {

    private val updater: Updater by lazy { Updater.get(activity) }

    private var dot: View? = null
    private var statusText: TextView? = null
    private var destroyed = false

    private fun dp(v: Int) = (v * activity.resources.displayMetrics.density + 0.5f).toInt()

    /** 在設定頁內容底部加上「檢查更新」列。 */
    fun attach(parent: ViewGroup) {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = activity.getDrawable(R.drawable.surface_card_bg)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            isClickable = true
            isFocusable = true
            minimumHeight = dp(56)
            tag = TAG_ROW
            // 只有使用者主動點擊才顯示更新視窗
            setOnClickListener { updater.showDialog(activity) }
        }
        val left = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        left.addView(TextView(activity).apply {
            text = activity.getString(R.string.update_check)
            textSize = 15f
            setTextColor(activity.getColor(R.color.text_primary))
        })
        left.addView(TextView(activity).apply {
            text = activity.getString(R.string.update_current_version, "v" + updater.currentVersion)
            textSize = 12f
            setTextColor(activity.getColor(R.color.text_secondary))
        })
        row.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val d = View(activity).apply {
            background = activity.getDrawable(R.drawable.dot)
            backgroundTintList = ColorStateList.valueOf(activity.getColor(R.color.ok))
            visibility = View.GONE
            tag = TAG_DOT
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        row.addView(d, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(8) })
        dot = d
        val s = TextView(activity).apply {
            textSize = 14f
            gravity = Gravity.END
            setTextColor(activity.getColor(R.color.text_secondary))
        }
        row.addView(s, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        statusText = s

        parent.addView(
            row,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) },
        )
        refreshRow()
    }

    /** 設定頁回到前景：先依快取恢復小紅點（不連網），再做每天最多一次的靜默檢查；從更新視窗返回時也會更新狀態。 */
    fun onResume() {
        if (dot == null) return
        refreshRow()
        updater.checkQuietly { if (!destroyed) refreshRow() }
    }

    fun onDestroy() {
        destroyed = true
    }

    private fun refreshRow() {
        val d = dot ?: return
        val s = statusText ?: return
        val has = updater.hasUpdate()
        d.visibility = if (has) View.VISIBLE else View.GONE
        if (has) {
            val latest = updater.cachedUpdateInfo()?.latestVersion
            s.text = if (latest != null) activity.getString(R.string.update_available, latest) else activity.getString(R.string.update_tap_to_check)
            s.setTextColor(activity.getColor(R.color.ok))
        } else {
            s.text = activity.getString(R.string.update_tap_to_check)
            s.setTextColor(activity.getColor(R.color.text_secondary))
        }
    }

    companion object {
        const val TAG_ROW = "update_row"
        const val TAG_DOT = "update_dot"
    }
}
