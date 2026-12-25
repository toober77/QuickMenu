package com.github.toober77.quickmenu

import android.content.Context
import com.github.toober77.quickmenu.data.BuiltInAction
import com.github.toober77.quickmenu.data.QuickMenuItem
import com.github.toober77.quickmenu.data.QuickMenuRepository
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryMigrationTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        prefs().edit().clear().commit()
    }

    private fun prefs() = context.getSharedPreferences(QuickMenuRepository.PREFS, Context.MODE_PRIVATE)

    private fun builtIn(a: BuiltInAction) = QuickMenuItem.BuiltIn(a, id = "id-" + a.key)

    private fun actionAt(slots: List<QuickMenuItem?>, i: Int): BuiltInAction? = (slots[i] as? QuickMenuItem.BuiltIn)?.action

    @Test
    fun freshInstallKeepsThreeDefaultsOnBottomRowRight() {
        val slots = QuickMenuRepository(context).getSlots()
        assertEquals(16, slots.size)
        assertEquals(BuiltInAction.NOTIFICATIONS, actionAt(slots, 13))
        assertEquals(BuiltInAction.QUICK_SETTINGS, actionAt(slots, 14))
        assertEquals(BuiltInAction.LOCK_SCREEN, actionAt(slots, 15))
        for (i in 0 until 16) if (i !in 13..15) assertNull("slot $i", slots[i])
    }

    @Test
    fun legacy3x3MovesToBottomRightOf4x4() {
        // 舊版 3×3：上排左 = 截圖、中排中 = app、下排右 = 鎖屏，其餘空
        val old = JSONArray()
        for (i in 0 until 9) old.put(JSONObject.NULL)
        old.put(0, builtIn(BuiltInAction.SCREENSHOT).toJson())
        old.put(4, QuickMenuItem.App("com.example.app", "Example", id = "app1").toJson())
        old.put(8, builtIn(BuiltInAction.LOCK_SCREEN).toJson())
        old.put(6, builtIn(BuiltInAction.HOME).toJson())
        prefs().edit().putString(QuickMenuRepository.KEY_SLOTS, old.toString()).commit()

        val repo = QuickMenuRepository(context)
        val slots = repo.getSlots()
        assertEquals(16, slots.size)
        // 舊 (0,0) -> 新 (1,1) = 5
        assertEquals(BuiltInAction.SCREENSHOT, actionAt(slots, 5))
        // 舊 (1,1) -> 新 (2,2) = 10
        assertEquals("com.example.app", (slots[10] as QuickMenuItem.App).packageName)
        // 舊 (2,2) -> 新 (3,3) = 15
        assertEquals(BuiltInAction.LOCK_SCREEN, actionAt(slots, 15))
        // 舊 (2,0) -> 新 (3,1) = 13
        assertEquals(BuiltInAction.HOME, actionAt(slots, 13))
        val filled = setOf(5, 10, 15, 13)
        for (i in 0 until 16) if (i !in filled) assertNull("slot $i should stay empty", slots[i])
        // 第一排與第一欄皆空
        for (c in 0 until 4) assertNull(slots[c])
        for (r in 0 until 4) assertNull(slots[r * 4])

        // 已寫回 16 格格式，再讀一次不會再位移
        val stored = JSONArray(prefs().getString(QuickMenuRepository.KEY_SLOTS, null))
        assertEquals(16, stored.length())
        val again = QuickMenuRepository(context).getSlots()
        assertEquals(BuiltInAction.SCREENSHOT, actionAt(again, 5))
        assertEquals(BuiltInAction.LOCK_SCREEN, actionAt(again, 15))
    }

    @Test
    fun legacy3x3DefaultLayoutKeepsSameLook() {
        val old = JSONArray()
        for (i in 0 until 9) old.put(JSONObject.NULL)
        old.put(6, builtIn(BuiltInAction.NOTIFICATIONS).toJson())
        old.put(7, builtIn(BuiltInAction.QUICK_SETTINGS).toJson())
        old.put(8, builtIn(BuiltInAction.LOCK_SCREEN).toJson())
        prefs().edit().putString(QuickMenuRepository.KEY_SLOTS, old.toString()).commit()
        val slots = QuickMenuRepository(context).getSlots()
        assertEquals(QuickMenuRepository.defaultSlots().map { (it as? QuickMenuItem.BuiltIn)?.action }, slots.map { (it as? QuickMenuItem.BuiltIn)?.action })
    }

    @Test
    fun legacy3x3FullGridMapsEveryCell() {
        val old = JSONArray()
        val actions = BuiltInAction.entries.filter { it != BuiltInAction.CANCEL }
        for (i in 0 until 9) old.put(builtIn(actions[i % actions.size]).toJson().put("id", "old$i"))
        prefs().edit().putString(QuickMenuRepository.KEY_SLOTS, old.toString()).commit()
        val slots = QuickMenuRepository(context).getSlots()
        for (i in 0 until 9) {
            val r = i / 3; val c = i % 3
            assertEquals("old $i", "old$i", slots[(r + 1) * 4 + (c + 1)]?.id)
        }
        assertEquals(9, slots.count { it != null })
    }

    @Test
    fun new4x4DataIsNotMigratedAgain() {
        val repo = QuickMenuRepository(context)
        val slots = MutableList<QuickMenuItem?>(16) { null }
        slots[0] = builtIn(BuiltInAction.BACK)
        slots[3] = builtIn(BuiltInAction.CANCEL)
        repo.saveSlots(slots)
        val read = repo.getSlots()
        assertEquals(BuiltInAction.BACK, actionAt(read, 0))
        assertEquals(BuiltInAction.CANCEL, actionAt(read, 3))
        assertEquals(2, read.count { it != null })
    }

    @Test
    fun oldestListFormatMigratesToBottomRight() {
        val arr = JSONArray()
        arr.put(builtIn(BuiltInAction.NOTIFICATIONS).toJson())
        arr.put(builtIn(BuiltInAction.HOME).toJson())
        prefs().edit().putString(QuickMenuRepository.KEY_ITEMS_LEGACY, arr.toString()).commit()
        val slots = QuickMenuRepository(context).getSlots()
        // 舊清單第 1 個放 3×3 的 6（下排左）→ 4×4 的 13；第 2 個放 3×3 的 7 → 14
        assertEquals(BuiltInAction.NOTIFICATIONS, actionAt(slots, 13))
        assertEquals(BuiltInAction.HOME, actionAt(slots, 14))
        assertFalse(prefs().contains(QuickMenuRepository.KEY_ITEMS_LEGACY))
        assertTrue(JSONArray(prefs().getString(QuickMenuRepository.KEY_SLOTS, null)).length() == 16)
    }

    @Test
    fun visibleBoundsOn4x4() {
        val slots = MutableList<QuickMenuItem?>(16) { null }
        assertEquals(1, QuickMenuRepository.firstVisibleColumn(slots)) // 全空：維持 3 欄
        assertEquals(3, QuickMenuRepository.firstVisibleRow(slots))
        slots[15] = builtIn(BuiltInAction.HOME)
        assertEquals(3, QuickMenuRepository.firstVisibleColumn(slots))
        slots[13] = builtIn(BuiltInAction.HOME)
        assertEquals(1, QuickMenuRepository.firstVisibleColumn(slots))
        slots[12] = builtIn(BuiltInAction.HOME)
        assertEquals(0, QuickMenuRepository.firstVisibleColumn(slots))
        slots[0] = builtIn(BuiltInAction.HOME)
        assertEquals(0, QuickMenuRepository.firstVisibleRow(slots))
    }
}
