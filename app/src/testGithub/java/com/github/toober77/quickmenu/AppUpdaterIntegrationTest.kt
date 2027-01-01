package com.github.toober77.quickmenu

import android.app.AlertDialog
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

/** github 變體：設定頁最下方為 AppUpdater 的「應用程式更新」（AboutUpdateView），沒有 app 自己的更新列或「查看更新說明」。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rTW")
class AppUpdaterIntegrationTest {

    private fun texts(v: View, out: MutableList<String> = mutableListOf()): List<String> {
        if (v is TextView) out += v.text.toString()
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    private fun findAbout(v: View): AboutUpdateView? {
        if (v is AboutUpdateView) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findAbout(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun findText(v: View, text: String): View? {
        if (v is TextView && v.text.toString() == text) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) findText(v.getChildAt(i), text)?.let { return it }
        return null
    }

    /** 從文字往上找可點擊的列。 */
    private fun clickableAncestor(v: View): View {
        var cur: View? = v
        while (cur != null && !cur.isClickable) cur = cur.parent as? View
        return cur!!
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
        assertEquals(9L, info.longVersionCode)
        assertEquals("0.1.8", info.versionName)
    }

    @Test
    fun settingsEndsWithAboutUpdateSection() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val decor = activity.window.decorView
        val about = findAbout(decor)
        assertNotNull(about)
        // 「應用程式更新」是設定頁內容的最後一個區塊
        val parent = about!!.parent as ViewGroup
        assertEquals(parent.childCount - 1, parent.indexOfChild(about))
        val t = texts(decor)
        assertEquals(listOf("應用程式更新", "目前 v0.1.8"), texts(about))
        assertEquals(1, t.count { it == "應用程式更新" })
        assertFalse(t.contains("關於與更新"))
        assertFalse(t.contains("GitHub 頁面"))
        assertFalse(t.contains("GitHub"))
        assertFalse(t.contains("查看更新說明"))
        assertFalse(t.contains("點擊檢查"))
        // 開啟設定頁不會自動跳出任何視窗
        assertTrue(ShadowDialog.getShownDialogs().none { it.isShowing })
    }

    @Test
    fun tappingCheckUpdateOpensDialogShowingCurrentNotes() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        clickableAncestor(findText(activity.window.decorView, "應用程式更新")!!).performClick()
        val d = ShadowDialog.getLatestDialog() as? AlertDialog
        assertNotNull(d)
        assertTrue(d!!.isShowing)
        val t = texts(d.window!!.decorView)
        assertTrue(t.any { it.contains("應用程式更新") })
        // 本版更新內容已由 AboutUpdateView 登記，更新視窗直接顯示
        assertTrue(t.toString(), t.any { it.contains("本版更新內容") })
        assertTrue(t.toString(), t.any { it.contains("媒體靜音改為直接把媒體音量調到 0") })
        assertTrue(t.toString(), t.any { it.contains("設定頁的更新入口簡化為") })
        assertTrue(t.toString(), t.contains("GitHub"))
    }

    @Test
    fun releaseNotesAreNotShownAutomaticallyFromLauncher() {
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        val activity = Robolectric.buildActivity(MainActivity::class.java, intent).setup().get()
        assertTrue(ShadowDialog.getShownDialogs().none { it.isShowing })
        assertNotNull(activity)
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
        val main = java.io.File("src/main/java/com/github/toober77/quickmenu/MainActivity.kt").readText()
        assertFalse(main.contains("showIfLaunchedFromLauncher("))
    }
}
