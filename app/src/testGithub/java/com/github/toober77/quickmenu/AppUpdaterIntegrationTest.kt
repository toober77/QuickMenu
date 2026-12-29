package com.github.toober77.quickmenu

import android.app.AlertDialog
import android.content.pm.PackageManager
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.github.toober77.appupdater.ReleaseNotes
import com.github.toober77.appupdater.UpdateSource
import com.github.toober77.appupdater.Updater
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

/** github 變體：檢查更新改由共用 lib AppUpdater 提供，設定頁保留「檢查更新」列與小紅點，並新增「查看更新說明」。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rTW")
class AppUpdaterIntegrationTest {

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
    fun updaterComesFromGithubModuleAndRepoIsConfigured() {
        val app = RuntimeEnvironment.getApplication()
        val u = Updater.get(app)
        assertEquals(UpdateSource.GITHUB, u.source)
        val ai = app.packageManager.getApplicationInfo(app.packageName, PackageManager.GET_META_DATA)
        assertEquals("toober77/QuickMenu", ai.metaData?.getString("com.github.toober77.appupdater.GITHUB_REPO"))
    }

    @Test
    fun manifestHasLibPermissionsProvidersAndWidget() {
        val app = RuntimeEnvironment.getApplication()
        val pm = app.packageManager
        val info = pm.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS or PackageManager.GET_PROVIDERS or PackageManager.GET_RECEIVERS)
        val perms = info.requestedPermissions?.toList() ?: emptyList()
        assertTrue(perms.contains("android.permission.INTERNET"))
        assertTrue(perms.contains("android.permission.REQUEST_INSTALL_PACKAGES"))
        assertFalse(perms.any { it.endsWith("DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION") })
        val providers = info.providers?.map { it.authority ?: "" } ?: emptyList()
        assertTrue(providers.any { it == app.packageName + ".appupdater.fileprovider" })
        assertFalse(providers.any { it == app.packageName + ".fileprovider" })
        assertTrue(info.receivers?.any { it.name.endsWith(".widget.LockWidgetProvider") } == true)
        assertEquals(7L, info.longVersionCode)
        assertEquals("0.1.6", info.versionName)
    }

    @Test
    fun settingsShowsUpdateRowAndReleaseNotesRow() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val decor = activity.window.decorView
        val t = texts(decor)
        assertTrue(t.contains("檢查更新"))
        assertTrue(t.contains("查看更新說明"))
        val dot = findTag(decor, UpdateSectionController.TAG_DOT)
        assertNotNull(dot)
        // 沒有快取的新版時，小紅點不顯示
        assertEquals(View.GONE, dot!!.visibility)
        // 開啟設定頁不會自動跳出任何視窗
        assertTrue(ShadowDialog.getShownDialogs().none { it.isShowing })
    }

    @Test
    fun tappingUpdateRowOpensUpdaterDialogOnlyOnClick() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val row = findTag(activity.window.decorView, UpdateSectionController.TAG_ROW)!!
        row.performClick()
        val d = ShadowDialog.getLatestDialog() as? AlertDialog
        assertNotNull(d)
        assertTrue(d!!.isShowing)
        assertTrue(texts(d.window!!.decorView).any { it.contains("應用程式更新") })
    }

    @Test
    fun tappingReleaseNotesRowShowsBundledNotes() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        findTag(activity.window.decorView, "release_notes_row")!!.performClick()
        val d = ShadowDialog.getLatestDialog() as? AlertDialog
        assertNotNull(d)
        val t = texts(d!!.window!!.decorView)
        assertTrue(t.any { it.contains("新增「查看更新說明」") })
        assertTrue(t.any { it.contains("檢查更新改用共用元件") })
    }

    @Test
    fun releaseNotesAreNotShownAutomaticallyFromLauncher() {
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        val activity = Robolectric.buildActivity(MainActivity::class.java, intent).setup().get()
        assertTrue(ShadowDialog.getShownDialogs().none { it.isShowing })
        assertNotNull(activity)
        // 確認 lib 的手動顯示 API 可用
        ReleaseNotes.show(activity, R.string.release_notes)
        assertTrue(ShadowDialog.getLatestDialog()?.isShowing == true)
    }

    @Test
    fun shortcutPathsDoNotReferenceUpdater() {
        // 無障礙服務、懸浮選單與小工具的程式不應呼叫更新
        val roots = listOf("service", "overlay", "widget")
        val base = java.io.File("src/main/java/com/github/toober77/quickmenu")
        for (r in roots) {
            java.io.File(base, r).walkTopDown().filter { it.isFile }.forEach { f ->
                val s = f.readText()
                assertFalse(f.path, s.contains("appupdater") || s.contains("Updater"))
            }
        }
    }
}
