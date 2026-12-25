package com.github.toober77.quickmenu.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.util.Log
import com.github.toober77.quickmenu.data.BuiltInAction
import com.github.toober77.quickmenu.data.QuickMenuItem

/** 執行選單項目：系統全域操作、媒體靜音、開啟 app、啟動 Intent 捷徑。 */
class ActionExecutor(private val service: AccessibilityService) {

    /** @return 是否成功送出動作 */
    fun execute(item: QuickMenuItem): Boolean = try {
        when (item) {
            is QuickMenuItem.BuiltIn -> when (item.action) {
                // 取消：選單在點選時已收起，這裡不做事（若被當成外圍動作呼叫也只是安全地不做事）
                BuiltInAction.CANCEL -> true
                BuiltInAction.MEDIA_MUTE -> toggleMediaMute()
                else -> item.action.isSupported && service.performGlobalAction(item.action.globalAction)
            }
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

    /** 切換媒體音量靜音，並顯示系統音量條讓使用者看到狀態。不需要任何權限。 */
    private fun toggleMediaMute(): Boolean = try {
        val audio = service.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audio == null) false else {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
            true
        }
    } catch (e: Exception) {
        // 例如勿擾模式或裝置限制造成的 SecurityException：不讓服務當掉
        false
    }

    private fun launch(intent: Intent): Boolean {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        service.startActivity(intent)
        return true
    }

    companion object { private const val TAG = "QuickMenu" }
}
