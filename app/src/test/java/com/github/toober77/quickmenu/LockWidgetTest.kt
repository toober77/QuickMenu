package com.github.toober77.quickmenu

import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import com.github.toober77.quickmenu.service.QuickMenuAccessibilityService
import com.github.toober77.quickmenu.widget.LockWidgetProvider
import com.github.toober77.quickmenu.widget.LockWidgetSetupActivity
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAccessibilityService
import org.robolectric.shadows.ShadowAppWidgetManager
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "zh-rTW-w411dp-h891dp-xxhdpi", shadows = [LockWidgetTest.ConnectedAccessibilityShadow::class])
class LockWidgetTest {
    private lateinit var context: Application
    private lateinit var manager: AppWidgetManager
    private lateinit var widgets: ShadowAppWidgetManager
    private var controller: ServiceController<QuickMenuAccessibilityService>? = null
    private val provider = LockWidgetProvider()

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        manager = AppWidgetManager.getInstance(context)
        widgets = shadowOf(manager)
        setInstance(null)
    }

    @After
    fun tearDown() {
        if (QuickMenuAccessibilityService.instance != null) controller?.destroy()
        setInstance(null)
    }

    private fun setInstance(s: QuickMenuAccessibilityService?) {
        QuickMenuAccessibilityService::class.java.getDeclaredField("instance").apply {
            isAccessible = true
            set(null, s)
        }
    }

    private fun connect(): QuickMenuAccessibilityService {
        val c = Robolectric.buildService(QuickMenuAccessibilityService::class.java).create()
        controller = c
        val s = c.get()
        AccessibilityService::class.java.getDeclaredMethod("onServiceConnected").apply {
            isAccessible = true
            invoke(s)
        }
        assertSame(s, QuickMenuAccessibilityService.instance)
        return s
    }

    private fun actions(s: QuickMenuAccessibilityService): List<Int> =
        (shadowOf(s as AccessibilityService) as ShadowAccessibilityService).globalActionsPerformed

    private fun addWidget(): Int = widgets.createWidget(LockWidgetProvider::class.java, R.layout.widget_lock)

    private fun remote(id: Int): RemoteViews {
        val map = ShadowAppWidgetManager::class.java.getDeclaredField("widgetInfos").apply { isAccessible = true }
            .get(widgets) as Map<*, *>
        val info = map[id]!!
        val rv = info.javaClass.getDeclaredField("lastRemoteViews").apply { isAccessible = true }.get(info)
        assertNotNull("widget should have RemoteViews", rv)
        return rv as RemoteViews
    }

    private fun pending(id: Int): PendingIntent {
        val rv = remote(id)
        assertEquals(R.layout.widget_lock, rv.layoutId)
        val list = RemoteViews::class.java.getDeclaredField("mActions").apply { isAccessible = true }.get(rv) as List<*>
        val action = list.filterNotNull().single { it.javaClass.simpleName == "SetOnClickResponse" }
        val response = action.javaClass.getDeclaredField("mResponse").apply { isAccessible = true }.get(action)!!
        val pi = response.javaClass.getDeclaredField("mPendingIntent").apply { isAccessible = true }
            .get(response) as PendingIntent
        if (Build.VERSION.SDK_INT >= 31) assertTrue(shadowOf(pi).isImmutable)
        assertTrue(shadowOf(pi).flags and PendingIntent.FLAG_IMMUTABLE != 0)
        return pi
    }

    private fun clickView(id: Int): View =
        remote(id).apply(context, FrameLayout(context)).findViewById<View>(R.id.widget_root)

    private fun deliver(pi: PendingIntent) {
        val intent = shadowOf(pi).savedIntent
        assertEquals(ComponentName(context, LockWidgetProvider::class.java), intent.component)
        assertEquals(LockWidgetProvider.ACTION_LOCK, intent.action)
        provider.onReceive(context, intent)
    }

    @Test
    fun updateInstallsRemoteViewsAndClickAction() {
        connect()
        val a = addWidget()
        val b = addWidget()
        provider.onUpdate(context, manager, intArrayOf(a, b))
        for (id in listOf(a, b)) {
            val pi = pending(id)
            assertTrue(shadowOf(pi).isBroadcast)
            assertEquals(LockWidgetProvider.ACTION_LOCK, shadowOf(pi).savedIntent.action)
            assertTrue(clickView(id).hasOnClickListeners())
        }
        assertNull(shadowOf(context).nextStartedActivity)
    }

    @Test
    fun clickLocksScreenWithoutOpeningAnythingWhenServiceConnected() {
        val s = connect()
        val id = addWidget()
        provider.onUpdate(context, manager, intArrayOf(id))
        deliver(pending(id))
        assertEquals(listOf(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN), actions(s))
        assertNull(shadowOf(context).nextStartedActivity)
        assertEquals(0, ShadowToast.shownToastCount())
    }

    @Test
    fun actualWidgetClickSendsLockBroadcast() {
        val s = connect()
        val id = addWidget()
        provider.onUpdate(context, manager, intArrayOf(id))
        assertTrue(clickView(id).performClick())
        ShadowLooper.idleMainLooper()
        assertEquals(listOf(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN), actions(s))
        assertNull(shadowOf(context).nextStartedActivity)
    }

    @Test
    fun disabledServiceOpensAccessibilitySettingsDirectlyFromWidget() {
        val id = addWidget()
        provider.onUpdate(context, manager, intArrayOf(id))
        val pi = pending(id)
        assertTrue(shadowOf(pi).isActivity)
        val intent = shadowOf(pi).savedIntent
        assertEquals(ComponentName(context, LockWidgetSetupActivity::class.java), intent.component)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)

        val activity = Robolectric.buildActivity(LockWidgetSetupActivity::class.java, intent).create().get()
        val settings = shadowOf(activity).nextStartedActivity
        assertNotNull(settings)
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, settings.action)
        assertTrue(settings.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(activity.isFinishing)
        assertEquals(context.getString(R.string.widget_enable_accessibility), ShadowToast.getTextOfLatestToast())
        assertNull(QuickMenuAccessibilityService.instance)
    }

    @Test
    fun staleLockBroadcastGuidesToSettingsAndUpdatesWidget() {
        val s = connect()
        val id = addWidget()
        provider.onUpdate(context, manager, intArrayOf(id))
        val old = pending(id)
        setInstance(null)

        deliver(old)
        assertTrue(actions(s).isEmpty())
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, shadowOf(context).nextStartedActivity.action)
        assertTrue(shadowOf(pending(id)).isActivity)
    }

    @Test
    fun serviceLifecycleSwitchesExistingWidgetsAndReconnectRestoresLocking() {
        val id = addWidget()
        provider.onUpdate(context, manager, intArrayOf(id))
        assertTrue(shadowOf(pending(id)).isActivity)

        var s = connect()
        assertTrue(shadowOf(pending(id)).isBroadcast)
        s.onUnbind(Intent())
        assertNull(QuickMenuAccessibilityService.instance)
        assertTrue(shadowOf(pending(id)).isActivity)

        provider.onReceive(context, Intent(context, LockWidgetProvider::class.java)
            .setAction(LockWidgetProvider.ACTION_LOCK))
        assertTrue(actions(s).isEmpty())
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, shadowOf(context).nextStartedActivity.action)

        s = connect()
        assertTrue(shadowOf(pending(id)).isBroadcast)
        deliver(pending(id))
        assertEquals(listOf(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN), actions(s))

        controller!!.destroy()
        assertNull(QuickMenuAccessibilityService.instance)
        assertTrue(shadowOf(pending(id)).isActivity)
    }

    @Test
    fun staleSetupActivityLocksIfServiceHasReconnected() {
        val s = connect()
        val id = addWidget()
        val activity = Robolectric.buildActivity(LockWidgetSetupActivity::class.java).create().get()
        assertEquals(listOf(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN), actions(s))
        assertNull(shadowOf(activity).nextStartedActivity)
        assertTrue(activity.isFinishing)
        assertTrue(shadowOf(pending(id)).isBroadcast)
    }

    @Test
    fun systemUpdatesAndUnrelatedIntentsDoNotLock() {
        val s = connect()
        val id = addWidget()
        val update = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id))
        provider.onReceive(context, update)
        assertTrue(shadowOf(pending(id)).isBroadcast)
        provider.onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
        provider.onReceive(context, Intent("unrelated"))
        assertTrue(actions(s).isEmpty())
        assertNull(shadowOf(context).nextStartedActivity)
    }

    @Test
    fun manifestRegistersResizableWidgetInBothDistributions() {
        val pm = context.packageManager
        val component = ComponentName(context, LockWidgetProvider::class.java)
        val receivers = pm.queryBroadcastReceivers(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setPackage(context.packageName),
            PackageManager.GET_META_DATA
        )
        val receiver = receivers.map { it.activityInfo }.single { it.name == component.className }
        assertFalse(receiver.exported)
        assertEquals("鎖屏", receiver.loadLabel(pm).toString())
        assertEquals(R.xml.lock_widget_info, receiver.metaData.getInt(AppWidgetManager.META_DATA_APPWIDGET_PROVIDER))

        val setup = pm.getActivityInfo(ComponentName(context, LockWidgetSetupActivity::class.java), 0)
        assertFalse(setup.exported)

        val xml = context.resources.getXml(R.xml.lock_widget_info)
        while (xml.eventType != org.xmlpull.v1.XmlPullParser.START_TAG) xml.next()
        val attrs = android.util.Xml.asAttributeSet(xml)
        val a = context.obtainStyledAttributes(attrs, intArrayOf(
            android.R.attr.resizeMode, android.R.attr.updatePeriodMillis, android.R.attr.initialLayout
        ))
        try {
            assertEquals(AppWidgetProviderInfo.RESIZE_HORIZONTAL or AppWidgetProviderInfo.RESIZE_VERTICAL, a.getInt(0, -1))
            assertEquals(0, a.getInt(1, -1))
            assertEquals(R.layout.widget_lock, a.getResourceId(2, 0))
        } finally {
            a.recycle()
            xml.close()
        }

        val config = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        assertEquals("Lock screen", context.createConfigurationContext(config).getString(R.string.widget_label))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [35])
    fun rendersTransparentOutlineAndFixedSizePowerIcon() {
        val id = addWidget()
        provider.onUpdate(context, manager, intArrayOf(id))
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = Math.round(v * density)

        fun render(wDp: Int, hDp: Int): Bitmap {
            val root = remote(id).apply(context, FrameLayout(context)) as FrameLayout
            val w = dp(wDp)
            val h = dp(hDp)
            root.layoutParams = FrameLayout.LayoutParams(w, h)
            root.measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
            )
            root.layout(0, 0, w, h)
            val icon = root.getChildAt(0) as ImageView
            assertEquals(dp(32), icon.width)
            assertEquals(dp(32), icon.height)
            assertTrue(Math.abs((icon.left + icon.right) / 2f - w / 2f) <= 1f)
            assertTrue(Math.abs((icon.top + icon.bottom) / 2f - h / 2f) <= 1f)
            assertEquals("鎖屏", icon.contentDescription.toString())
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bmp))

            assertEquals(0, Color.alpha(bmp.getPixel(0, 0)))
            assertEquals(0, Color.alpha(bmp.getPixel(dp(12), dp(12))))
            var borderAlpha = 0
            for (y in 0 until dp(8)) borderAlpha = maxOf(borderAlpha, Color.alpha(bmp.getPixel(w / 2, y)))
            assertTrue("border alpha=$borderAlpha", borderAlpha in 1..0x4D)
            var iconAlpha = 0
            for (x in icon.left until icon.right) for (y in icon.top until icon.bottom) {
                iconAlpha = maxOf(iconAlpha, Color.alpha(bmp.getPixel(x, y)))
            }
            assertTrue("icon alpha=$iconAlpha", iconAlpha in 1..0xB3)
            return bmp
        }

        val small = render(72, 72)
        val wide = render(160, 72)
        val large = render(160, 144)

        val finalSheet = Bitmap.createBitmap(dp(456), dp(388), Bitmap.Config.ARGB_8888)
        val out = Canvas(finalSheet)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = dp(13).toFloat()
        }
        for (row in 0..1) {
            val top = dp(194 * row)
            val bg = Paint().apply { color = if (row == 0) 0xFF2A3140.toInt() else 0xFF8A8178.toInt() }
            out.drawRect(0f, top.toFloat(), finalSheet.width.toFloat(), (top + dp(194)).toFloat(), bg)
            out.drawBitmap(small, dp(16).toFloat(), (top + dp(61)).toFloat(), null)
            out.drawBitmap(wide, dp(104).toFloat(), (top + dp(61)).toFloat(), null)
            out.drawBitmap(large, dp(280).toFloat(), (top + dp(25)).toFloat(), null)
            out.drawText(context.getString(R.string.widget_label), dp(16).toFloat(), (top + dp(24)).toFloat(), text)
        }

        System.getenv("QM_WIDGET_SHOT")?.let { path ->
            val f = File(path)
            f.parentFile?.mkdirs()
            f.outputStream().use { finalSheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @org.robolectric.annotation.Implements(AccessibilityService::class)
    class ConnectedAccessibilityShadow : ShadowAccessibilityService() {
        @org.robolectric.annotation.Implementation
        protected fun getServiceInfo(): android.accessibilityservice.AccessibilityServiceInfo =
            android.accessibilityservice.AccessibilityServiceInfo()
    }
}
