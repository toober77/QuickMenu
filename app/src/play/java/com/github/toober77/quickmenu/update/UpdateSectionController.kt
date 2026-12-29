package com.github.toober77.quickmenu.update

import android.app.Activity
import android.view.ViewGroup

/**
 * play 變體（Google Play 發行）：空實作。
 * 不含任何檢查更新、下載或安裝程式，也不在設定頁加入任何更新 UI（「查看更新說明」由 MainActivity 以 AppUpdater 的 ReleaseNotes 提供，兩個變體共用）。
 */
class UpdateSectionController(@Suppress("UNUSED_PARAMETER") activity: Activity) {

    /** 不加入任何 view。 */
    fun attach(@Suppress("UNUSED_PARAMETER") parent: ViewGroup) {}

    fun onResume() {}

    fun onDestroy() {}
}
