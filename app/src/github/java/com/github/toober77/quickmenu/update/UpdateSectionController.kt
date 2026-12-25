package com.github.toober77.quickmenu.update

import android.app.Activity
import android.view.ViewGroup
import android.widget.LinearLayout

/**
 * github 變體：設定頁底部的「檢查更新」區塊（GitHub Releases）。
 * MainActivity 只透過這個類別呼叫，更新邏輯全部留在 github 變體。
 */
class UpdateSectionController(private val activity: Activity) {

    private val ui = UpdateUi(activity)

    private fun dp(v: Int) = (v * activity.resources.displayMetrics.density + 0.5f).toInt()

    /** 在設定頁內容底部加上「檢查更新」列。 */
    fun attach(parent: ViewGroup) {
        parent.addView(
            ui.buildRow(),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) },
        )
    }

    /** 設定頁回到前景：接續等待中的下載／安裝，並在到期時靜默檢查一次。 */
    fun onResume() {
        ui.onResume()
        ui.autoCheckIfDue()
    }

    fun onDestroy() {
        ui.onDestroy()
    }
}
