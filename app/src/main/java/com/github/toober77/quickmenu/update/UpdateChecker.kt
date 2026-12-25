package com.github.toober77.quickmenu.update

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** GitHub 最新 release 的資訊。 */
data class ReleaseInfo(
    val tag: String,
    val notes: String,
    val apkName: String?,
    val apkUrl: String?,
    val apkSize: Long,
) {
    /** 顯示用版本號，例如 v0.1.5。 */
    val display: String get() = "v" + UpdateChecker.stripV(tag)
}

/**
 * 檢查更新的純邏輯與網路存取：版本比對、解析 GitHub latest release、24 小時節流、下載 APK。
 * 只由設定頁（MainActivity）使用；無障礙服務與懸浮選單不會呼叫這裡。
 */
object UpdateChecker {
    const val LATEST_URL = "https://api.github.com/repos/toober77/QuickMenu/releases/latest"
    const val DAY_MS = 24L * 60 * 60 * 1000

    fun userAgent(versionName: String) = "QuickMenu/$versionName"

    fun stripV(s: String): String = s.trim().let { if (it.startsWith("v") || it.startsWith("V")) it.substring(1) else it }

    /**
     * 解析版本號為數字段；去掉前導 v/V，忽略 `-`／`+` 之後的後綴。
     * 無法解析（空白、非數字、負數）回傳 null。
     */
    fun parseVersion(s: String?): List<Int>? {
        if (s == null) return null
        val core = stripV(s).substringBefore('-').substringBefore('+').trim()
        if (core.isEmpty()) return null
        return core.split('.').map { part ->
            if (part.isEmpty() || !part.all { it in '0'..'9' }) return null
            part.toIntOrNull() ?: return null
        }
    }

    /**
     * 語意版本比較（依 . 拆段轉整數，缺少的段視為 0）：0.1.9 < 0.1.10。
     * 任一邊無法解析時回傳 0（不會誤判有新版）。
     */
    fun compareVersions(a: String?, b: String?): Int {
        val pa = parseVersion(a) ?: return 0
        val pb = parseVersion(b) ?: return 0
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return if (x > y) 1 else -1
        }
        return 0
    }

    /** [latest] 是否比 [current] 新。 */
    fun isNewer(latest: String?, current: String?): Boolean = compareVersions(latest, current) > 0

    /**
     * 解析 GitHub release JSON。
     * 格式不對、沒有 tag_name、tag 不是版本號、draft 或 prerelease 都回傳 null。
     * APK 從 assets 挑副檔名 .apk 的資產，優先檔名以 QuickMenu- 開頭者。
     */
    fun parseRelease(json: String): ReleaseInfo? {
        val o = try { JSONObject(json) } catch (_: Exception) { return null }
        if (o.optBoolean("draft", false) || o.optBoolean("prerelease", false)) return null
        val tag = o.optString("tag_name", "").trim().takeIf { it.isNotEmpty() } ?: return null
        if (parseVersion(tag) == null) return null
        val notes = if (o.isNull("body")) "" else o.optString("body", "").trim()

        data class Asset(val name: String, val url: String, val size: Long)
        val apks = ArrayList<Asset>()
        val assets = o.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name", "").trim()
                if (!name.endsWith(".apk", ignoreCase = true)) continue
                val url = a.optString("browser_download_url", "").trim()
                if (!url.startsWith("https://")) continue
                apks.add(Asset(name, url, a.optLong("size", -1L)))
            }
        }
        val apk = apks.firstOrNull { it.name.startsWith("QuickMenu-", ignoreCase = true) } ?: apks.firstOrNull()
        return ReleaseInfo(tag, notes, apk?.name, apk?.url, apk?.size ?: -1L)
    }

    /** 24 小時節流：從未檢查過、或距離上次 >= 24 小時（時鐘倒退也允許檢查）。 */
    fun shouldAutoCheck(lastCheckMs: Long, nowMs: Long): Boolean {
        if (lastCheckMs <= 0L) return true
        if (nowMs < lastCheckMs) return true
        return nowMs - lastCheckMs >= DAY_MS
    }

    /** 向 GitHub 查最新 release；失敗（含 draft/prerelease、格式錯誤）丟出例外，由呼叫端決定是否顯示。 */
    fun fetchLatest(versionName: String, url: String = LATEST_URL): ReleaseInfo {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.instanceFollowRedirects = true
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", userAgent(versionName))
            val code = c.responseCode
            if (code != 200) throw IOException("HTTP $code")
            val text = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return parseRelease(text) ?: throw IOException("no usable release")
        } finally {
            c.disconnect()
        }
    }

    /** 下載用：手動跟隨轉址（GitHub 資產會轉到另一個網域），最多 5 次。 */
    fun openFollowingRedirects(url: String, versionName: String): HttpURLConnection {
        var u = url
        var hops = 0
        while (true) {
            val conn = URL(u).openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", userAgent(versionName))
            val code = try { conn.responseCode } catch (e: Throwable) { conn.disconnect(); throw e }
            if (code in 300..399 && hops < 5) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrEmpty()) throw IOException("redirect without location")
                u = URL(URL(u), loc).toString()
                hops++
                continue
            }
            if (code != 200) {
                conn.disconnect()
                throw IOException("HTTP $code")
            }
            return conn
        }
    }

    /** 資產檔名只保留安全字元，避免路徑穿越。 */
    fun safeApkName(name: String?, tag: String): String {
        val cleaned = name?.substringAfterLast('/')?.substringAfterLast('\\')
            ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
            ?.takeIf { it.endsWith(".apk", ignoreCase = true) && it.length > 4 }
        return cleaned ?: ("QuickMenu-v" + stripV(tag).replace(Regex("[^A-Za-z0-9._-]"), "_") + ".apk")
    }
}
