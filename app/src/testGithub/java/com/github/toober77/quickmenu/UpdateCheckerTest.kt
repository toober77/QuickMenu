package com.github.toober77.quickmenu

import com.github.toober77.quickmenu.update.UpdateChecker
import com.github.toober77.quickmenu.update.UpdateRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateCheckerTest {

    // ---------- 版本比對 ----------

    @Test
    fun multiDigitSegmentsCompareNumerically() {
        assertTrue(UpdateChecker.compareVersions("0.1.9", "0.1.10") < 0)
        assertTrue(UpdateChecker.compareVersions("0.1.10", "0.1.9") > 0)
        assertTrue(UpdateChecker.isNewer("0.1.10", "0.1.9"))
        assertFalse(UpdateChecker.isNewer("0.1.9", "0.1.10"))
        assertTrue(UpdateChecker.compareVersions("0.9.0", "0.10.0") < 0)
        assertTrue(UpdateChecker.compareVersions("1.0.0", "0.99.99") > 0)
    }

    @Test
    fun leadingVIsIgnored() {
        assertEquals(0, UpdateChecker.compareVersions("v0.1.4", "0.1.4"))
        assertEquals(0, UpdateChecker.compareVersions("V0.1.4", "v0.1.4"))
        assertTrue(UpdateChecker.isNewer("v0.1.4", "0.1.3"))
        assertTrue(UpdateChecker.isNewer("v0.1.10", "v0.1.9"))
    }

    @Test
    fun equalAndOlderVersions() {
        assertEquals(0, UpdateChecker.compareVersions("0.1.4", "0.1.4"))
        assertEquals(0, UpdateChecker.compareVersions("0.1", "0.1.0"))
        assertFalse(UpdateChecker.isNewer("0.1.4", "0.1.4"))
        assertTrue(UpdateChecker.compareVersions("0.1.3", "0.1.4") < 0)
        assertFalse(UpdateChecker.isNewer("0.1.3", "0.1.4"))
    }

    @Test
    fun invalidVersionsNeverCountAsNewer() {
        assertNull(UpdateChecker.parseVersion(null))
        assertNull(UpdateChecker.parseVersion(""))
        assertNull(UpdateChecker.parseVersion("v"))
        assertNull(UpdateChecker.parseVersion("abc"))
        assertNull(UpdateChecker.parseVersion("0.1.x"))
        assertNull(UpdateChecker.parseVersion("0..1"))
        assertNull(UpdateChecker.parseVersion("-1.0"))
        assertEquals(0, UpdateChecker.compareVersions("abc", "0.1.4"))
        assertEquals(0, UpdateChecker.compareVersions("0.1.5", "???"))
        assertFalse(UpdateChecker.isNewer("latest", "0.1.4"))
        assertFalse(UpdateChecker.isNewer(null, "0.1.4"))
    }

    @Test
    fun suffixIsIgnored() {
        assertEquals(0, UpdateChecker.compareVersions("0.1.4-beta", "0.1.4"))
        assertTrue(UpdateChecker.isNewer("v0.2.0-rc1", "0.1.4"))
    }

    // ---------- JSON 解析 ----------

    private fun release(
        tag: String = "v0.1.5",
        draft: Boolean = false,
        prerelease: Boolean = false,
        assets: String = """[{"name":"QuickMenu-v0.1.5.apk","browser_download_url":"https://github.com/toober77/QuickMenu/releases/download/v0.1.5/QuickMenu-v0.1.5.apk","size":123456}]""",
        body: String = "- 更新說明",
    ) = """{"tag_name":"$tag","name":"$tag","draft":$draft,"prerelease":$prerelease,"body":"$body","assets":$assets}"""

    @Test
    fun parsesApkAsset() {
        val r = UpdateChecker.parseRelease(release())
        assertNotNull(r)
        r!!
        assertEquals("v0.1.5", r.tag)
        assertEquals("v0.1.5", r.display)
        assertEquals("- 更新說明", r.notes)
        assertEquals("QuickMenu-v0.1.5.apk", r.apkName)
        assertEquals("https://github.com/toober77/QuickMenu/releases/download/v0.1.5/QuickMenu-v0.1.5.apk", r.apkUrl)
        assertEquals(123456L, r.apkSize)
        assertTrue(UpdateChecker.isNewer(r.tag, "0.1.4"))
    }

    @Test
    fun skipsNonApkAssetsAndPrefersQuickMenuPrefix() {
        val assets = """[
          {"name":"notes.txt","browser_download_url":"https://example.com/notes.txt","size":10},
          {"name":"mapping.zip","browser_download_url":"https://example.com/mapping.zip","size":20},
          {"name":"other.apk","browser_download_url":"https://example.com/other.apk","size":30},
          {"name":"QuickMenu-v0.1.5.apk","browser_download_url":"https://example.com/QuickMenu-v0.1.5.apk","size":40}
        ]"""
        val r = UpdateChecker.parseRelease(release(assets = assets))!!
        assertEquals("QuickMenu-v0.1.5.apk", r.apkName)
        assertEquals(40L, r.apkSize)

        val onlyOther = """[{"name":"readme.md","browser_download_url":"https://example.com/readme.md","size":1},
          {"name":"app-release.APK","browser_download_url":"https://example.com/app-release.APK","size":2}]"""
        val r2 = UpdateChecker.parseRelease(release(assets = onlyOther))!!
        assertEquals("app-release.APK", r2.apkName)
    }

    @Test
    fun ignoresDraftAndPrerelease() {
        assertNull(UpdateChecker.parseRelease(release(draft = true)))
        assertNull(UpdateChecker.parseRelease(release(prerelease = true)))
    }

    @Test
    fun handlesMissingAssets() {
        val r = UpdateChecker.parseRelease(release(assets = "[]"))!!
        assertNull(r.apkName)
        assertNull(r.apkUrl)
        assertEquals(-1L, r.apkSize)

        val noAssetsField = UpdateChecker.parseRelease("""{"tag_name":"v0.1.5","draft":false,"prerelease":false}""")!!
        assertNull(noAssetsField.apkUrl)
        assertEquals("", noAssetsField.notes)

        val onlyNonApk = UpdateChecker.parseRelease(release(assets = """[{"name":"a.txt","browser_download_url":"https://example.com/a.txt","size":1}]"""))!!
        assertNull(onlyNonApk.apkUrl)
    }

    @Test
    fun rejectsMalformedJson() {
        assertNull(UpdateChecker.parseRelease("not json"))
        assertNull(UpdateChecker.parseRelease("{}"))
        assertNull(UpdateChecker.parseRelease("""{"message":"Not Found"}"""))
        assertNull(UpdateChecker.parseRelease("""{"tag_name":"nightly"}"""))
    }

    @Test
    fun safeApkNameAvoidsPathTraversal() {
        assertEquals("QuickMenu-v0.1.5.apk", UpdateChecker.safeApkName("QuickMenu-v0.1.5.apk", "v0.1.5"))
        assertEquals("evil.apk", UpdateChecker.safeApkName("../../evil.apk", "v0.1.5"))
        assertEquals("QuickMenu-v0.1.5.apk", UpdateChecker.safeApkName(null, "v0.1.5"))
        assertEquals("QuickMenu-v0.1.5.apk", UpdateChecker.safeApkName("x.txt", "v0.1.5"))
    }

    // ---------- 24 小時節流 ----------

    @Test
    fun autoCheckThrottleIs24Hours() {
        val day = UpdateChecker.DAY_MS
        val now = 1_800_000_000_000L
        assertEquals(24L * 60 * 60 * 1000, day)
        assertTrue(UpdateChecker.shouldAutoCheck(0L, now))
        assertFalse(UpdateChecker.shouldAutoCheck(now - 1000, now))
        assertFalse(UpdateChecker.shouldAutoCheck(now - day + 1, now))
        assertTrue(UpdateChecker.shouldAutoCheck(now - day, now))
        assertTrue(UpdateChecker.shouldAutoCheck(now - day - 1, now))
        // 時鐘倒退時允許再檢查
        assertTrue(UpdateChecker.shouldAutoCheck(now + day, now))
    }

    @Test
    fun lastCheckTimePersistsInPreferences() {
        val ctx = RuntimeEnvironment.getApplication()
        val repo = UpdateRepository(ctx)
        assertEquals(0L, repo.lastCheckMs)
        assertTrue(UpdateChecker.shouldAutoCheck(repo.lastCheckMs, 1_800_000_000_000L))
        repo.lastCheckMs = 1_800_000_000_000L
        val again = UpdateRepository(ctx)
        assertEquals(1_800_000_000_000L, again.lastCheckMs)
        assertFalse(UpdateChecker.shouldAutoCheck(again.lastCheckMs, 1_800_000_000_000L + 60 * 60 * 1000))
        assertTrue(UpdateChecker.shouldAutoCheck(again.lastCheckMs, 1_800_000_000_000L + UpdateChecker.DAY_MS))
    }

    @Test
    fun cachedReleaseRoundTrips() {
        val ctx = RuntimeEnvironment.getApplication()
        val repo = UpdateRepository(ctx)
        assertNull(repo.cachedRelease())
        val r = UpdateChecker.parseRelease(release())!!
        repo.cacheRelease(r)
        assertEquals(r, UpdateRepository(ctx).cachedRelease())
    }
}
