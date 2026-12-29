package com.github.toober77.quickmenu

import android.app.Application

/** App 行程啟動。 */
class QuickMenuApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ensureUpdaterRegistered()
    }

    /**
     * AppUpdater 由 lib manifest 內的初始化 ContentProvider 註冊 Updater 實作。
     * 實機上系統會在 Application.onCreate 之前建立它；Robolectric 單元測試不會自動建立 library 的 provider，
     * 所以這裡主動取得一次該 provider（已建立時只是取得既有實例，不會重複初始化）。
     * 只是註冊實作，不會檢查更新或連網。
     */
    private fun ensureUpdaterRegistered() {
        for (suffix in listOf("appupdater.github-init", "appupdater.play-init")) {
            try {
                contentResolver.acquireContentProviderClient("$packageName.$suffix")?.close()
            } catch (_: Throwable) {
            }
        }
    }
}
