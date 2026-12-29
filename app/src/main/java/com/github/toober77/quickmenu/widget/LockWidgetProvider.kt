package com.github.toober77.quickmenu.widget

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.RemoteViews
import android.widget.Toast
import com.github.toober77.quickmenu.R
import com.github.toober77.quickmenu.service.QuickMenuAccessibilityService

/**
 * 鎖屏桌面小工具。
 * - 無障礙服務在線：點擊只送 broadcast，直接鎖屏，不開任何 Activity。
 * - 無障礙服務不在線：由桌面直接開啟設定引導畫面，避免從 BroadcastReceiver 啟動 Activity 被系統阻擋。
 * 不檢查更新、不連網。
 */
class LockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = buildViews(context)
        for (id in ids) manager.updateAppWidget(id, views)
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        onUpdate(context, AppWidgetManager.getInstance(context), newWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_LOCK -> {
                val service = QuickMenuAccessibilityService.instance
                if (service != null) {
                    if (!service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)) {
                        Toast.makeText(context, R.string.launch_failed, Toast.LENGTH_SHORT).show()
                    }
                } else {
                    // 極少見：服務已停止但小工具尚未更新。先把小工具改成直接開啟引導畫面。
                    refresh(context)
                    guideToSettings(context)
                }
            }
            Intent.ACTION_MY_PACKAGE_REPLACED -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        const val ACTION_LOCK = "com.github.toober77.quickmenu.action.WIDGET_LOCK_SCREEN"
        private const val TAG = "QuickMenu"

        private fun buildViews(context: Context): RemoteViews {
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val pending = if (QuickMenuAccessibilityService.instance != null) {
                val intent = Intent(context, LockWidgetProvider::class.java).setAction(ACTION_LOCK)
                PendingIntent.getBroadcast(context, 0, intent, flags)
            } else {
                val intent = Intent(context, LockWidgetSetupActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                PendingIntent.getActivity(context, 0, intent, flags)
            }
            return RemoteViews(context.packageName, R.layout.widget_lock).apply {
                setOnClickPendingIntent(R.id.widget_root, pending)
            }
        }

        fun refresh(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(context, LockWidgetProvider::class.java))
                if (ids.isNotEmpty()) manager.updateAppWidget(ids, buildViews(context))
            } catch (e: RuntimeException) {
                // 小工具更新失敗不應影響無障礙服務本身
                Log.w(TAG, "failed to refresh lock widget", e)
            }
        }

        internal fun guideToSettings(context: Context) {
            Toast.makeText(context, R.string.widget_enable_accessibility, Toast.LENGTH_LONG).show()
            try {
                context.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "accessibility settings not found", e)
            }
        }
    }
}

/** 只在小工具判定無障礙服務未開啟時使用；正常鎖屏不會經過這裡。 */
class LockWidgetSetupActivity : Activity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val service = QuickMenuAccessibilityService.instance
        LockWidgetProvider.refresh(this)
        if (service != null) {
            // 服務已重新連線，但小工具仍是舊狀態：依目前狀態處理。
            if (savedInstanceState == null &&
                !service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            ) {
                Toast.makeText(this, R.string.launch_failed, Toast.LENGTH_SHORT).show()
            }
        } else if (savedInstanceState == null) {
            LockWidgetProvider.guideToSettings(this)
        }
        finish()
        overridePendingTransition(0, 0)
    }
}
