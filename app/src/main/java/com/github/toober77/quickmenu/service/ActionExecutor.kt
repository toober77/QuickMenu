package com.github.toober77.quickmenu.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import com.github.toober77.quickmenu.data.QuickMenuItem

/** 執行選單項目：系統全域操作、開啟 app、啟動 Intent 捷徑。 */
class ActionExecutor(private val service: AccessibilityService) {

    /** @return 是否成功送出動作 */
    fun execute(item: QuickMenuItem): Boolean = try {
        when (item) {
            is QuickMenuItem.BuiltIn ->
                item.action.isSupported && service.performGlobalAction(item.action.globalAction)
            is QuickMenuItem.App -> {
                val intent = service.packageManager.getLaunchIntentForPackage(item.packageName)
                if (intent == null) false else launch(intent)
            }
            is QuickMenuItem.IntentShortcut ->
                launch(Intent.parseUri(item.intentUri, Intent.URI_INTENT_SCHEME))
        }
    } catch (e: Exception) {
        Log.w(TAG, "execute failed for ${item.id}", e)
        false
    }

    private fun launch(intent: Intent): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        service.startActivity(intent)
        return true
    }

    companion object { private const val TAG = "QuickMenu" }
}
