package com.github.toober77.quickmenu

import com.github.toober77.quickmenu.data.BuiltInAction
import com.github.toober77.quickmenu.data.GeneralIcon
import com.github.toober77.quickmenu.data.QuickMenuItem
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ItemSerializationTest {

    @Test
    fun cancelAndMediaMuteRoundTrip() {
        for (a in listOf(BuiltInAction.CANCEL, BuiltInAction.MEDIA_MUTE)) {
            val item = QuickMenuItem.BuiltIn(a)
            val back = QuickMenuItem.fromJson(JSONObject(item.toJson().toString()))
            assertTrue(back is QuickMenuItem.BuiltIn)
            assertEquals(a, (back as QuickMenuItem.BuiltIn).action)
            assertEquals(a, BuiltInAction.fromKey(a.key))
        }
        assertEquals("cancel", BuiltInAction.CANCEL.key)
        assertEquals("media_mute", BuiltInAction.MEDIA_MUTE.key)
        assertTrue(QuickMenuItem.BuiltIn(BuiltInAction.CANCEL).isCancel)
        assertFalse(QuickMenuItem.BuiltIn(BuiltInAction.MEDIA_MUTE).isCancel)
        assertFalse(BuiltInAction.CANCEL.usableAsOutsideAction)
        assertTrue(BuiltInAction.MEDIA_MUTE.usableAsOutsideAction)
    }

    @Test
    fun oldJsonWithoutIconFieldsDefaultsToShownDefaultIcon() {
        val olds = listOf(
            """{"id":"a","type":"builtin","action":"notifications","label":"notifications","showLabel":true}""",
            """{"id":"b","type":"app","package":"com.example","label":"Example","customLabel":"Ex","showLabel":false}""",
            """{"id":"c","type":"intent","intentUri":"intent:#Intent;end","label":"Short"}""",
        )
        for (raw in olds) {
            val item = QuickMenuItem.fromJson(JSONObject(raw))!!
            assertTrue(raw, item.showIcon)
            assertNull(raw, item.customIconId)
        }
        val app = QuickMenuItem.fromJson(JSONObject(olds[1]))!!
        assertEquals("Ex", app.customLabel)
        assertFalse(app.showLabel)
    }

    @Test
    fun iconFieldsRoundTripForAllTypes() {
        val items = listOf<QuickMenuItem>(
            QuickMenuItem.BuiltIn(BuiltInAction.HOME, showIcon = false, customIconId = "star"),
            QuickMenuItem.App("com.example", "Example", showIcon = true, customIconId = "heart"),
            QuickMenuItem.IntentShortcut("intent:#Intent;end", "Short", showIcon = false, customIconId = "cart"),
        )
        for (item in items) {
            val back = QuickMenuItem.fromJson(JSONObject(item.toJson().toString()))!!
            assertEquals(item.showIcon, back.showIcon)
            assertEquals(item.customIconId, back.customIconId)
            assertEquals(item.id, back.id)
        }
    }

    @Test
    fun nullCustomIconIsNotWrittenAndEmptyReadsAsNull() {
        val json = QuickMenuItem.App("com.example", "Example").toJson()
        assertFalse(json.has("customIconId"))
        assertTrue(json.getBoolean("showIcon"))
        val empty = QuickMenuItem.fromJson(JSONObject("""{"type":"app","package":"p","label":"p","customIconId":""}"""))!!
        assertNull(empty.customIconId)
        val nul = QuickMenuItem.fromJson(JSONObject("""{"type":"app","package":"p","label":"p","customIconId":null}"""))!!
        assertNull(nul.customIconId)
    }

    @Test
    fun replacingItemResetsIconSettings() {
        // 更換項目時 MainActivity 以新物件放入格子（與重設自訂名稱相同），新物件使用預設圖示設定
        val replaced: List<QuickMenuItem> = listOf(
            QuickMenuItem.BuiltIn(BuiltInAction.MEDIA_MUTE),
            QuickMenuItem.App("com.other", "Other"),
            QuickMenuItem.IntentShortcut("intent:#Intent;end", "S"),
        )
        for (item in replaced) {
            assertTrue(item.showIcon)
            assertNull(item.customIconId)
            assertNull(item.customLabel)
        }
        // 只改名稱時保留圖示設定
        val edited = QuickMenuItem.App("com.example", "Example", showIcon = false, customIconId = "bolt").withLabel("X", true)
        assertFalse(edited.showIcon)
        assertEquals("bolt", edited.customIconId)
    }

    @Test
    fun generalIconLibraryHas24DistinctIcons() {
        assertEquals(24, GeneralIcon.entries.size)
        assertEquals(24, GeneralIcon.entries.map { it.id }.toSet().size)
        assertEquals(24, GeneralIcon.entries.map { it.iconRes }.toSet().size)
        assertNull(GeneralIcon.fromId(null))
        assertNull(GeneralIcon.fromId("does_not_exist"))
        assertEquals(GeneralIcon.STAR, GeneralIcon.fromId("star"))
    }
}
