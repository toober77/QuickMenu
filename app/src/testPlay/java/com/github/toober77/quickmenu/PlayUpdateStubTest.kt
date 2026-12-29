package com.github.toober77.quickmenu

import android.app.AlertDialog
import android.content.pm.PackageManager
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.github.toober77.quickmenu.update.UpdateSectionController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** play 變體：設定頁不出現任何檢查更新 UI（也沒有空殼按鈕），manifest 不含更新權限與 FileProvider；「查看更新說明」兩個變體都有。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rTW")
class PlayUpdateStubTest {

    private fun texts(v: View, out: MutableList<String> = mutableListOf()): List<String> {
        if (v is TextView) out += v.text.toString()
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private fun findTag(v: View, tag: String): View? {
        if (v.tag == tag) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findTag(v.getChildAt(i), tag)?.let { return it }
        return null
    }

    @Test
    fun stubAddsNoViews() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().get()
        val parent = LinearLayout(activity)
        val c = UpdateSectionController(activity)
        c.attach(parent)
        c.onResume()
        c.onDestroy()
        assertEquals(0, parent.childCount)
    }

    @Test
    fun settingsScreenHasNoUpdateRow() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val texts = texts(activity.window.decorView)
        assertFalse(texts.any { it.contains("Check for updates") || it.contains("檢查更新") })
        assertFalse(texts.any { it.contains("Tap to check") || it.contains("點擊檢查") })
        assertEquals(null, findTag(activity.window.decorView, "update_row"))
        assertTrue(ShadowDialog.getShownDialogs().none { it.isShowing })
    }

    @Test
    fun releaseNotesRowWorksInPlayFlavor() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        assertTrue(texts(activity.window.decorView).contains("查看更新說明"))
        findTag(activity.window.decorView, "release_notes_row")!!.performClick()
        val d = ShadowDialog.getLatestDialog() as? AlertDialog
        assertNotNull(d)
        assertTrue(texts(d!!.window!!.decorView).any { it.contains("新增「查看更新說明」") })
    }

    @Test
    fun manifestHasNoUpdatePermissionsOrProvider() {
        val ctx = RuntimeEnvironment.getApplication()
        val pm = ctx.packageManager
        val info = pm.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_PROVIDERS or PackageManager.GET_RECEIVERS)
        val perms = info.requestedPermissions?.toList() ?: emptyList()
        assertFalse(perms.contains("android.permission.INTERNET"))
        assertFalse(perms.contains("android.permission.REQUEST_INSTALL_PACKAGES"))
        val providers = info.providers?.map { it.name } ?: emptyList()
        assertFalse(providers.any { it.contains("FileProvider") })
        assertTrue(info.receivers?.any { it.name.endsWith(".widget.LockWidgetProvider") } == true)
    }
}
