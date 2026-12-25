package com.github.toober77.quickmenu.update

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import com.github.toober77.quickmenu.R
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 設定頁的「檢查更新」：靜默檢查（每天最多一次）、手動檢查、更新對話框、下載進度、安裝權限引導與喚起系統安裝。
 * 只由 MainActivity 建立；任何對話框都只在使用者主動點擊後出現。
 */
class UpdateUi(private val activity: Activity) {

    private val repo = UpdateRepository(activity)
    private val io = Executors.newSingleThreadExecutor()

    private lateinit var row: LinearLayout
    private lateinit var versionText: TextView
    private lateinit var statusText: TextView
    private lateinit var dot: View

    private var checking = false
    /** 最近一次手動檢查的結果；null 表示顯示預設狀態。 */
    private var manualResult: ManualResult? = null
    private enum class ManualResult { UP_TO_DATE, FAILED }

    private var progressDialog: AlertDialog? = null
    private var progressBar: ProgressBar? = null
    private var progressText: TextView? = null
    private var permissionDialog: AlertDialog? = null
    @Volatile private var downloadCancelled = false
    @Volatile private var downloading = false
    private var destroyed = false

    val currentVersion: String = try {
        activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: "?"
    } catch (_: Throwable) { "?" }

    private fun dp(v: Int) = (v * activity.resources.displayMetrics.density + 0.5f).toInt()

    /** 快取的 release 是否比目前版本新。 */
    fun availableUpdate(): ReleaseInfo? {
        val r = repo.cachedRelease() ?: return null
        return if (UpdateChecker.isNewer(r.tag, currentVersion)) r else null
    }

    // ---------------- 設定頁上的列 ----------------

    fun buildRow(): View {
        row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = activity.getDrawable(R.drawable.surface_card_bg)
            setPadding(dp(16), dp(8), dp(16), dp(8))
            isClickable = true
            minimumHeight = dp(56)
            setOnClickListener { onRowClick() }
        }
        val left = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        left.addView(TextView(activity).apply {
            text = activity.getString(R.string.update_check)
            textSize = 15f
            setTextColor(activity.getColor(R.color.text_primary))
        })
        versionText = TextView(activity).apply {
            text = activity.getString(R.string.update_current_version, "v$currentVersion")
            textSize = 12f
            setTextColor(activity.getColor(R.color.text_secondary))
        }
        left.addView(versionText)
        row.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        dot = View(activity).apply {
            background = activity.getDrawable(R.drawable.dot)
            backgroundTintList = ColorStateList.valueOf(activity.getColor(R.color.ok))
            visibility = View.GONE
        }
        row.addView(dot, LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(8) })
        statusText = TextView(activity).apply {
            textSize = 14f
            gravity = Gravity.END
            setTextColor(activity.getColor(R.color.text_secondary))
        }
        row.addView(statusText, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        refreshRow()
        return row
    }

    private fun refreshRow() {
        if (!::row.isInitialized) return
        val update = availableUpdate()
        dot.visibility = if (update != null && !checking) View.VISIBLE else View.GONE
        val (text, color) = when {
            checking -> R.string.update_checking to R.color.text_secondary
            update != null -> 0 to R.color.ok
            manualResult == ManualResult.UP_TO_DATE -> R.string.update_up_to_date to R.color.text_secondary
            manualResult == ManualResult.FAILED -> R.string.update_failed to R.color.warn
            else -> R.string.update_tap_to_check to R.color.text_secondary
        }
        statusText.text = if (text == 0 && update != null) activity.getString(R.string.update_available, update.display)
        else activity.getString(text)
        statusText.setTextColor(activity.getColor(color))
    }

    // ---------------- 靜默檢查 ----------------

    /** 開啟設定頁時呼叫：距上次檢查滿 24 小時才在背景查一次；失敗安靜略過，絕不跳視窗。 */
    fun autoCheckIfDue() {
        if (checking) return
        if (!UpdateChecker.shouldAutoCheck(repo.lastCheckMs, System.currentTimeMillis())) return
        checking = true
        refreshRow()
        io.execute {
            val r = try { UpdateChecker.fetchLatest(currentVersion) } catch (_: Throwable) { null }
            // 不論成功失敗都記錄時間，離線時不會每次開啟都重試
            repo.lastCheckMs = System.currentTimeMillis()
            if (r != null) repo.cacheRelease(r)
            activity.runOnUiThread {
                checking = false
                if (!destroyed) refreshRow()
            }
        }
    }

    // ---------------- 手動檢查 ----------------

    private fun onRowClick() {
        if (checking || downloading) return
        val update = availableUpdate()
        if (update != null) {
            showUpdateDialog(update)
            return
        }
        checking = true
        manualResult = null
        refreshRow()
        io.execute {
            val r = try { UpdateChecker.fetchLatest(currentVersion) } catch (_: Throwable) { null }
            if (r != null) {
                repo.cacheRelease(r)
                repo.lastCheckMs = System.currentTimeMillis()
            }
            activity.runOnUiThread {
                checking = false
                if (destroyed) return@runOnUiThread
                when {
                    r == null -> {
                        manualResult = ManualResult.FAILED
                        refreshRow()
                        showMessage(activity.getString(R.string.update_failed))
                    }
                    UpdateChecker.isNewer(r.tag, currentVersion) -> {
                        manualResult = null
                        refreshRow()
                        showUpdateDialog(r)
                    }
                    else -> {
                        manualResult = ManualResult.UP_TO_DATE
                        refreshRow()
                    }
                }
            }
        }
    }

    private fun darkDialog() = AlertDialog.Builder(activity, R.style.Theme_QuickMenu_Dialog)

    private fun showMessage(msg: String) {
        darkDialog()
            .setTitle(R.string.update_check)
            .setMessage(msg)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun showUpdateDialog(r: ReleaseInfo) {
        val notes = r.notes.ifBlank { activity.getString(R.string.update_no_notes) }
        val msg = activity.getString(R.string.update_versions, "v$currentVersion", r.display) + "\n\n" + notes
        val b = darkDialog()
            .setTitle(activity.getString(R.string.update_available, r.display))
            .setMessage(msg)
            .setNegativeButton(R.string.cancel, null)
        if (r.apkUrl != null) {
            b.setPositiveButton(R.string.update_download_install) { _, _ -> startUpdate(r) }
        }
        b.show()
    }

    // ---------------- 安裝權限 ----------------

    private fun canInstall(): Boolean = try { activity.packageManager.canRequestPackageInstalls() } catch (_: Throwable) { false }

    /** 使用者點「下載並安裝」：先確認允許安裝不明應用程式，未開啟就引導前往設定。 */
    private fun startUpdate(r: ReleaseInfo) {
        if (r.apkUrl == null) return
        if (canInstall()) {
            repo.pending = UpdateRepository.Pending.NONE
            startDownload(r)
        } else {
            repo.pending = UpdateRepository.Pending.DOWNLOAD
            showPermissionGuide()
        }
    }

    private fun showPermissionGuide() {
        permissionDialog?.dismiss()
        permissionDialog = darkDialog()
            .setTitle(R.string.update_perm_title)
            .setMessage(R.string.update_perm_msg)
            .setNegativeButton(R.string.cancel) { _, _ -> repo.pending = UpdateRepository.Pending.NONE }
            .setPositiveButton(R.string.update_perm_open) { _, _ ->
                try {
                    activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}")))
                } catch (_: Throwable) {
                    try { activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)) } catch (_: Throwable) {}
                }
            }
            .setOnCancelListener { repo.pending = UpdateRepository.Pending.NONE }
            .show()
    }

    /** 從設定頁返回時呼叫：若先前在等安裝權限且現在已開啟，接續下載或安裝。 */
    fun onResume() {
        refreshRow()
        when (repo.pending) {
            UpdateRepository.Pending.NONE -> {}
            UpdateRepository.Pending.DOWNLOAD -> {
                if (!canInstall()) return
                repo.pending = UpdateRepository.Pending.NONE
                permissionDialog?.dismiss(); permissionDialog = null
                val r = availableUpdate() ?: return
                if (!downloading) startDownload(r)
            }
            UpdateRepository.Pending.INSTALL -> {
                if (!canInstall()) return
                repo.pending = UpdateRepository.Pending.NONE
                permissionDialog?.dismiss(); permissionDialog = null
                repo.pendingApk()?.let { launchInstaller(it) }
            }
        }
    }

    // ---------------- 下載 ----------------

    private fun startDownload(r: ReleaseInfo) {
        val url = r.apkUrl ?: return
        if (downloading) return
        downloading = true
        downloadCancelled = false

        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(4), dp(24), dp(4))
        }
        progressBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            isIndeterminate = true
            progressTintList = ColorStateList.valueOf(activity.getColor(R.color.ok))
        }
        box.addView(progressBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(12)).apply { topMargin = dp(8) })
        progressText = TextView(activity).apply {
            textSize = 13f
            setTextColor(activity.getColor(R.color.text_secondary))
            setPadding(0, dp(8), 0, 0)
        }
        box.addView(progressText)
        progressDialog = darkDialog()
            .setTitle(activity.getString(R.string.update_downloading, r.display))
            .setView(box)
            .setCancelable(false)
            .setNegativeButton(R.string.cancel) { _, _ ->
                downloadCancelled = true
                ApkDownloader.cancelActive()
            }
            .show()

        val apkName = UpdateChecker.safeApkName(r.apkName, r.tag)
        io.execute {
            try {
                val f = ApkDownloader.download(activity, url, apkName, currentVersion, r.apkSize, { downloadCancelled }) { read, total ->
                    activity.runOnUiThread { if (!destroyed) updateProgress(read, total) }
                }
                activity.runOnUiThread {
                    downloading = false
                    progressDialog?.dismiss(); progressDialog = null
                    if (!destroyed) installOrAsk(f)
                }
            } catch (e: Throwable) {
                activity.runOnUiThread {
                    downloading = false
                    progressDialog?.dismiss(); progressDialog = null
                    if (!downloadCancelled && e !is DownloadCancelledException && !destroyed) {
                        Toast.makeText(activity, R.string.update_download_failed, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun mb(n: Long) = String.format(Locale.US, "%.1f", n / 1048576.0)

    private fun updateProgress(read: Long, total: Long) {
        val pb = progressBar ?: return
        if (total > 0) {
            pb.isIndeterminate = false
            pb.progress = ((read * 1000) / total).toInt().coerceIn(0, 1000)
            progressText?.text = activity.getString(R.string.update_progress, mb(read), mb(total), (read * 100 / total).toInt().coerceIn(0, 100))
        } else {
            pb.isIndeterminate = true
            progressText?.text = activity.getString(R.string.update_progress_unknown, mb(read))
        }
    }

    // ---------------- 安裝 ----------------

    private fun installOrAsk(f: File) {
        if (!f.isFile) return
        if (canInstall()) {
            launchInstaller(f)
        } else {
            repo.pending = UpdateRepository.Pending.INSTALL
            repo.pendingApkPath = f.absolutePath
            showPermissionGuide()
        }
    }

    private fun launchInstaller(f: File) {
        try {
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", f)
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(i)
        } catch (_: Throwable) {
            Toast.makeText(activity, R.string.update_install_failed, Toast.LENGTH_SHORT).show()
        }
    }

    fun onDestroy() {
        destroyed = true
        if (downloading) {
            downloadCancelled = true
            ApkDownloader.cancelActive()
        }
        progressDialog?.dismiss()
        permissionDialog?.dismiss()
        io.shutdown()
    }
}
