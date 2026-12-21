package com.github.toober77.quickmenu.data

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Build
import com.github.toober77.quickmenu.R
import org.json.JSONObject
import java.util.UUID

/** 可由無障礙服務執行的系統操作。 */
enum class BuiltInAction(
    val key: String,
    val globalAction: Int,
    val labelRes: Int,
    val iconRes: Int,
    val minSdk: Int = 1,
) {
    NOTIFICATIONS("notifications", AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, R.string.action_notifications, R.drawable.ic_action_notifications),
    QUICK_SETTINGS("quick_settings", AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, R.string.action_quick_settings, R.drawable.ic_action_quick_settings),
    LOCK_SCREEN("lock_screen", AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN, R.string.action_lock_screen, R.drawable.ic_action_lock),
    SCREENSHOT("screenshot", AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT, R.string.action_screenshot, R.drawable.ic_action_screenshot),
    RECENTS("recents", AccessibilityService.GLOBAL_ACTION_RECENTS, R.string.action_recents, R.drawable.ic_action_recents),
    HOME("home", AccessibilityService.GLOBAL_ACTION_HOME, R.string.action_home, R.drawable.ic_action_home),
    BACK("back", AccessibilityService.GLOBAL_ACTION_BACK, R.string.action_back, R.drawable.ic_action_back),
    POWER_DIALOG("power_dialog", AccessibilityService.GLOBAL_ACTION_POWER_DIALOG, R.string.action_power_dialog, R.drawable.ic_action_power),
    SPLIT_SCREEN("split_screen", AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN, R.string.action_split_screen, R.drawable.ic_action_split_screen);

    val isSupported: Boolean get() = Build.VERSION.SDK_INT >= minSdk

    companion object {
        fun fromKey(key: String?): BuiltInAction? = entries.firstOrNull { it.key == key }
    }
}

/**
 * 選單中的一個項目。
 * - [BuiltIn]：系統操作（下拉通知列等）
 * - [App]：開啟已安裝的 app
 * - [IntentShortcut]：以 Intent URI 儲存的捷徑（舊式 ACTION_CREATE_SHORTCUT 回傳的 Intent，或深層連結）
 *
 * [customLabel] 為使用者自訂名稱（null 表示使用預設名稱）；[showLabel] 為 false 時不顯示名稱。
 */
sealed class QuickMenuItem {
    abstract val id: String
    abstract val customLabel: String?
    abstract val showLabel: Boolean

    data class BuiltIn(
        val action: BuiltInAction,
        override val id: String = UUID.randomUUID().toString(),
        override val customLabel: String? = null,
        override val showLabel: Boolean = true,
    ) : QuickMenuItem()

    data class App(
        val packageName: String,
        val label: String,
        override val id: String = UUID.randomUUID().toString(),
        override val customLabel: String? = null,
        override val showLabel: Boolean = true,
    ) : QuickMenuItem()

    data class IntentShortcut(
        val intentUri: String,
        val label: String,
        override val id: String = UUID.randomUUID().toString(),
        override val customLabel: String? = null,
        override val showLabel: Boolean = true,
    ) : QuickMenuItem()

    /** 預設名稱（未自訂時顯示）。 */
    fun defaultLabel(context: Context): String = when (this) {
        is BuiltIn -> context.getString(action.labelRes)
        is App -> InstalledApps.label(context, packageName) ?: label
        is IntentShortcut -> label
    }

    /** 實際顯示的名稱。 */
    fun displayLabel(context: Context): String = customLabel ?: defaultLabel(context)

    fun withLabel(customLabel: String?, showLabel: Boolean): QuickMenuItem = when (this) {
        is BuiltIn -> copy(customLabel = customLabel, showLabel = showLabel)
        is App -> copy(customLabel = customLabel, showLabel = showLabel)
        is IntentShortcut -> copy(customLabel = customLabel, showLabel = showLabel)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        customLabel?.let { put("customLabel", it) }
        put("showLabel", showLabel)
        when (this@QuickMenuItem) {
            is BuiltIn -> { put("type", TYPE_BUILT_IN); put("action", action.key); put("label", action.key) }
            is App -> { put("type", TYPE_APP); put("package", packageName); put("label", label) }
            is IntentShortcut -> { put("type", TYPE_INTENT); put("intentUri", intentUri); put("label", label) }
        }
    }

    companion object {
        private const val TYPE_BUILT_IN = "builtin"
        private const val TYPE_APP = "app"
        private const val TYPE_INTENT = "intent"

        fun fromJson(o: JSONObject): QuickMenuItem? {
            val id = o.optString("id").ifEmpty { UUID.randomUUID().toString() }
            val label = o.optString("label")
            val custom = if (o.has("customLabel") && !o.isNull("customLabel")) o.optString("customLabel") else null
            val show = o.optBoolean("showLabel", true)
            return when (o.optString("type")) {
                TYPE_BUILT_IN -> BuiltInAction.fromKey(o.optString("action"))?.let { BuiltIn(it, id, custom, show) }
                TYPE_APP -> o.optString("package").takeIf { it.isNotEmpty() }?.let { App(it, label.ifEmpty { it }, id, custom, show) }
                TYPE_INTENT -> o.optString("intentUri").takeIf { it.isNotEmpty() }?.let { IntentShortcut(it, label, id, custom, show) }
                else -> null
            }
        }
    }
}
