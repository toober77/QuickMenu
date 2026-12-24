package com.github.toober77.quickmenu.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * 以 SharedPreferences + org.json 儲存固定 9 格的選單配置與設定。
 * 格子索引 0..8：上排 0,1,2；中排 3,4,5；下排 6,7,8。
 */
class QuickMenuRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 回傳長度 9 的格子列表（空格為 null）。若只有舊版清單格式，會自動由下往上遷移。 */
    fun getSlots(): List<QuickMenuItem?> {
        prefs.getString(KEY_SLOTS, null)?.let { raw ->
            return try {
                val arr = JSONArray(raw)
                List(SLOT_COUNT) { i -> if (i < arr.length() && !arr.isNull(i)) arr.optJSONObject(i)?.let(QuickMenuItem::fromJson) else null }
            } catch (e: Exception) {
                defaultSlots()
            }
        }
        prefs.getString(KEY_ITEMS_LEGACY, null)?.let { raw ->
            val migrated = try {
                val arr = JSONArray(raw)
                migrateLegacy((0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(QuickMenuItem::fromJson) })
            } catch (e: Exception) {
                defaultSlots()
            }
            saveSlots(migrated)
            prefs.edit().remove(KEY_ITEMS_LEGACY).apply()
            return migrated
        }
        return defaultSlots()
    }

    fun saveSlots(slots: List<QuickMenuItem?>) {
        val arr = JSONArray()
        for (i in 0 until SLOT_COUNT) {
            val item = slots.getOrNull(i)
            arr.put(item?.toJson() ?: JSONObject.NULL)
        }
        prefs.edit().putString(KEY_SLOTS, arr.toString()).apply()
    }

    fun setSlot(index: Int, item: QuickMenuItem?) {
        if (index !in 0 until SLOT_COUNT) return
        saveSlots(getSlots().toMutableList().also { it[index] = item })
    }

    /** 將 from 格移到 to 格：目標為空則移動，否則互換。 */
    fun moveOrSwap(from: Int, to: Int) {
        if (from == to || from !in 0 until SLOT_COUNT || to !in 0 until SLOT_COUNT) return
        val s = getSlots().toMutableList()
        val tmp = s[to]
        s[to] = s[from]
        s[from] = tmp
        saveSlots(s)
    }

    var lowSaturationIcons: Boolean
        get() = prefs.getBoolean(KEY_LOW_SAT, true)
        set(value) = prefs.edit().putBoolean(KEY_LOW_SAT, value).apply()

    var menuSizePercent: Int
        get() = prefs.getInt(KEY_SIZE, DEFAULT_SIZE).coerceIn(MIN_SIZE, MAX_SIZE)
        set(value) = prefs.edit().putInt(KEY_SIZE, value.coerceIn(MIN_SIZE, MAX_SIZE)).apply()

    /** 點外圍收起選單時是否執行自訂動作（預設關閉）。 */
    var outsideActionEnabled: Boolean
        get() = prefs.getBoolean(KEY_OUTSIDE_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_OUTSIDE_ENABLED, value).apply()

    /** 點外圍收起選單時要執行的動作（未選擇為 null）。 */
    var outsideAction: QuickMenuItem?
        get() = prefs.getString(KEY_OUTSIDE_ACTION, null)?.let { raw ->
            runCatching { QuickMenuItem.fromJson(JSONObject(raw)) }.getOrNull()
        }
        set(value) = prefs.edit().apply {
            if (value == null) remove(KEY_OUTSIDE_ACTION) else putString(KEY_OUTSIDE_ACTION, value.toJson().toString())
        }.apply()

    fun registerListener(l: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(l)

    fun unregisterListener(l: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(l)

    companion object {
        const val PREFS = "quickmenu"
        const val KEY_SLOTS = "slots_v2"
        const val KEY_ITEMS_LEGACY = "items"
        const val KEY_LOW_SAT = "low_saturation_icons"
        const val KEY_SIZE = "menu_size_percent"
        const val KEY_OUTSIDE_ENABLED = "outside_action_enabled"
        const val KEY_OUTSIDE_ACTION = "outside_action"
        const val SLOT_COUNT = 9
        const val MIN_SIZE = 65
        const val MAX_SIZE = 130
        const val DEFAULT_SIZE = 100

        fun defaultSlots(): List<QuickMenuItem?> = List(SLOT_COUNT) { i ->
            when (i) {
                6 -> QuickMenuItem.BuiltIn(BuiltInAction.NOTIFICATIONS)
                7 -> QuickMenuItem.BuiltIn(BuiltInAction.QUICK_SETTINGS)
                8 -> QuickMenuItem.BuiltIn(BuiltInAction.LOCK_SCREEN)
                else -> null
            }
        }

        /** 舊版清單由下往上放入：6,7,8,3,4,5,0,1,2。 */
        fun migrateLegacy(items: List<QuickMenuItem>): List<QuickMenuItem?> {
            val order = intArrayOf(6, 7, 8, 3, 4, 5, 0, 1, 2)
            val slots = arrayOfNulls<QuickMenuItem>(SLOT_COUNT)
            items.take(SLOT_COUNT).forEachIndexed { i, item -> slots[order[i]] = item }
            return slots.toList()
        }

        /**
         * 依內容決定左側要從第幾欄開始顯示：左側整欄都沒有項目就略過該欄（往右縮減）。
         * 只略過「連續的」左側空欄；中間空欄若左邊有內容仍保留。全部空白時維持 3 欄。
         */
        fun firstVisibleColumn(slots: List<QuickMenuItem?>): Int {
            for (col in 0..1) {
                if ((0..2).any { slots.getOrNull(it * 3 + col) != null }) return col
            }
            // 左、中欄皆空：右欄有東西 → 只顯示右欄；全部空白 → 維持 3 欄
            val rightHas = (0..2).any { slots.getOrNull(it * 3 + 2) != null }
            return if (rightHas) 2 else 0
        }

        /** 依左側略過的欄數計算顯示欄數（1～3）。 */
        fun visibleColumnCount(slots: List<QuickMenuItem?>): Int = 3 - firstVisibleColumn(slots)

        /** 依內容決定要顯示幾排：上排有東西 → 3 排；中排有東西 → 2 排；否則 1 排。回傳第一個要顯示的格子索引。 */
        fun firstVisibleSlot(slots: List<QuickMenuItem?>): Int = when {
            (0..2).any { slots.getOrNull(it) != null } -> 0
            (3..5).any { slots.getOrNull(it) != null } -> 3
            else -> 6
        }
    }
}
