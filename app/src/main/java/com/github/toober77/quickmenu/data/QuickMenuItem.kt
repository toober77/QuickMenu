package com.github.toober77.quickmenu.data

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Build
import com.github.toober77.quickmenu.R
import org.json.JSONObject
import java.util.UUID

/**
 * 可由無障礙服務執行的系統操作。
 * [globalAction] 為對應的 AccessibilityService 全域動作；取消、媒體靜音不是全域動作，值為 [NO_GLOBAL_ACTION]，由 ActionExecutor 另外處理。
 */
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
    /** 取消：只收起懸浮選單，不觸發「點外圍時執行動作」。 */
    CANCEL("cancel", -1, R.string.action_cancel, R.drawable.ic_action_cancel),
    /** 媒體靜音：把媒體音量調到 0，再按一次不會恢復原音量。 */
    MEDIA_MUTE("media_mute", -1, R.string.action_media_mute, R.drawable.ic_action_media_mute);

    val isSupported: Boolean get() = Build.VERSION.SDK_INT >= minSdk

    /** 是否可作為「點外圍時執行動作」（取消只是收起選單，放在外圍動作沒有意義）。 */
    val usableAsOutsideAction: Boolean get() = this != CANCEL

    companion object {
        const val NO_GLOBAL_ACTION = -1
        fun fromKey(key: String?): BuiltInAction? = entries.firstOrNull { it.key == key }
    }
}

/** 可替換的通用圖示（極簡細線風格）。 */
enum class GeneralIcon(val id: String, val iconRes: Int, val labelRes: Int) {
    STAR("star", R.drawable.ic_general_star, R.string.icon_star),
    HEART("heart", R.drawable.ic_general_heart, R.string.icon_heart),
    BOLT("bolt", R.drawable.ic_general_bolt, R.string.icon_bolt),
    FLAME("flame", R.drawable.ic_general_flame, R.string.icon_flame),
    HOME("home", R.drawable.ic_general_home, R.string.icon_home),
    SETTINGS("settings", R.drawable.ic_general_settings, R.string.icon_settings),
    SEARCH("search", R.drawable.ic_general_search, R.string.icon_search),
    GRID("grid", R.drawable.ic_general_grid, R.string.icon_grid),
    FOLDER("folder", R.drawable.ic_general_folder, R.string.icon_folder),
    LINK("link", R.drawable.ic_general_link, R.string.icon_link),
    BOOKMARK("bookmark", R.drawable.ic_general_bookmark, R.string.icon_bookmark),
    NOTE("note", R.drawable.ic_general_note, R.string.icon_note),
    MUSIC("music", R.drawable.ic_general_music, R.string.icon_music),
    PLAY("play", R.drawable.ic_general_play, R.string.icon_play),
    CAMERA("camera", R.drawable.ic_general_camera, R.string.icon_camera),
    IMAGE("image", R.drawable.ic_general_image, R.string.icon_image),
    PHONE("phone", R.drawable.ic_general_phone, R.string.icon_phone),
    CHAT("chat", R.drawable.ic_general_chat, R.string.icon_chat),
    MAIL("mail", R.drawable.ic_general_mail, R.string.icon_mail),
    CALENDAR("calendar", R.drawable.ic_general_calendar, R.string.icon_calendar),
    CLOCK("clock", R.drawable.ic_general_clock, R.string.icon_clock),
    PIN("pin", R.drawable.ic_general_pin, R.string.icon_pin),
    WALLET("wallet", R.drawable.ic_general_wallet, R.string.icon_wallet),
    CART("cart", R.drawable.ic_general_cart, R.string.icon_cart);

    companion object {
        fun fromId(id: String?): GeneralIcon? = if (id.isNullOrEmpty()) null else entries.firstOrNull { it.id == id }
    }
}

/**
 * 選單中的一個項目。
 * - [BuiltIn]：系統操作（下拉通知列等）
 * - [App]：開啟已安裝的 app
 * - [IntentShortcut]：以 Intent URI 儲存的捷徑（舊式 ACTION_CREATE_SHORTCUT 回傳的 Intent，或深層連結）
 *
 * [customLabel] 為使用者自訂名稱（null 表示使用預設名稱）；[showLabel] 為 false 時不顯示名稱。
 * [showIcon] 為 false 時不顯示圖示；[customIconId] 為通用圖示 ID（null 表示使用原本的預設圖示／App 圖示）。
 */
sealed class QuickMenuItem {
    abstract val id: String
    abstract val customLabel: String?
    abstract val showLabel: Boolean
    abstract val showIcon: Boolean
    abstract val customIconId: String?

    data class BuiltIn(
        val action: BuiltInAction,
        override val id: String = UUID.randomUUID().toString(),
        override val customLabel: String? = null,
        override val showLabel: Boolean = true,
        override val showIcon: Boolean = true,
        override val customIconId: String? = null,
    ) : QuickMenuItem()

    data class App(
        val packageName: String,
        val label: String,
        override val id: String = UUID.randomUUID().toString(),
        override val customLabel: String? = null,
        override val showLabel: Boolean = true,
        override val showIcon: Boolean = true,
        override val customIconId: String? = null,
    ) : QuickMenuItem()

    data class IntentShortcut(
        val intentUri: String,
        val label: String,
        override val id: String = UUID.randomUUID().toString(),
        override val customLabel: String? = null,
        override val showLabel: Boolean = true,
        override val showIcon: Boolean = true,
        override val customIconId: String? = null,
    ) : QuickMenuItem()

    /** 是否為「取消」動作。 */
    val isCancel: Boolean get() = this is BuiltIn && action == BuiltInAction.CANCEL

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

    /** 更新名稱與圖示設定（編輯對話框儲存時使用）。 */
    fun withAppearance(customLabel: String?, showLabel: Boolean, showIcon: Boolean, customIconId: String?): QuickMenuItem = when (this) {
        is BuiltIn -> copy(customLabel = customLabel, showLabel = showLabel, showIcon = showIcon, customIconId = customIconId)
        is App -> copy(customLabel = customLabel, showLabel = showLabel, showIcon = showIcon, customIconId = customIconId)
        is IntentShortcut -> copy(customLabel = customLabel, showLabel = showLabel, showIcon = showIcon, customIconId = customIconId)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        customLabel?.let { put("customLabel", it) }
        put("showLabel", showLabel)
        put("showIcon", showIcon)
        customIconId?.let { put("customIconId", it) }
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
            // 舊版資料沒有圖示欄位：預設顯示圖示、使用預設圖示
            val showIcon = o.optBoolean("showIcon", true)
            val iconId = if (o.has("customIconId") && !o.isNull("customIconId")) o.optString("customIconId").ifEmpty { null } else null
            return when (o.optString("type")) {
                TYPE_BUILT_IN -> BuiltInAction.fromKey(o.optString("action"))?.let { BuiltIn(it, id, custom, show, showIcon, iconId) }
                TYPE_APP -> o.optString("package").takeIf { it.isNotEmpty() }?.let { App(it, label.ifEmpty { it }, id, custom, show, showIcon, iconId) }
                TYPE_INTENT -> o.optString("intentUri").takeIf { it.isNotEmpty() }?.let { IntentShortcut(it, label, id, custom, show, showIcon, iconId) }
                else -> null
            }
        }
    }
}
