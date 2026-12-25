package com.github.toober77.quickmenu.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * 以 SharedPreferences + org.json 儲存固定 16 格（4 排 × 4 欄）的選單配置與設定。
 * 格子索引 0..15：第 1 排 0..3；第 2 排 4..7；第 3 排 8..11；第 4 排（最底排）12..15。
 *
 * 舊版（v0.1.x）的 slots_v2 是固定 9 格（3×3）的 JSON 陣列，讀到時會自動把舊的 (row, col)
 * 移到 4×4 的右下角 (row + 1, col + 1)，並寫回新格式。
 */
class QuickMenuRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 回傳長度 16 的格子列表（空格為 null）。舊版 9 格或更舊的清單格式會自動遷移。 */
    fun getSlots(): List<QuickMenuItem?> {
        prefs.getString(KEY_SLOTS, null)?.let { raw ->
            return try {
                val arr = JSONArray(raw)
                val stored = List(arr.length()) { i -> if (!arr.isNull(i)) arr.optJSONObject(i)?.let(QuickMenuItem::fromJson) else null }
                if (arr.length() <= LEGACY_SLOT_COUNT) {
                    // 舊版 3×3：移到 4×4 右下角後寫回
                    val migrated = migrate3x3To4x4(stored)
                    saveSlots(migrated)
                    migrated
                } else {
                    List(SLOT_COUNT) { i -> stored.getOrNull(i) }
                }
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
        /** 排數與欄數。 */
        const val GRID = 4
        const val SLOT_COUNT = GRID * GRID
        /** 舊版 3×3 的格數。 */
        const val LEGACY_GRID = 3
        const val LEGACY_SLOT_COUNT = LEGACY_GRID * LEGACY_GRID
        const val MIN_SIZE = 65
        const val MAX_SIZE = 130
        const val DEFAULT_SIZE = 100

        /** 首次安裝：最底排右側三格為「下拉通知列、快速設定、鎖屏」（索引 13、14、15）。 */
        fun defaultSlots(): List<QuickMenuItem?> = List(SLOT_COUNT) { i ->
            when (i) {
                13 -> QuickMenuItem.BuiltIn(BuiltInAction.NOTIFICATIONS)
                14 -> QuickMenuItem.BuiltIn(BuiltInAction.QUICK_SETTINGS)
                15 -> QuickMenuItem.BuiltIn(BuiltInAction.LOCK_SCREEN)
                else -> null
            }
        }

        /**
         * 舊版 3×3（索引 = row * 3 + col）→ 4×4 右下角：舊 (row, col) 放到新 (row + 1, col + 1)。
         * 新的第 1 排與第 1 欄為空。
         */
        fun migrate3x3To4x4(old: List<QuickMenuItem?>): List<QuickMenuItem?> {
            val slots = arrayOfNulls<QuickMenuItem>(SLOT_COUNT)
            for (i in 0 until LEGACY_SLOT_COUNT) {
                val row = i / LEGACY_GRID
                val col = i % LEGACY_GRID
                slots[(row + 1) * GRID + (col + 1)] = old.getOrNull(i)
            }
            return slots.toList()
        }

        /** 最舊版清單由下往上放入 3×3：6,7,8,3,4,5,0,1,2，再移到 4×4 右下角。 */
        fun migrateLegacy(items: List<QuickMenuItem>): List<QuickMenuItem?> {
            val order = intArrayOf(6, 7, 8, 3, 4, 5, 0, 1, 2)
            val slots = arrayOfNulls<QuickMenuItem>(LEGACY_SLOT_COUNT)
            items.take(LEGACY_SLOT_COUNT).forEachIndexed { i, item -> slots[order[i]] = item }
            return migrate3x3To4x4(slots.toList())
        }

        /**
         * 依內容決定左側要從第幾欄開始顯示：左側整欄都沒有項目就略過該欄（往右縮減）。
         * 只略過「連續的」左側空欄；中間空欄若左邊有內容仍保留。全部空白時維持 3 欄。
         */
        fun firstVisibleColumn(slots: List<QuickMenuItem?>): Int {
            for (col in 0 until GRID - 1) {
                if ((0 until GRID).any { slots.getOrNull(it * GRID + col) != null }) return col
            }
            val lastHas = (0 until GRID).any { slots.getOrNull(it * GRID + GRID - 1) != null }
            return if (lastHas) GRID - 1 else GRID - LEGACY_GRID
        }

        /** 依左側略過的欄數計算顯示欄數（1～4）。 */
        fun visibleColumnCount(slots: List<QuickMenuItem?>): Int = GRID - firstVisibleColumn(slots)

        /** 第一個要顯示的排（上方連續空排省略）；全部空白時為最底排。 */
        fun firstVisibleRow(slots: List<QuickMenuItem?>): Int {
            for (row in 0 until GRID) {
                if ((0 until GRID).any { slots.getOrNull(row * GRID + it) != null }) return row
            }
            return GRID - 1
        }

        /** 依內容決定要顯示幾排。回傳第一個要顯示的格子索引。 */
        fun firstVisibleSlot(slots: List<QuickMenuItem?>): Int = firstVisibleRow(slots) * GRID
    }
}
