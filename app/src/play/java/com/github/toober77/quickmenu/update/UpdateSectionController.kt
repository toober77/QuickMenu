package com.github.toober77.quickmenu.update

import android.app.Activity
import android.view.ViewGroup

/**
 * play 變體（Google Play 發行）：空實作。
 * 不含任何檢查更新、下載或安裝程式，也不在設定頁加入任何更新 UI。
 */
class UpdateSectionController(@Suppress("UNUSED_PARAMETER") activity: Activity) {

    /** 不加入任何 view。 */
    fun attach(@Suppress("UNUSED_PARAMETER") parent: ViewGroup) {}

    fun onResume() {}

    fun onDestroy() {}
}
