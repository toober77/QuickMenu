package com.github.toober77.quickmenu

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.github.toober77.quickmenu.update.UpdateSectionController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** play 變體：更新區塊是空實作，設定頁不出現任何檢查更新 UI，manifest 不含更新權限與 FileProvider。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayUpdateStubTest {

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
        val texts = mutableListOf<String>()
        fun walk(v: View) {
            if (v is TextView) texts += v.text.toString()
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(activity.window.decorView)
        assertFalse(texts.any { it.contains("Check for updates") || it.contains("檢查更新") })
    }

    @Test
    fun manifestHasNoUpdatePermissionsOrProvider() {
        val ctx = RuntimeEnvironment.getApplication()
        val pm = ctx.packageManager
        val info = pm.getPackageInfo(ctx.packageName, android.content.pm.PackageManager.GET_PERMISSIONS or android.content.pm.PackageManager.GET_PROVIDERS)
        val perms = info.requestedPermissions?.toList() ?: emptyList()
        assertFalse(perms.contains("android.permission.INTERNET"))
        assertFalse(perms.contains("android.permission.REQUEST_INSTALL_PACKAGES"))
        val providers = info.providers?.map { it.name } ?: emptyList()
        assertFalse(providers.any { it.contains("FileProvider") })
    }
}
