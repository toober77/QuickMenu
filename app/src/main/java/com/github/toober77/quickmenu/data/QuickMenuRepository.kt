package com.github.toober77.quickmenu.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

/** 以 SharedPreferences + org.json 儲存選單項目（順序即顯示順序）。 */
class QuickMenuRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getItems(): List<QuickMenuItem> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return defaultItems()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(QuickMenuItem::fromJson) }
        } catch (e: Exception) {
            defaultItems()
        }
    }

    fun saveItems(items: List<QuickMenuItem>) {
        val arr = JSONArray()
        items.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_ITEMS, arr.toString()).apply()
    }

    fun add(item: QuickMenuItem) = saveItems(getItems() + item)

    fun remove(id: String) = saveItems(getItems().filterNot { it.id == id })

    /** 將項目往上 (delta = -1) 或往下 (delta = +1) 移動。 */
    fun move(id: String, delta: Int) {
        val list = getItems().toMutableList()
        val from = list.indexOfFirst { it.id == id }
        val to = from + delta
        if (from < 0 || to !in list.indices) return
        val item = list.removeAt(from)
        list.add(to, item)
        saveItems(list)
    }

    fun containsBuiltIn(action: BuiltInAction) = getItems().any { it is QuickMenuItem.BuiltIn && it.action == action }
    fun containsApp(pkg: String) = getItems().any { it is QuickMenuItem.App && it.packageName == pkg }

    fun registerListener(l: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(l)

    fun unregisterListener(l: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(l)

    companion object {
        const val PREFS = "quickmenu"
        const val KEY_ITEMS = "items"

        fun defaultItems(): List<QuickMenuItem> = listOf(
            QuickMenuItem.BuiltIn(BuiltInAction.NOTIFICATIONS),
            QuickMenuItem.BuiltIn(BuiltInAction.QUICK_SETTINGS),
        )
    }
}
