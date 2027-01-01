package com.github.toober77.quickmenu

import android.content.pm.PackageManager
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.github.toober77.appupdater.AboutUpdateView
import com.github.toober77.appupdater.UpdateSource
import com.github.toober77.appupdater.Updater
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

/** play 變體：設定頁最下方同樣放 lib 的「應用程式更新」，但沒有「GitHub 頁面」列；manifest 不含更新權限與 FileProvider。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rTW")
class PlayUpdateStubTest {

    /** 只收集畫面上看得到的文字（隱藏的列不算）。 */
    private fun texts(v: View, out: MutableList<String> = mutableListOf()): List<String> {
        if (v.visibility != View.VISIBLE) return out
        if (v is TextView) out += v.text.toString()
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private fun findAbout(v: View): AboutUpdateView? {
        if (v is AboutUpdateView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findAbout(v.getChildAt(i))?.let { return it }
        return null
    }

    @Test
    fun updaterComesFromPlayModule() {
        assertEquals(UpdateSource.PLAY, Updater.get(RuntimeEnvironment.getApplication()).source)
    }

    @Test
    fun settingsShowsAboutUpdateWithoutGithubRow() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val decor = activity.window.decorView
        assertNotNull(findAbout(decor))
        val t = texts(decor)
        assertEquals(listOf("應用程式更新", "目前 v0.1.8"), texts(findAbout(decor)!!))
        assertEquals(1, t.count { it == "應用程式更新" })
        assertFalse(t.contains("關於與更新"))
        assertFalse(t.contains("GitHub 頁面"))
        assertFalse(t.contains("查看更新說明"))
        assertTrue(ShadowDialog.getShownDialogs().none { it.isShowing })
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
