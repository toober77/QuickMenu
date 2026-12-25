package com.github.toober77.quickmenu.update

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection

/** 使用者取消下載。 */
class DownloadCancelledException : IOException("cancelled")

/** 把更新 APK 下載到 cacheDir/updates/。只在使用者點「下載並安裝」後執行。 */
object ApkDownloader {
    @Volatile private var activeConn: HttpURLConnection? = null
    @Volatile private var activeIn: java.io.InputStream? = null

    fun updatesDir(ctx: Context): File = File(ctx.cacheDir, "updates").apply { mkdirs() }

    /** 清掉 updates 資料夾裡的舊 APK 與半成品（保留 [keep]）。 */
    fun cleanStale(ctx: Context, keep: File? = null) {
        updatesDir(ctx).listFiles()?.forEach { f ->
            if (keep == null || f.absolutePath != keep.absolutePath) f.delete()
        }
    }

    /** 取消時關閉進行中的連線，讓讀取立刻中斷。 */
    fun cancelActive() {
        try { activeIn?.close() } catch (_: Throwable) {}
        try { activeConn?.disconnect() } catch (_: Throwable) {}
    }

    /**
     * 下載到 cacheDir/updates/<apkName>。先寫 .part，完成後改名；取消或失敗時刪掉半成品。
     * [onProgress] 參數為已下載位元組與總大小（未知時為 -1）。
     */
    fun download(
        ctx: Context,
        url: String,
        apkName: String,
        versionName: String,
        expectedSize: Long,
        isCancelled: () -> Boolean,
        onProgress: (Long, Long) -> Unit,
    ): File {
        val dir = updatesDir(ctx)
        cleanStale(ctx)
        val target = File(dir, apkName)
        val part = File(dir, "$apkName.part")
        var conn: HttpURLConnection? = null
        try {
            if (isCancelled()) throw DownloadCancelledException()
            val c = UpdateChecker.openFollowingRedirects(url, versionName)
            conn = c
            activeConn = c
            val headerLen = c.contentLengthLong
            val total = if (headerLen > 0) headerLen else expectedSize
            var read = 0L
            c.inputStream.also { activeIn = it }.use { inp ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    onProgress(0, total)
                    while (true) {
                        if (isCancelled()) throw DownloadCancelledException()
                        val n = inp.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        read += n
                        onProgress(read, total)
                    }
                }
            }
            if (isCancelled()) throw DownloadCancelledException()
            if (headerLen > 0 && read != headerLen) throw IOException("incomplete download")
            if (read <= 0) throw IOException("empty download")
            if (!part.renameTo(target)) throw IOException("rename failed")
            return target
        } catch (e: Throwable) {
            part.delete()
            if (isCancelled() && e !is DownloadCancelledException) throw DownloadCancelledException()
            throw e
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
            activeConn = null
            activeIn = null
        }
    }
}
