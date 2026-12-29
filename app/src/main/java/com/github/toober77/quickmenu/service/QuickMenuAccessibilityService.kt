package com.github.toober77.quickmenu.service

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.github.toober77.quickmenu.R
import com.github.toober77.quickmenu.data.QuickMenuRepository
import com.github.toober77.quickmenu.overlay.FloatingMenuController
import com.github.toober77.quickmenu.widget.LockWidgetProvider

/**
 * 接收右下角（或懸浮）無障礙功能按鈕的點擊，顯示懸浮捷徑選單。
 * 需要在 accessibility_service_config.xml 設定 android:accessibilityFlags="flagRequestAccessibilityButton"，
 * 並由使用者在系統設定把 QuickMenu 的捷徑指定為「無障礙功能按鈕」。
 */
class QuickMenuAccessibilityService : AccessibilityService() {

    private lateinit var repository: QuickMenuRepository
    private lateinit var menu: FloatingMenuController
    private lateinit var executor: ActionExecutor
    private val mainHandler = Handler(Looper.getMainLooper())

    private val buttonCallback = object : AccessibilityButtonController.AccessibilityButtonCallback() {
        override fun onClicked(controller: AccessibilityButtonController) {
            menu.toggle()
        }

        override fun onAvailabilityChanged(controller: AccessibilityButtonController, available: Boolean) {
            buttonAvailable = available
            if (!available) menu.hide()
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = QuickMenuRepository(this)
        executor = ActionExecutor(this)
        menu = FloatingMenuController(this, repository, { item ->
            // 等 overlay 移除後再執行動作，避免通知列 / 新畫面被 overlay 影響
            mainHandler.postDelayed({
                if (!executor.execute(item)) {
                    Toast.makeText(this, R.string.launch_failed, Toast.LENGTH_SHORT).show()
                }
            }, 80)
        }, {
            // 點外圍收起且沒點任何項目：若有開啟，執行自訂動作
            if (repository.outsideActionEnabled) {
                repository.outsideAction?.let { item ->
                    mainHandler.postDelayed({
                        if (!executor.execute(item)) {
                            Toast.makeText(this, R.string.launch_failed, Toast.LENGTH_SHORT).show()
                        }
                    }, 80)
                }
            }
        })
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        // 保險起見也在執行期要求按鈕（XML 已設定 flagRequestAccessibilityButton）
        serviceInfo = serviceInfo?.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_ACCESSIBILITY_BUTTON
        }
        accessibilityButtonController.registerAccessibilityButtonCallback(buttonCallback, mainHandler)
        buttonAvailable = runCatching { accessibilityButtonController.isAccessibilityButtonAvailable }.getOrDefault(false)
        instance = this
        LockWidgetProvider.refresh(this)
        Log.i(TAG, "connected, buttonAvailable=$buttonAvailable")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 不讀取畫面內容；保留給之後需要偵測畫面切換時關閉選單使用
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        if (::menu.isInitialized) menu.hide()
        runCatching { accessibilityButtonController.unregisterAccessibilityButtonCallback(buttonCallback) }
        if (instance === this) {
            instance = null
            LockWidgetProvider.refresh(this)
        }
        buttonAvailable = false
    }

    /** 從 app 內預覽懸浮選單。 */
    fun previewMenu() = menu.show()

    companion object {
        private const val TAG = "QuickMenu"

        @Volatile var instance: QuickMenuAccessibilityService? = null
            private set

        /** 無障礙功能按鈕目前是否指定給本服務。 */
        @Volatile var buttonAvailable: Boolean = false
            private set
    }
}
