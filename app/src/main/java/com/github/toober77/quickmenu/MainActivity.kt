package com.github.toober77.quickmenu

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.BaseAdapter
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.github.toober77.quickmenu.data.BuiltInAction
import com.github.toober77.quickmenu.data.InstalledApp
import com.github.toober77.quickmenu.data.InstalledApps
import com.github.toober77.quickmenu.data.QuickMenuItem
import com.github.toober77.quickmenu.data.QuickMenuRepository
import com.github.toober77.quickmenu.service.QuickMenuAccessibilityService

/**
 * 設定頁（骨架 UI，之後依選定的 UI 設計替換畫面，資料與邏輯都在 repository）。
 * - 顯示無障礙服務狀態，並引導到系統無障礙設定
 * - 顯示、加入、移除、排序選單項目（系統操作、已安裝 app、app 捷徑）
 */
class MainActivity : Activity() {

    private lateinit var repository: QuickMenuRepository
    private lateinit var statusText: TextView
    private lateinit var buttonStatusText: TextView
    private lateinit var itemsContainer: LinearLayout
    private var pendingShortcutLabel: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = QuickMenuRepository(this)
        setContentView(buildContent())
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        if (requestCode == REQ_CREATE_SHORTCUT) {
            @Suppress("DEPRECATION")
            val shortcut = data.getParcelableExtra<Intent>(Intent.EXTRA_SHORTCUT_INTENT)
            if (shortcut == null) {
                Toast.makeText(this, R.string.shortcut_failed, Toast.LENGTH_SHORT).show()
                return
            }
            @Suppress("DEPRECATION")
            val name = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME)
                ?: pendingShortcutLabel
                ?: shortcut.component?.let { InstalledApps.label(this, it.packageName) }
                ?: getString(R.string.type_shortcut)
            repository.add(QuickMenuItem.IntentShortcut(shortcut.toUri(Intent.URI_INTENT_SCHEME), name))
            refresh()
        }
    }

    // ---------- UI ----------

    private fun buildContent(): View {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        content.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
        })

        // 狀態卡片
        val status = card()
        status.addView(TextView(this).apply { text = getString(R.string.status_title); textSize = 14f })
        statusText = TextView(this).apply { textSize = 20f; setTypeface(typeface, Typeface.BOLD) }
        status.addView(statusText)
        buttonStatusText = TextView(this).apply { textSize = 14f }
        status.addView(buttonStatusText)
        status.addView(TextView(this).apply {
            text = getString(R.string.setup_hint)
            textSize = 13f
            setPadding(0, dp(8), 0, dp(8))
        })
        status.addView(Button(this).apply {
            text = getString(R.string.open_accessibility_settings)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        content.addView(status, matchWrap(topMargin = dp(12)))

        // 項目清單
        content.addView(TextView(this).apply {
            text = getString(R.string.items_title)
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(20), 0, dp(8))
        })
        itemsContainer = card()
        content.addView(itemsContainer, matchWrap())

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        buttons.addView(Button(this).apply { text = getString(R.string.add_built_in); setOnClickListener { showAddBuiltInDialog() } })
        buttons.addView(Button(this).apply { text = getString(R.string.add_app); setOnClickListener { showAddAppDialog() } })
        buttons.addView(Button(this).apply { text = getString(R.string.add_shortcut); setOnClickListener { pickShortcutApp() } })
        buttons.addView(Button(this).apply {
            text = getString(R.string.preview_menu)
            setOnClickListener {
                val svc = QuickMenuAccessibilityService.instance
                if (svc == null) Toast.makeText(this@MainActivity, R.string.preview_unavailable, Toast.LENGTH_SHORT).show()
                else { moveTaskToBack(true); window.decorView.postDelayed({ svc.previewMenu() }, 400) }
            }
        })
        content.addView(buttons, matchWrap(topMargin = dp(12)))

        return ScrollView(this).apply {
            addView(content)
            setOnApplyWindowInsetsListener { v, insets ->
                val bars = sysBarInsets(insets)
                v.setPadding(bars[0], bars[1], bars[2], bars[3])
                insets
            }
        }
    }

    private fun refresh() {
        val enabled = isServiceEnabled()
        statusText.text = getString(if (enabled) R.string.status_enabled else R.string.status_disabled)
        statusText.setTextColor(getColor(if (enabled) R.color.ok else R.color.warn))
        val svc = QuickMenuAccessibilityService.instance
        if (enabled && svc != null) {
            val available = QuickMenuAccessibilityService.buttonAvailable
            buttonStatusText.text = getString(if (available) R.string.status_button_available else R.string.status_button_unavailable)
            buttonStatusText.visibility = View.VISIBLE
        } else {
            buttonStatusText.visibility = View.GONE
        }
        renderItems()
    }

    private fun renderItems() {
        itemsContainer.removeAllViews()
        val items = repository.getItems()
        if (items.isEmpty()) {
            itemsContainer.addView(TextView(this).apply { text = getString(R.string.items_empty); setPadding(0, dp(8), 0, dp(8)) })
            return
        }
        items.forEachIndexed { index, item ->
            if (index > 0) itemsContainer.addView(View(this).apply { setBackgroundColor(getColor(R.color.divider)) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))
            itemsContainer.addView(itemRow(item, index, items.size))
        }
    }

    private fun itemRow(item: QuickMenuItem, index: Int, count: Int): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        if (item is QuickMenuItem.App) {
            InstalledApps.icon(this, item.packageName)?.let { icon ->
                row.addView(ImageView(this).apply { setImageDrawable(icon) },
                    LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(12) })
            }
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(this).apply { text = labelFor(item); textSize = 16f })
        texts.addView(TextView(this).apply { text = typeFor(item); textSize = 12f; setTextColor(getColor(R.color.on_surface_variant)) })
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        row.addView(smallButton("▲", R.string.move_up, index > 0) { repository.move(item.id, -1); renderItems() })
        row.addView(smallButton("▼", R.string.move_down, index < count - 1) { repository.move(item.id, +1); renderItems() })
        row.addView(smallButton("✕", R.string.remove, true) { repository.remove(item.id); renderItems() })
        return row
    }

    private fun smallButton(symbol: String, descRes: Int, enabled: Boolean, onClick: () -> Unit) =
        Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            text = symbol
            contentDescription = getString(descRes)
            isEnabled = enabled
            minWidth = 0
            minimumWidth = 0
            setPadding(dp(8), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnClickListener { onClick() }
        }

    private fun labelFor(item: QuickMenuItem): String = when (item) {
        is QuickMenuItem.BuiltIn -> getString(item.action.labelRes)
        is QuickMenuItem.App -> InstalledApps.label(this, item.packageName) ?: item.label
        is QuickMenuItem.IntentShortcut -> item.label
    }

    private fun typeFor(item: QuickMenuItem): String = getString(
        when (item) {
            is QuickMenuItem.BuiltIn -> R.string.type_built_in
            is QuickMenuItem.App -> R.string.type_app
            is QuickMenuItem.IntentShortcut -> R.string.type_shortcut
        }
    )

    // ---------- 新增 ----------

    private fun showAddBuiltInDialog() {
        val actions = BuiltInAction.entries.filter { it.isSupported }
        val labels = actions.map { getString(it.labelRes) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.add_built_in)
            .setItems(labels) { _, which ->
                repository.add(QuickMenuItem.BuiltIn(actions[which]))
                renderItems()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showAddAppDialog() {
        val apps = InstalledApps.list(this)
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), 0) }
        val search = EditText(this).apply { hint = getString(R.string.search_apps); isSingleLine = true }
        val listView = ListView(this)
        container.addView(search)
        container.addView(listView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(400)))

        var filtered: List<InstalledApp> = apps
        val adapter = object : BaseAdapter() {
            override fun getCount() = filtered.size
            override fun getItem(position: Int) = filtered[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = (convertView as? LinearLayout) ?: LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    addView(ImageView(context), LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(12) })
                    addView(TextView(context).apply { textSize = 16f })
                }
                val app = filtered[position]
                (row.getChildAt(0) as ImageView).setImageDrawable(app.icon)
                (row.getChildAt(1) as TextView).text = app.label
                return row
            }
        }
        listView.adapter = adapter
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.trim()?.lowercase().orEmpty()
                filtered = if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
                adapter.notifyDataSetChanged()
            }
        })
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.add_app)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .create()
        listView.setOnItemClickListener { _, _, position, _ ->
            val app = filtered[position]
            repository.add(QuickMenuItem.App(app.packageName, app.label))
            renderItems()
            dialog.dismiss()
        }
        dialog.show()
    }

    /**
     * 舊式捷徑：列出有回應 ACTION_CREATE_SHORTCUT 的 activity 讓使用者選。
     * （Android 的「應用程式捷徑」LauncherApps.startShortcut 只有預設桌面能啟動，一般 app 無法使用。）
     */
    private fun pickShortcutApp() {
        val pm = packageManager
        val configs = pm.queryIntentActivities(Intent(Intent.ACTION_CREATE_SHORTCUT), PackageManager.MATCH_ALL)
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
        if (configs.isEmpty()) {
            Toast.makeText(this, R.string.no_apps, Toast.LENGTH_SHORT).show()
            return
        }
        val labels = configs.map { ri ->
            val l = ri.loadLabel(pm).toString()
            val app = InstalledApps.label(this, ri.activityInfo.packageName)
            if (app != null && app != l) "$l（$app）" else l
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.add_shortcut)
            .setItems(labels) { _, which ->
                val ri = configs[which]
                pendingShortcutLabel = ri.loadLabel(pm).toString()
                val create = Intent(Intent.ACTION_CREATE_SHORTCUT)
                    .setComponent(ComponentName(ri.activityInfo.packageName, ri.activityInfo.name))
                try {
                    @Suppress("DEPRECATION")
                    startActivityForResult(create, REQ_CREATE_SHORTCUT)
                } catch (e: Exception) {
                    Toast.makeText(this, R.string.shortcut_failed, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---------- 狀態 ----------

    private fun isServiceEnabled(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val me = ComponentName(this, QuickMenuAccessibilityService::class.java)
        return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { ComponentName.unflattenFromString(it.id) == me }
    }

    // ---------- helpers ----------

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = getDrawable(R.drawable.card_bg)
        setPadding(dp(16), dp(12), dp(16), dp(12))
    }

    private fun matchWrap(topMargin: Int = 0) =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { this.topMargin = topMargin }


    private fun sysBarInsets(insets: WindowInsets): IntArray =
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            intArrayOf(b.left, b.top, b.right, b.bottom)
        } else {
            @Suppress("DEPRECATION")
            intArrayOf(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQ_CREATE_SHORTCUT = 1002
    }
}
