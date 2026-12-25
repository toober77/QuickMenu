package com.github.toober77.quickmenu

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.media.AudioManager
import com.github.toober77.quickmenu.data.BuiltInAction
import com.github.toober77.quickmenu.data.QuickMenuItem
import com.github.toober77.quickmenu.overlay.FloatingMenuController
import com.github.toober77.quickmenu.service.ActionExecutor
import com.github.toober77.quickmenu.service.QuickMenuAccessibilityService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAccessibilityService

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ActionExecutorTest {

    private fun service(): AccessibilityService =
        Robolectric.buildService(QuickMenuAccessibilityService::class.java).create().get()

    @Test
    fun cancelDoesNothingAndSucceeds() {
        val s = service()
        val shadow = shadowOf(s) as ShadowAccessibilityService
        assertTrue(ActionExecutor(s).execute(QuickMenuItem.BuiltIn(BuiltInAction.CANCEL)))
        assertTrue(shadow.globalActionsPerformed.isEmpty())
    }

    @Test
    @Config(shadows = [RecordingAudioManager::class])
    fun mediaMuteTogglesMusicStreamMuteWithUi() {
        RecordingAudioManager.calls.clear()
        val s = service()
        assertTrue(ActionExecutor(s).execute(QuickMenuItem.BuiltIn(BuiltInAction.MEDIA_MUTE)))
        // 切換 STREAM_MUSIC 靜音，並要求顯示系統音量條
        assertEquals(
            listOf(Triple(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)),
            RecordingAudioManager.calls,
        )
    }

    @Test
    @Config(shadows = [ThrowingAudioManager::class])
    fun mediaMuteFailureDoesNotCrash() {
        val s = service()
        assertFalse(ActionExecutor(s).execute(QuickMenuItem.BuiltIn(BuiltInAction.MEDIA_MUTE)))
    }

    @Test
    fun globalActionsStillWork() {
        val s = service()
        val shadow = shadowOf(s) as ShadowAccessibilityService
        assertTrue(ActionExecutor(s).execute(QuickMenuItem.BuiltIn(BuiltInAction.NOTIFICATIONS)))
        assertEquals(listOf(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS), shadow.globalActionsPerformed)
    }

    @Test
    fun tappingCancelClosesMenuWithoutOutsideAction() {
        val s = Robolectric.buildService(QuickMenuAccessibilityService::class.java).create().get()
        val repo = com.github.toober77.quickmenu.data.QuickMenuRepository(s)
        val slots = MutableList<QuickMenuItem?>(16) { null }
        slots[14] = QuickMenuItem.BuiltIn(BuiltInAction.CANCEL, id = "cancel")
        slots[15] = QuickMenuItem.BuiltIn(BuiltInAction.HOME, id = "home")
        repo.saveSlots(slots)
        repo.outsideActionEnabled = true
        repo.outsideAction = QuickMenuItem.BuiltIn(BuiltInAction.BACK)

        val selected = ArrayList<QuickMenuItem>()
        var outside = 0
        val menu = FloatingMenuController(s, repo, { selected += it }, { outside++ })
        menu.show()
        assertTrue(menu.isShowing)
        val cancelCell = findCell(menu, "取消") ?: findCell(menu, "Cancel")
        assertTrue("cancel cell not found", cancelCell != null)
        cancelCell!!.performClick()
        assertFalse(menu.isShowing)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(200, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertEquals(1, selected.size)
        assertTrue(selected[0].isCancel)
        assertEquals(0, outside)
        // 服務端收到取消：不執行任何全域動作
        val shadow = shadowOf(s as AccessibilityService) as ShadowAccessibilityService
        assertTrue(shadow.globalActionsPerformed.isEmpty())
    }

    @Test
    fun tappingOutsideStillTriggersOutsideAction() {
        val s = Robolectric.buildService(QuickMenuAccessibilityService::class.java).create().get()
        var outside = 0
        val menu = FloatingMenuController(s, com.github.toober77.quickmenu.data.QuickMenuRepository(s), { }, { outside++ })
        menu.show()
        val root = rootOf(menu) as android.view.ViewGroup
        root.performClick()
        assertFalse(menu.isShowing)
        assertEquals(1, outside)
    }

    private fun rootOf(menu: FloatingMenuController): android.view.View? {
        val f = FloatingMenuController::class.java.getDeclaredField("rootView")
        f.isAccessible = true
        return f.get(menu) as android.view.View?
    }

    private fun findCell(menu: FloatingMenuController, desc: String): android.view.View? {
        fun walk(v: android.view.View): android.view.View? {
            if (v.contentDescription?.toString() == desc && v.isClickable) return v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))?.let { return it }
            return null
        }
        return rootOf(menu)?.let { walk(it) }
    }

    @Implements(AudioManager::class)
    class RecordingAudioManager {
        @Implementation
        fun adjustStreamVolume(streamType: Int, direction: Int, flags: Int) {
            calls += Triple(streamType, direction, flags)
        }

        companion object {
            val calls = ArrayList<Triple<Int, Int, Int>>()
        }
    }

    @Implements(AudioManager::class)
    class ThrowingAudioManager {
        @Implementation
        fun adjustStreamVolume(streamType: Int, direction: Int, flags: Int) {
            throw SecurityException("not allowed")
        }
    }
}
