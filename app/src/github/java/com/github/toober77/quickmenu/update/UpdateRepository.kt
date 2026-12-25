package com.github.toober77.quickmenu.update

import android.content.Context
import java.io.File

/** 檢查更新的本機狀態（SharedPreferences）：上次檢查時間、快取的最新 release、等待安裝權限的動作。 */
class UpdateRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var lastCheckMs: Long
        get() = prefs.getLong(KEY_LAST_CHECK, 0L)
        set(v) { prefs.edit().putLong(KEY_LAST_CHECK, v).apply() }

    fun cachedRelease(): ReleaseInfo? {
        val tag = prefs.getString(KEY_TAG, null) ?: return null
        return ReleaseInfo(
            tag = tag,
            notes = prefs.getString(KEY_NOTES, "") ?: "",
            apkName = prefs.getString(KEY_APK_NAME, null),
            apkUrl = prefs.getString(KEY_APK_URL, null),
            apkSize = prefs.getLong(KEY_APK_SIZE, -1L),
        )
    }

    fun cacheRelease(r: ReleaseInfo) {
        prefs.edit()
            .putString(KEY_TAG, r.tag)
            .putString(KEY_NOTES, r.notes)
            .putString(KEY_APK_NAME, r.apkName)
            .putString(KEY_APK_URL, r.apkUrl)
            .putLong(KEY_APK_SIZE, r.apkSize)
            .apply()
    }

    /** 等待使用者開啟「允許安裝不明應用程式」後要接續的動作。 */
    enum class Pending { NONE, DOWNLOAD, INSTALL }

    var pending: Pending
        get() = runCatching { Pending.valueOf(prefs.getString(KEY_PENDING, null) ?: "NONE") }.getOrDefault(Pending.NONE)
        set(v) { prefs.edit().putString(KEY_PENDING, v.name).apply() }

    var pendingApkPath: String?
        get() = prefs.getString(KEY_PENDING_APK, null)
        set(v) { prefs.edit().putString(KEY_PENDING_APK, v).apply() }

    fun pendingApk(): File? = pendingApkPath?.let { File(it) }?.takeIf { it.isFile }

    companion object {
        const val PREFS = "quickmenu_updates"
        private const val KEY_LAST_CHECK = "last_check"
        private const val KEY_TAG = "tag"
        private const val KEY_NOTES = "notes"
        private const val KEY_APK_NAME = "apk_name"
        private const val KEY_APK_URL = "apk_url"
        private const val KEY_APK_SIZE = "apk_size"
        private const val KEY_PENDING = "pending"
        private const val KEY_PENDING_APK = "pending_apk"
    }
}
